package com.baccalaureatplus.network;

import com.baccalaureatplus.dao.CategoryDAO;
import com.baccalaureatplus.model.Category;
import com.baccalaureatplus.model.GameSession;
import com.baccalaureatplus.service.WordValidationService;

import java.util.*;

/**
 * Session de jeu côté serveur
 */
public class ServerGameSession {
    
    private final String sessionId;
    private String hostId;
    private GameSession.GameState state;
    private String letter;
    private int duration;
    private List<Category> categories;
    
    // Joueurs: ID -> Nom
    private final Map<String, String> players;
    // État prêt des joueurs
    private final Map<String, Boolean> playersReady;
    // Réponses des joueurs: PlayerId -> (Category -> Word)
    private final Map<String, Map<String, String>> answers;
    // Joueurs ayant fini
    private final Set<String> finishedPlayers;

    // Détails du dernier calcul (pour afficher correctement les résultats)
    private Map<String, Map<String, Boolean>> lastValidByPlayer;
    private Map<String, Map<String, Integer>> lastPointsByPlayer;
    
    public ServerGameSession() {
        this.sessionId = generateSessionId();
        this.state = GameSession.GameState.WAITING;
        this.duration = 120; // 2 minutes par défaut
        this.players = new LinkedHashMap<>();
        this.playersReady = new HashMap<>();
        this.answers = new HashMap<>();
        this.finishedPlayers = new HashSet<>();

        // Charger les catégories actives depuis la base (comme le mode solo).
        // Si la DB n'est pas disponible, on retombe sur une liste par défaut.
        try {
            List<Category> active = new CategoryDAO().findActive();
            if (active != null && !active.isEmpty()) {
                this.categories = active;
            } else {
                this.categories = getFallbackCategories();
            }
        } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
            this.categories = getFallbackCategories();
        }
    }
    
    private String generateSessionId() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
    
    private List<Category> getFallbackCategories() {
        // IDs négatifs pour éviter collisions avec les IDs DB.
        List<String> names = Arrays.asList(
            "Pays", "Ville", "Animal", "Fruit", "Légume",
            "Métier", "Prénom", "Objet", "Marque", "Film"
        );
        List<Category> result = new ArrayList<>();
        int id = -1;
        for (String n : names) {
            result.add(new Category(id--, n, "", true));
        }
        return result;
    }
    
    // Gestion des joueurs
    public void addPlayer(String playerId, String playerName) {
        players.put(playerId, playerName);
        playersReady.put(playerId, false);
        answers.put(playerId, new HashMap<>());
    }
    
    public void removePlayer(String playerId) {
        players.remove(playerId);
        playersReady.remove(playerId);
        answers.remove(playerId);
        finishedPlayers.remove(playerId);
    }
    
    public void setPlayerReady(String playerId, boolean ready) {
        playersReady.put(playerId, ready);
    }
    
    public boolean allPlayersReady() {
        if (players.size() < 2) return false; // Minimum 2 joueurs
        return playersReady.values().stream().allMatch(ready -> ready);
    }
    
    // Gestion du jeu
    public void start() {
        state = GameSession.GameState.IN_PROGRESS;
        letter = generateRandomLetter();
        finishedPlayers.clear();
    }
    
    public void end() {
        state = GameSession.GameState.FINISHED;
    }
    
    private String generateRandomLetter() {
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        Random random = new Random();
        return String.valueOf(alphabet.charAt(random.nextInt(alphabet.length())));
    }
    
    // Gestion des réponses
    public void submitAnswers(String playerId, String answersJson) {
        // Parse le JSON et stocke les réponses
        // Format attendu: {"Pays": "France", "Ville": "Fes", ...}
        try {
            @SuppressWarnings("unchecked")
            Map<String, String> playerAnswers = new com.google.gson.Gson()
                .fromJson(answersJson, Map.class);
            answers.put(playerId, playerAnswers);
            finishedPlayers.add(playerId);
        } catch (Exception e) {
            // Ignorer les erreurs de parsing
        }
    }
    
    public boolean allPlayersFinished() {
        return finishedPlayers.size() >= players.size();
    }
    
    // Calcul des scores
    public Map<String, Integer> calculateScores() {
        // Conservé pour compatibilité, mais appelle désormais la version avec validation.
        return calculateScoresWithDetails().scores;
    }

    public ScoreDetails calculateScoresWithDetails() {
        WordValidationService validationService = WordValidationService.getInstance();

        Map<String, Integer> scores = new HashMap<>();
        Map<String, Map<String, Boolean>> validByPlayer = new HashMap<>();
        Map<String, Map<String, Integer>> pointsByPlayer = new HashMap<>();

        players.keySet().forEach(pid -> {
            scores.put(pid, 0);
            validByPlayer.put(pid, new HashMap<>());
            pointsByPlayer.put(pid, new HashMap<>());
        });

        String expectedLetter = letter == null ? "" : letter.trim();

        for (Category category : categories) {
            String categoryName = category.getName();
            Map<String, List<String>> wordToPlayers = new HashMap<>();

            for (String playerId : players.keySet()) {
                String raw = null;
                Map<String, String> byCat = answers.get(playerId);
                if (byCat != null) {
                    raw = byCat.get(categoryName);
                }

                String word = raw == null ? "" : raw.trim();
                if (word.isEmpty()) {
                    validByPlayer.get(playerId).put(categoryName, false);
                    pointsByPlayer.get(playerId).put(categoryName, 0);
                    continue;
                }

                boolean startsOk = !expectedLetter.isEmpty() && word.toUpperCase().startsWith(expectedLetter.toUpperCase());
                if (!startsOk) {
                    validByPlayer.get(playerId).put(categoryName, false);
                    pointsByPlayer.get(playerId).put(categoryName, 0);
                    continue;
                }

                try {
                    boolean exists = validationService.validateWord(word, category).isValid();
                    validByPlayer.get(playerId).put(categoryName, exists);
                    pointsByPlayer.get(playerId).put(categoryName, 0);

                    if (exists) {
                        wordToPlayers.computeIfAbsent(word.toLowerCase(), k -> new ArrayList<>()).add(playerId);
                    }
                } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
                    // En cas d'erreur, considérer le mot comme invalide
                    validByPlayer.get(playerId).put(categoryName, false);
                    pointsByPlayer.get(playerId).put(categoryName, 0);
                }
            }

            for (Map.Entry<String, List<String>> entry : wordToPlayers.entrySet()) {
                List<String> pids = entry.getValue();
                int points = (pids.size() == 1) ? 10 : 5;
                for (String pid : pids) {
                    pointsByPlayer.get(pid).put(categoryName, points);
                    scores.merge(pid, points, Integer::sum);
                }
            }
        }

        lastValidByPlayer = validByPlayer;
        lastPointsByPlayer = pointsByPlayer;
        return new ScoreDetails(scores, validByPlayer, pointsByPlayer);
    }

    public Map<String, Map<String, Boolean>> getLastValidByPlayer() {
        return lastValidByPlayer;
    }

    public Map<String, Map<String, Integer>> getLastPointsByPlayer() {
        return lastPointsByPlayer;
    }
    
    // Getters et Setters
    public String getSessionId() { return sessionId; }
    
    public String getHostId() { return hostId; }
    public void setHostId(String hostId) { this.hostId = hostId; }
    
    public GameSession.GameState getState() { return state; }
    public void setState(GameSession.GameState state) { this.state = state; }
    
    public String getLetter() { return letter; }
    public void setLetter(String letter) { this.letter = letter; }
    
    public int getDuration() { return duration; }
    public void setDuration(int duration) { this.duration = duration; }
    
    public List<String> getCategories() {
        List<String> names = new ArrayList<>();
        for (Category c : categories) {
            names.add(c.getName());
        }
        return names;
    }

    public List<Category> getCategoryModels() { return categories; }

    public void setCategories(List<String> categories) {
        // Compatibilité: accepte une liste de noms
        if (categories == null) {
            this.categories = new ArrayList<>();
            return;
        }
        List<Category> result = new ArrayList<>();
        int id = -1;
        for (String n : categories) {
            result.add(new Category(id--, n, "", true));
        }
        this.categories = result;
    }
    
    public Set<String> getPlayerIds() { return players.keySet(); }
    public Collection<String> getPlayerNames() { return players.values(); }
    public String getPlayerName(String playerId) { return players.get(playerId); }

    public Map<String, String> getPlayersMap() {
        return Collections.unmodifiableMap(players);
    }
    
    public Map<String, Map<String, String>> getAllAnswers() { return answers; }

    public static class ScoreDetails {
        public final Map<String, Integer> scores;
        public final Map<String, Map<String, Boolean>> validByPlayer;
        public final Map<String, Map<String, Integer>> pointsByPlayer;

        public ScoreDetails(
            Map<String, Integer> scores,
            Map<String, Map<String, Boolean>> validByPlayer,
            Map<String, Map<String, Integer>> pointsByPlayer
        ) {
            this.scores = scores;
            this.validByPlayer = validByPlayer;
            this.pointsByPlayer = pointsByPlayer;
        }
    }
}
