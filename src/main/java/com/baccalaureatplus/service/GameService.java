package com.baccalaureatplus.service;

import com.baccalaureatplus.dao.CategoryDAO;
import com.baccalaureatplus.dao.GameStatisticsDAO;
import com.baccalaureatplus.dao.PlayerDAO;
import com.baccalaureatplus.model.*;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Service principal de gestion du jeu
 */
public class GameService {
    
    private static final Logger logger = LoggerFactory.getLogger(GameService.class);
    private static GameService instance;
    
    private final CategoryDAO categoryDAO;
    private final PlayerDAO playerDAO;
    private final GameStatisticsDAO statisticsDAO;
    private final WordValidationService validationService;
    private final ExecutorService executorService;
    
    private final ObjectProperty<GameSession> currentSession;
    private final ObjectProperty<Player> currentPlayer;
    
    private Timer gameTimer;
    
    // Points par validation
    private static final int POINTS_UNIQUE_WORD = 10;     // Mot unique parmi les joueurs
    private static final int POINTS_SHARED_WORD = 5;      // Mot partagé avec d'autres joueurs
    private static final int POINTS_INVALID_WORD = 0;     // Mot invalide
    
    private GameService() {
        this.categoryDAO = new CategoryDAO();
        this.playerDAO = new PlayerDAO();
        this.statisticsDAO = new GameStatisticsDAO();
        this.validationService = WordValidationService.getInstance();
        this.executorService = Executors.newFixedThreadPool(4);
        this.currentSession = new SimpleObjectProperty<>();
        this.currentPlayer = new SimpleObjectProperty<>();
    }
    
    public static synchronized GameService getInstance() {
        if (instance == null) {
            instance = new GameService();
        }
        return instance;
    }
    
    /**
     * Créer une nouvelle session de jeu solo
     */
    public GameSession createSoloSession(String playerName) throws java.util.concurrent.ExecutionException, InterruptedException {
        GameSession session = new GameSession();
        session.setGameMode(GameSession.GameMode.SOLO);
        
        // Créer ou récupérer le joueur
        Player player = playerDAO.findOrCreate(playerName);
        if (player == null) {
            player = new Player(playerName);
        }
        session.addPlayer(player);
        
        // Charger les catégories actives
        List<Category> categories = categoryDAO.findActive();
        // Si peu de catégories actives, créer des catégories par défaut pour garantir l'affichage.
        if (categories.size() < 3) {
            List<String> defaults = java.util.List.of("Ville", "Animal", "Objet", "Pays", "Prénom", "Métier");
            categoryDAO.ensureDefaultCategories(defaults);
            categories = categoryDAO.findActive();
        }
        logger.info("Ajout de {} catégories à la session solo", categories.size());
        categories.forEach(session::addCategory);
        
        currentSession.set(session);
        currentPlayer.set(player);
        
        logger.info("Session solo créée: {} pour {}", session.getSessionId(), playerName);
        return session;
    }
    
    /**
     * Créer une nouvelle session de jeu multijoueur (hôte)
     */
    public GameSession createMultiplayerSession(String hostName) throws java.util.concurrent.ExecutionException, InterruptedException {
        GameSession session = new GameSession();
        session.setGameMode(GameSession.GameMode.MULTIPLAYER);
        
        Player host = playerDAO.findOrCreate(hostName);
        if (host == null) {
            host = new Player(hostName);
        }
        session.addPlayer(host);
        
        List<Category> categories = categoryDAO.findActive();
        categories.forEach(session::addCategory);
        
        currentSession.set(session);
        currentPlayer.set(host);
        
        logger.info("Session multijoueur créée: {} par {}", session.getSessionId(), hostName);
        return session;
    }
    
    /**
     * Démarrer la partie
     */
    public void startGame() {
        GameSession session = currentSession.get();
        if (session == null) {
            throw new IllegalStateException("Aucune session active");
        }
        
        session.generateRandomLetter();
        session.startGame();
        
        // Démarrer le timer
        startTimer();
        
        logger.info("Partie démarrée - Lettre: {}", session.getCurrentLetter());
    }
    
