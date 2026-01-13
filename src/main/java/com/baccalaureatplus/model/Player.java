package com.baccalaureatplus.model;

import javafx.beans.property.*;
import java.time.LocalDateTime;

/**
 * Modèle représentant un joueur
 */
public class Player {
    
    private final IntegerProperty id;
    private final StringProperty username;
    private final IntegerProperty totalScore;
    private final IntegerProperty gamesPlayed;
    private final IntegerProperty gamesWon;
    private final ObjectProperty<LocalDateTime> createdAt;
    private final ObjectProperty<LocalDateTime> lastPlayed;
    
    // Propriétés temporaires pour le jeu en cours
    private final IntegerProperty currentScore;
    private final BooleanProperty ready;
    private final BooleanProperty finished;
    
    public Player() {
        this(0, "Joueur");
    }
    
    public Player(String username) {
        this(0, username);
    }
    
    public Player(int id, String username) {
        this.id = new SimpleIntegerProperty(id);
        this.username = new SimpleStringProperty(username);
        this.totalScore = new SimpleIntegerProperty(0);
        this.gamesPlayed = new SimpleIntegerProperty(0);
        this.gamesWon = new SimpleIntegerProperty(0);
        this.createdAt = new SimpleObjectProperty<>(LocalDateTime.now());
        this.lastPlayed = new SimpleObjectProperty<>(LocalDateTime.now());
        this.currentScore = new SimpleIntegerProperty(0);
        this.ready = new SimpleBooleanProperty(false);
        this.finished = new SimpleBooleanProperty(false);
    }
    
    // ID
    public int getId() { return id.get(); }
    public void setId(int id) { this.id.set(id); }
    public IntegerProperty idProperty() { return id; }
    
    // Username
    public String getUsername() { return username.get(); }
    public void setUsername(String username) { this.username.set(username); }
    public StringProperty usernameProperty() { return username; }
    
    // Alias pour getName (compatibilité)
    public String getName() { return username.get(); }
    
    // Total Score
    public int getTotalScore() { return totalScore.get(); }
    public void setTotalScore(int totalScore) { this.totalScore.set(totalScore); }
    public IntegerProperty totalScoreProperty() { return totalScore; }
    
    // Games Played
    public int getGamesPlayed() { return gamesPlayed.get(); }
    public void setGamesPlayed(int gamesPlayed) { this.gamesPlayed.set(gamesPlayed); }
    public IntegerProperty gamesPlayedProperty() { return gamesPlayed; }
    
    // Games Won
    public int getGamesWon() { return gamesWon.get(); }
    public void setGamesWon(int gamesWon) { this.gamesWon.set(gamesWon); }
    public IntegerProperty gamesWonProperty() { return gamesWon; }
    
    // Created At
    public LocalDateTime getCreatedAt() { return createdAt.get(); }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt.set(createdAt); }
    public ObjectProperty<LocalDateTime> createdAtProperty() { return createdAt; }
    
    // Last Played
    public LocalDateTime getLastPlayed() { return lastPlayed.get(); }
    public void setLastPlayed(LocalDateTime lastPlayed) { this.lastPlayed.set(lastPlayed); }
    public ObjectProperty<LocalDateTime> lastPlayedProperty() { return lastPlayed; }
    
    // Current Score
    public int getCurrentScore() { return currentScore.get(); }
    public void setCurrentScore(int currentScore) { this.currentScore.set(currentScore); }
    public void addToCurrentScore(int points) { this.currentScore.set(this.currentScore.get() + points); }
    public IntegerProperty currentScoreProperty() { return currentScore; }
    
    // Ready
    public boolean isReady() { return ready.get(); }
    public void setReady(boolean ready) { this.ready.set(ready); }
    public BooleanProperty readyProperty() { return ready; }
    
    // Finished
    public boolean isFinished() { return finished.get(); }
    public void setFinished(boolean finished) { this.finished.set(finished); }
    public BooleanProperty finishedProperty() { return finished; }
    
    public void resetForNewGame() {
        currentScore.set(0);
        ready.set(false);
        finished.set(false);
    }
    
    public double getWinRate() {
        if (gamesPlayed.get() == 0) return 0;
        return (double) gamesWon.get() / gamesPlayed.get() * 100;
    }
    
    @Override
    public String toString() {
        return username.get();
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Player player = (Player) obj;
        return username.get().equals(player.username.get());
    }
    
    @Override
    public int hashCode() {
        return username.get().hashCode();
    }
}
