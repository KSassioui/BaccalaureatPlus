package com.baccalaureatplus.model;

import javafx.beans.property.*;
import java.time.LocalDateTime;

/**
 * Modèle pour les statistiques de jeu
 */
public class GameStatistics {
    
    private final IntegerProperty id;
    private final IntegerProperty playerId;
    private final StringProperty playerName;
    private final IntegerProperty score;
    private final IntegerProperty wordsValidated;
    private final IntegerProperty wordsRejected;
    private final StringProperty letter;
    private final StringProperty gameMode;
    private final IntegerProperty duration; // en secondes
    private final BooleanProperty won;
    private final ObjectProperty<LocalDateTime> playedAt;
    
    // Champs agrégés pour le classement
    private final IntegerProperty totalScore;
    private final IntegerProperty gamesPlayed;
    private final IntegerProperty gamesWon;
    
    public GameStatistics() {
        this.id = new SimpleIntegerProperty(0);
        this.playerId = new SimpleIntegerProperty(0);
        this.playerName = new SimpleStringProperty("");
        this.score = new SimpleIntegerProperty(0);
        this.wordsValidated = new SimpleIntegerProperty(0);
        this.wordsRejected = new SimpleIntegerProperty(0);
        this.letter = new SimpleStringProperty("");
        this.gameMode = new SimpleStringProperty("");
        this.duration = new SimpleIntegerProperty(0);
        this.won = new SimpleBooleanProperty(false);
        this.playedAt = new SimpleObjectProperty<>(LocalDateTime.now());
        this.totalScore = new SimpleIntegerProperty(0);
        this.gamesPlayed = new SimpleIntegerProperty(0);
        this.gamesWon = new SimpleIntegerProperty(0);
    }
    
    // ID
    public int getId() { return id.get(); }
    public void setId(int id) { this.id.set(id); }
    public IntegerProperty idProperty() { return id; }
    
    // Player ID
    public int getPlayerId() { return playerId.get(); }
    public void setPlayerId(int playerId) { this.playerId.set(playerId); }
    public IntegerProperty playerIdProperty() { return playerId; }
    
    // Player Name
    public String getPlayerName() { return playerName.get(); }
    public void setPlayerName(String playerName) { this.playerName.set(playerName); }
    public StringProperty playerNameProperty() { return playerName; }
    
    // Score
    public int getScore() { return score.get(); }
    public void setScore(int score) { this.score.set(score); }
    public IntegerProperty scoreProperty() { return score; }
    
    // Words Validated
    public int getWordsValidated() { return wordsValidated.get(); }
    public void setWordsValidated(int wordsValidated) { this.wordsValidated.set(wordsValidated); }
    public IntegerProperty wordsValidatedProperty() { return wordsValidated; }
    
    // Words Rejected
    public int getWordsRejected() { return wordsRejected.get(); }
    public void setWordsRejected(int wordsRejected) { this.wordsRejected.set(wordsRejected); }
    public IntegerProperty wordsRejectedProperty() { return wordsRejected; }
    
    // Letter
    public String getLetter() { return letter.get(); }
    public void setLetter(String letter) { this.letter.set(letter); }
    public StringProperty letterProperty() { return letter; }
    
    // Game Mode
    public String getGameMode() { return gameMode.get(); }
    public void setGameMode(String gameMode) { this.gameMode.set(gameMode); }
    public StringProperty gameModeProperty() { return gameMode; }
    
    // Duration
    public int getDuration() { return duration.get(); }
    public void setDuration(int duration) { this.duration.set(duration); }
    public IntegerProperty durationProperty() { return duration; }
    
    // Won
    public boolean isWon() { return won.get(); }
    public void setWon(boolean won) { this.won.set(won); }
    public BooleanProperty wonProperty() { return won; }
    
    // Played At
    public LocalDateTime getPlayedAt() { return playedAt.get(); }
    public void setPlayedAt(LocalDateTime playedAt) { this.playedAt.set(playedAt); }
    public ObjectProperty<LocalDateTime> playedAtProperty() { return playedAt; }
    
    public String getFormattedDuration() {
        int minutes = duration.get() / 60;
        int seconds = duration.get() % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
    
    // Total Score (agrégé)
    public int getTotalScore() { return totalScore.get(); }
    public void setTotalScore(int totalScore) { this.totalScore.set(totalScore); }
    public IntegerProperty totalScoreProperty() { return totalScore; }
    
    // Games Played (agrégé)
    public int getGamesPlayed() { return gamesPlayed.get(); }
    public void setGamesPlayed(int gamesPlayed) { this.gamesPlayed.set(gamesPlayed); }
    public IntegerProperty gamesPlayedProperty() { return gamesPlayed; }
    
    // Games Won (agrégé)
    public int getGamesWon() { return gamesWon.get(); }
    public void setGamesWon(int gamesWon) { this.gamesWon.set(gamesWon); }
    public IntegerProperty gamesWonProperty() { return gamesWon; }
    
    @Override
    public String toString() {
        return playerName.get() + " - Score: " + score.get() + " (" + playedAt.get() + ")";
    }
}
