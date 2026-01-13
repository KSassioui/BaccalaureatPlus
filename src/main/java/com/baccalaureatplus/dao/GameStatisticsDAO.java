package com.baccalaureatplus.dao;

import com.baccalaureatplus.model.GameStatistics;
import com.google.cloud.firestore.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * DAO pour la gestion des statistiques de jeu - Firestore Version
 */
public class GameStatisticsDAO {
    
    private static final Logger logger = LoggerFactory.getLogger(GameStatisticsDAO.class);
    private static final String COLLECTION = "gameStatistics";
    
    private final Firestore db;
    
    public GameStatisticsDAO() {
        this.db = FirestoreManager.getInstance().getFirestore();
    }
    
    /**
     * Enregistrer une nouvelle statistique de partie
     */
    public GameStatistics create(GameStatistics stats) throws ExecutionException, InterruptedException {
        Map<String, Object> data = statsToMap(stats);
        db.collection(COLLECTION).document().set(data).get();
        logger.info("Statistique créée pour joueur: {}", stats.getPlayerId());
        return stats;
    }
    
    /**
     * Récupérer les statistiques d'un joueur
     */
    public List<GameStatistics> findByPlayer(int playerId) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("playerId", playerId)
            .orderBy("playedAt", Query.Direction.DESCENDING)
            .get().get();
        
        List<GameStatistics> stats = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            GameStatistics stat = doc.toObject(GameStatistics.class);
            if (stat != null) stats.add(stat);
        }
        return stats;
    }
    
    /**
     * Récupérer toutes les statistiques
     */
    public List<GameStatistics> findAll() throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .orderBy("playedAt", Query.Direction.DESCENDING).get().get();
        
        List<GameStatistics> stats = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            GameStatistics stat = doc.toObject(GameStatistics.class);
            if (stat != null) stats.add(stat);
        }
        return stats;
    }
    
    /**
     * Récupérer les dernières parties
     */
    public List<GameStatistics> getRecentGames(int limit) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .orderBy("playedAt", Query.Direction.DESCENDING).limit(limit).get().get();
        
        List<GameStatistics> stats = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            GameStatistics stat = doc.toObject(GameStatistics.class);
            if (stat != null) stats.add(stat);
        }
        return stats;
    }
    
    /**
     * Calculer le score moyen d'un joueur
     */
    public double getAverageScore(int playerId) throws ExecutionException, InterruptedException {
        List<GameStatistics> playerStats = findByPlayer(playerId);
        if (playerStats.isEmpty()) return 0;
        
        int totalScore = 0;
        for (GameStatistics stat : playerStats) {
            totalScore += stat.getScore();
        }
        return (double) totalScore / playerStats.size();
    }
    
    /**
     * Compter le nombre de parties jouées
     */
    public int countGames() throws ExecutionException, InterruptedException {
        return (int) db.collection(COLLECTION).get().get().size();
    }

    /**
     * Obtenir le nombre total de parties jouées (alias)
     */
    public int getTotalGamesPlayed() throws ExecutionException, InterruptedException {
        return countGames();
    }
    
    /**
     * Obtenir le classement
     */
    public List<GameStatistics> getLeaderboard(String sortBy, int limit) throws ExecutionException, InterruptedException {
        String orderBy = switch (sortBy) {
            case "games_won" -> "gamesWon";
            case "games_played" -> "gamesPlayed";
            case "words_validated" -> "wordsValidated";
            default -> "totalScore";
        };
        
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .orderBy(orderBy, Query.Direction.DESCENDING).limit(limit).get().get();
        
        List<GameStatistics> leaderboard = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            GameStatistics stat = doc.toObject(GameStatistics.class);
            if (stat != null) leaderboard.add(stat);
        }
        return leaderboard;
    }
    
    /**
     * Trouver les statistiques d'un joueur
     */
    public GameStatistics findByPlayerId(int playerId) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("playerId", playerId).limit(1).get().get();
        
        if (!snapshot.isEmpty()) {
            return snapshot.getDocuments().get(0).toObject(GameStatistics.class);
        }
        return null;
    }
    
    /**
     * Supprimer les statistiques d'un joueur
     */
    public boolean deleteByPlayer(int playerId) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("playerId", playerId).get().get();
        
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            doc.getReference().delete().get();
        }
        return true;
    }
    
    /**
     * Convertir GameStatistics en Map pour Firestore
     */
    private Map<String, Object> statsToMap(GameStatistics stats) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", stats.getId());
        map.put("playerId", stats.getPlayerId());
        map.put("playerName", stats.getPlayerName());
        map.put("score", stats.getScore());
        map.put("wordsValidated", stats.getWordsValidated());
        map.put("wordsRejected", stats.getWordsRejected());
        map.put("letter", stats.getLetter());
        map.put("gameMode", stats.getGameMode());
        map.put("duration", stats.getDuration());
        map.put("won", stats.isWon());
        map.put("playedAt", stats.getPlayedAt() != null ? 
            com.google.cloud.Timestamp.of(java.sql.Timestamp.valueOf(stats.getPlayedAt())) :
            com.google.cloud.Timestamp.now());
        map.put("totalScore", stats.getTotalScore());
        map.put("gamesPlayed", stats.getGamesPlayed());
        map.put("gamesWon", stats.getGamesWon());
        return map;
    }
}