    /**
     * Démarrer le timer de jeu
     */
    private void startTimer() {
        GameSession session = currentSession.get();
        if (gameTimer != null) {
            gameTimer.cancel();
        }
        
        gameTimer = new Timer();
        gameTimer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                Platform.runLater(() -> {
                    int remaining = session.getRemainingTime() - 1;
                    session.setRemainingTime(remaining);
                    
                    if (remaining <= 0) {
                        endGame();
                    }
                });
            }
        }, 1000, 1000);
    }
    
    /**
     * Arrêter le timer
     */
    public void stopTimer() {
        if (gameTimer != null) {
            gameTimer.cancel();
            gameTimer = null;
        }
    }
    
    /**
     * Soumettre les réponses d'un joueur
     * @return CompletableFuture qui se complète quand la validation est terminée
     */
    public CompletableFuture<Void> submitAnswers(Player player, Map<Category, String> answers) {
        GameSession session = currentSession.get();
        if (session == null) return CompletableFuture.completedFuture(null);
        
        answers.forEach((category, word) -> {
            session.setPlayerAnswer(player, category, word);
        });
        
        player.setFinished(true);
        
        // En mode solo ou si tous les joueurs ont fini
        if (session.getGameMode() == GameSession.GameMode.SOLO || session.allPlayersFinished()) {
            return endGame();
        }
        return CompletableFuture.completedFuture(null);
    }
    
    /**
     * Terminer la partie et valider les mots
     * @return CompletableFuture qui se complète quand la validation est terminée
     */
    public CompletableFuture<Void> endGame() {
        stopTimer();
        
        GameSession session = currentSession.get();
        if (session == null) return CompletableFuture.completedFuture(null);
        
        session.setGameState(GameSession.GameState.VALIDATING);
        
        // Valider tous les mots de manière asynchrone
        return CompletableFuture.runAsync(() -> {
            try {
                validateAllWords();
                calculateScores();
                saveStatistics();
                
                Platform.runLater(() -> {
                    session.endGame();
                });
            } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
                logger.error("Erreur lors de la sauvegarde des statistiques", e);
            }
        }, executorService);
    }
    
    /**
     * Valider tous les mots de tous les joueurs (parallélisation optimisée)
     */
    private void validateAllWords() {
        GameSession session = currentSession.get();
        if (session == null) return;
        
        String currentLetter = session.getCurrentLetter();
        
        // Collecter toutes les tâches de validation en parallèle
        List<CompletableFuture<Void>> validationTasks = new ArrayList<>();
        
        for (Player player : session.getPlayers()) {
            Map<Category, GameSession.WordEntry> answers = session.getPlayerAnswers(player);
            
            for (Map.Entry<Category, GameSession.WordEntry> entry : answers.entrySet()) {
                Category category = entry.getKey();
                GameSession.WordEntry wordEntry = entry.getValue();
                String word = wordEntry.getWord();
                
                // Vérifier que le mot commence par la bonne lettre
                if (word == null || word.isEmpty() || 
                    !word.toUpperCase().startsWith(currentLetter.toUpperCase())) {
                    wordEntry.setValidated(true);
                    wordEntry.setValid(false);
                    continue;
                }
                
                // Créer une tâche asynchrone de validation
                CompletableFuture<Void> validationTask = CompletableFuture.runAsync(() -> {
                    try {
                        WordValidationService.ValidationResult result = 
                            validationService.validateWord(word, category);
                        
                        wordEntry.setValidated(true);
                        wordEntry.setValid(result.isValid());
                    } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
                        logger.error("Erreur lors de la validation du mot: {}", word, e);
                        wordEntry.setValidated(true);
                        wordEntry.setValid(false);
                    }
                }, executorService);
                
                validationTasks.add(validationTask);
            }
        }
        
        // Attendre que toutes les validations se terminent
        try {
            CompletableFuture.allOf(validationTasks.toArray(new CompletableFuture[0])).get(60, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            logger.error("Erreur lors de l'attente des validations: {}", e.getMessage());
        }
    }
    
    /**
     * Calculer les scores de tous les joueurs
     */
    private void calculateScores() {
        GameSession session = currentSession.get();
        if (session == null) return;
        
        for (Category category : session.getCategories()) {
            // Compter les mots uniques vs partagés
            Map<String, Integer> wordCounts = new java.util.HashMap<>();
            
            for (Player player : session.getPlayers()) {
                GameSession.WordEntry entry = session.getPlayerAnswer(player, category);
                if (entry != null && entry.isValid()) {
                    String word = entry.getWord().toLowerCase();
                    wordCounts.merge(word, 1, Integer::sum);
                }
            }
            
            // Attribuer les points
            for (Player player : session.getPlayers()) {
                GameSession.WordEntry entry = session.getPlayerAnswer(player, category);
                if (entry != null && entry.isValid()) {
                    String word = entry.getWord().toLowerCase();
                    int count = wordCounts.getOrDefault(word, 0);
                    
                    int points = (count == 1) ? POINTS_UNIQUE_WORD : POINTS_SHARED_WORD;
                    entry.setScore(points);
                    player.addToCurrentScore(points);
                }
            }
        }
    }
    
    /**
     * Sauvegarder les statistiques de la partie
     */
    private void saveStatistics() throws java.util.concurrent.ExecutionException, InterruptedException {
        GameSession session = currentSession.get();
        if (session == null) return;
        
        Player winner = session.getWinner();
        
        for (Player player : session.getPlayers()) {
            GameStatistics stats = new GameStatistics();
            stats.setPlayerId(player.getId());
            stats.setPlayerName(player.getUsername());
            stats.setScore(player.getCurrentScore());
            stats.setLetter(session.getCurrentLetter());
            stats.setGameMode(session.getGameMode().getDisplayName());
            stats.setPlayedAt(LocalDateTime.now());
            stats.setWon(player.equals(winner));
            
            // Compter les mots validés/rejetés
            Map<Category, GameSession.WordEntry> answers = session.getPlayerAnswers(player);
            int validated = 0, rejected = 0;
            for (GameSession.WordEntry entry : answers.values()) {
                if (entry.isValid()) validated++;
                else rejected++;
            }
            stats.setWordsValidated(validated);
            stats.setWordsRejected(rejected);
            
            // Calculer la durée
            if (session.getStartTime() != null) {
                int duration = session.getTimerDuration() - session.getRemainingTime();
                stats.setDuration(duration);
            }
            
            // Sauvegarder
            statisticsDAO.create(stats);
            
            // Mettre à jour le joueur
            if (player.getId() > 0) {
                playerDAO.updateAfterGame(player.getId(), player.getCurrentScore(), player.equals(winner));
            }
        }
    }
    
    /**
     * Obtenir les catégories disponibles
     */
    public List<Category> getCategories() throws java.util.concurrent.ExecutionException, InterruptedException {
        return categoryDAO.findActive();
    }
    
    /**
     * Obtenir toutes les catégories (actives et inactives)
     */
    public List<Category> getAllCategories() throws java.util.concurrent.ExecutionException, InterruptedException {
        return categoryDAO.findAll();
    }
    
    /**
     * Ajouter une catégorie
     */
    public Category addCategory(String name, String description) throws java.util.concurrent.ExecutionException, InterruptedException {
        Category category = new Category(name, description);
        return categoryDAO.create(category);
    }
    
    /**
     * Mettre à jour une catégorie
     */
    public boolean updateCategory(Category category) throws java.util.concurrent.ExecutionException, InterruptedException {
        return categoryDAO.update(category);
    }
    
    /**
     * Supprimer une catégorie
     */
    public boolean deleteCategory(int categoryId) throws java.util.concurrent.ExecutionException, InterruptedException {
        return categoryDAO.delete(categoryId);
    }
    
    /**
     * Obtenir le classement
     */
    public List<Player> getLeaderboard(int limit) throws java.util.concurrent.ExecutionException, InterruptedException {
        return playerDAO.getTopPlayers(limit);
    }
    
    /**
     * Obtenir les statistiques récentes
     */
    public List<GameStatistics> getRecentGames(int limit) throws java.util.concurrent.ExecutionException, InterruptedException {
        return statisticsDAO.getRecentGames(limit);
    }
    
    // Getters pour les propriétés observables
    public ObjectProperty<GameSession> currentSessionProperty() { return currentSession; }
    public GameSession getCurrentSession() { return currentSession.get(); }
    
    public ObjectProperty<Player> currentPlayerProperty() { return currentPlayer; }
    public Player getCurrentPlayer() { return currentPlayer.get(); }
    
    /**
     * Nettoyer les ressources
     */
    public void shutdown() {
        stopTimer();
        executorService.shutdown();
    }
}
