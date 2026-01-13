package com.baccalaureatplus.model;

import javafx.beans.property.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Modèle représentant une partie de jeu
 */
public class GameSession {
    
    public enum GameMode {
        SOLO("Solo"),
        MULTIPLAYER("Multijoueur");
        
        private final String displayName;
        
        GameMode(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }
    
    public enum GameState {
        WAITING,      // En attente de joueurs
        READY,        // Prêt à démarrer
        IN_PROGRESS,  // En cours
        VALIDATING,   // Validation des mots
        FINISHED      // Terminé
    }
    
    private final StringProperty sessionId;
    private final ObjectProperty<GameMode> gameMode;
    private final ObjectProperty<GameState> gameState;
    private final StringProperty currentLetter;
    private final IntegerProperty timerDuration; // en secondes
    private final IntegerProperty remainingTime;
    private final ObjectProperty<LocalDateTime> startTime;
    private final ObjectProperty<LocalDateTime> endTime;
    
    private final ObservableList<Player> players;
    private final ObservableList<Category> categories;
    private final ObservableMap<Player, Map<Category, WordEntry>> playerAnswers;
    
    public GameSession() {
        this.sessionId = new SimpleStringProperty(generateSessionId());
        this.gameMode = new SimpleObjectProperty<>(GameMode.SOLO);
        this.gameState = new SimpleObjectProperty<>(GameState.WAITING);
        this.currentLetter = new SimpleStringProperty("");
        this.timerDuration = new SimpleIntegerProperty(120); // 2 minutes par défaut
        this.remainingTime = new SimpleIntegerProperty(120);
        this.startTime = new SimpleObjectProperty<>();
        this.endTime = new SimpleObjectProperty<>();
        
        this.players = FXCollections.observableArrayList();
        this.categories = FXCollections.observableArrayList();
        this.playerAnswers = FXCollections.observableHashMap();
    }
    
    private String generateSessionId() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
    
    // Session ID
    public String getSessionId() { return sessionId.get(); }
    public void setSessionId(String sessionId) { this.sessionId.set(sessionId); }
    public StringProperty sessionIdProperty() { return sessionId; }
    
    // Game Mode
    public GameMode getGameMode() { return gameMode.get(); }
    public void setGameMode(GameMode gameMode) { this.gameMode.set(gameMode); }
    public ObjectProperty<GameMode> gameModeProperty() { return gameMode; }
    
    // Game State
    public GameState getGameState() { return gameState.get(); }
    public void setGameState(GameState gameState) { this.gameState.set(gameState); }
    public ObjectProperty<GameState> gameStateProperty() { return gameState; }
    
    // Current Letter
    public String getCurrentLetter() { return currentLetter.get(); }
    public void setCurrentLetter(String currentLetter) { this.currentLetter.set(currentLetter); }
    public StringProperty currentLetterProperty() { return currentLetter; }
    
    // Timer Duration
    public int getTimerDuration() { return timerDuration.get(); }
    public void setTimerDuration(int timerDuration) { this.timerDuration.set(timerDuration); }
    public IntegerProperty timerDurationProperty() { return timerDuration; }
    
    // Remaining Time
    public int getRemainingTime() { return remainingTime.get(); }
    public void setRemainingTime(int remainingTime) { this.remainingTime.set(remainingTime); }
    public IntegerProperty remainingTimeProperty() { return remainingTime; }
    
    // Start Time
    public LocalDateTime getStartTime() { return startTime.get(); }
    public void setStartTime(LocalDateTime startTime) { this.startTime.set(startTime); }
    public ObjectProperty<LocalDateTime> startTimeProperty() { return startTime; }
    
    // End Time
    public LocalDateTime getEndTime() { return endTime.get(); }
    public void setEndTime(LocalDateTime endTime) { this.endTime.set(endTime); }
    public ObjectProperty<LocalDateTime> endTimeProperty() { return endTime; }
    
    // Players
    public ObservableList<Player> getPlayers() { return players; }
    
    public void addPlayer(Player player) {
        if (!players.contains(player)) {
            players.add(player);
            playerAnswers.put(player, new HashMap<>());
        }
    }
    
    public void removePlayer(Player player) {
        players.remove(player);
        playerAnswers.remove(player);
    }
    
    // Categories
    public ObservableList<Category> getCategories() { return categories; }
    
    public void addCategory(Category category) {
        if (!categories.contains(category)) {
            categories.add(category);
        }
    }
    
    public void removeCategory(Category category) {
        categories.remove(category);
    }
    
    // Player Answers
    public ObservableMap<Player, Map<Category, WordEntry>> getPlayerAnswers() { return playerAnswers; }
    
    public void setPlayerAnswer(Player player, Category category, String word) {
        if (!playerAnswers.containsKey(player)) {
            playerAnswers.put(player, new HashMap<>());
        }
        playerAnswers.get(player).put(category, new WordEntry(word));
    }
    
    public WordEntry getPlayerAnswer(Player player, Category category) {
        Map<Category, WordEntry> answers = playerAnswers.get(player);
        if (answers != null) {
            return answers.get(category);
        }
        return null;
    }
    
    public Map<Category, WordEntry> getPlayerAnswers(Player player) {
        return playerAnswers.getOrDefault(player, new HashMap<>());
    }
    
    // Génération de lettre aléatoire
    public void generateRandomLetter() {
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        Random random = new Random();
        currentLetter.set(String.valueOf(alphabet.charAt(random.nextInt(alphabet.length()))));
    }
    
    // Démarrage de la partie
    public void startGame() {
        gameState.set(GameState.IN_PROGRESS);
        startTime.set(LocalDateTime.now());
        remainingTime.set(timerDuration.get());
        
        // Initialiser les réponses pour tous les joueurs
        for (Player player : players) {
            playerAnswers.put(player, new HashMap<>());
            player.resetForNewGame();
        }
    }
    
    // Fin de la partie
    public void endGame() {
        gameState.set(GameState.FINISHED);
        endTime.set(LocalDateTime.now());
    }
    
    // Vérifier si tous les joueurs ont fini
    public boolean allPlayersFinished() {
        return players.stream().allMatch(Player::isFinished);
    }
    
    // Calculer le gagnant
    public Player getWinner() {
        return players.stream()
                .max(Comparator.comparingInt(Player::getCurrentScore))
                .orElse(null);
    }
    
    // Classe interne pour les entrées de mots
    public static class WordEntry {
        private String word;
        private boolean validated;
        private boolean valid;
        private int score;
        
        public WordEntry(String word) {
            this.word = word;
            this.validated = false;
            this.valid = false;
            this.score = 0;
        }
        
        public String getWord() { return word; }
        public void setWord(String word) { this.word = word; }
        
        public boolean isValidated() { return validated; }
        public void setValidated(boolean validated) { this.validated = validated; }
        
        public boolean isValid() { return valid; }
        public void setValid(boolean valid) { this.valid = valid; }
        
        public int getScore() { return score; }
        public void setScore(int score) { this.score = score; }
    }
    
    @Override
    public String toString() {
        return "Session " + sessionId.get() + " - " + gameMode.get().getDisplayName();
    }
}
