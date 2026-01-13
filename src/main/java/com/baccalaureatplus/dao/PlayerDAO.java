package com.baccalaureatplus.dao;

import com.baccalaureatplus.model.Player;
import com.google.cloud.firestore.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * DAO pour la gestion des joueurs - Firestore Version
 */
public class PlayerDAO {
    
    private static final Logger logger = LoggerFactory.getLogger(PlayerDAO.class);
    private static final String COLLECTION = "players";
    
    private final Firestore db;
    
    public PlayerDAO() {
        this.db = FirestoreManager.getInstance().getFirestore();
    }
    
    /**
     * Récupérer un joueur par son nom d'utilisateur
     */
    public Player findByUsername(String username) throws ExecutionException, InterruptedException {
        Query query = db.collection(COLLECTION)
            .whereEqualTo("username", username)
            .limit(1);
        
        QuerySnapshot snapshot = query.get().get();
        
        if (snapshot.isEmpty()) {
            return null;
        }
        
        DocumentSnapshot doc = snapshot.getDocuments().get(0);
        return documentToPlayer(doc);
    }
    
    /**
     * Récupérer un joueur par son ID
     */
    public Player findById(int id) throws ExecutionException, InterruptedException {
        Query query = db.collection(COLLECTION)
            .whereEqualTo("id", id)
            .limit(1);
        
        QuerySnapshot snapshot = query.get().get();
        
        if (snapshot.isEmpty()) {
            return null;
        }
        
        DocumentSnapshot doc = snapshot.getDocuments().get(0);
        return documentToPlayer(doc);
    }
    
    /**
     * Créer ou récupérer un joueur
     */
    public Player findOrCreate(String username) throws ExecutionException, InterruptedException {
        Player player = findByUsername(username);
        if (player == null) {
            player = new Player(username);
            create(player);
        }
        return player;
    }
    
    /**
     * Créer un nouveau joueur
     */
    public Player create(Player player) throws ExecutionException, InterruptedException {
        Map<String, Object> data = playerToMap(player);
        
        db.collection(COLLECTION)
            .document(player.getUsername())
            .set(data)
            .get();
        
        logger.info("Joueur créé: {}", player.getUsername());
        return player;
    }
    
    /**
     * Mettre à jour un joueur
     */
    public boolean update(Player player) throws ExecutionException, InterruptedException {
        Map<String, Object> data = playerToMap(player);
        
        db.collection(COLLECTION)
            .document(player.getUsername())
            .update(data)
            .get();
        
        logger.info("Joueur mis à jour: {}", player.getUsername());
        return true;
    }
    
    /**
     * Mettre à jour les statistiques après une partie
     */
    public boolean updateAfterGame(int playerId, int scoreToAdd, boolean won) throws ExecutionException, InterruptedException {
        Player player = findById(playerId);
        if (player == null) {
            return false;
        }
        
        Map<String, Object> updates = new HashMap<>();
        updates.put("totalScore", player.getTotalScore() + scoreToAdd);
        updates.put("gamesPlayed", player.getGamesPlayed() + 1);
        updates.put("gamesWon", player.getGamesWon() + (won ? 1 : 0));
        updates.put("lastPlayed", com.google.cloud.Timestamp.now());
        
        db.collection(COLLECTION)
            .document(player.getUsername())
            .update(updates)
            .get();
        
        return true;
    }
    
    /**
     * Récupérer tous les joueurs
     */
    public List<Player> findAll() throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .orderBy("totalScore", Query.Direction.DESCENDING)
            .get()
            .get();
        
        List<Player> players = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            Player player = doc.toObject(Player.class);
            if (player != null) {
                players.add(player);
            }
        }
        
        return players;
    }
    
    /**
     * Trouver un joueur par son nom
     */
    public Player findByName(String name) throws ExecutionException, InterruptedException {
        return findByUsername(name);
    }
    
    /**
     * Récupérer le classement des meilleurs joueurs
     */
    public List<Player> getTopPlayers(int limit) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .orderBy("totalScore", Query.Direction.DESCENDING)
            .limit(limit)
            .get()
            .get();
        
        List<Player> players = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            Player player = doc.toObject(Player.class);
            if (player != null) {
                players.add(player);
            }
        }
        
        return players;
    }
    
    /**
     * Supprimer un joueur
     */
    public boolean delete(int id) throws ExecutionException, InterruptedException {
        Player player = findById(id);
        if (player != null) {
            db.collection(COLLECTION)
                .document(player.getUsername())
                .delete()
                .get();
            
            logger.info("Joueur supprimé: {}", player.getUsername());
            return true;
        }
        return false;
    }
    
    /**
     * Compter le nombre de joueurs
     */
    public int count() throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION).get().get();
        return snapshot.size();
    }
    
    /**
     * Convertir Document Firestore en Player
     */
    private Player documentToPlayer(DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        
        Map<String, Object> data = doc.getData();
        if (data == null) {
            return null;
        }
        
        // Créer le joueur avec ID et username
        int id = data.get("id") != null ? ((Long) data.get("id")).intValue() : 0;
        String username = (String) data.get("username");
        Player player = new Player(id, username);
        
        // Définir les autres propriétés
        if (data.get("totalScore") != null) {
            player.setTotalScore(((Long) data.get("totalScore")).intValue());
        }
        if (data.get("gamesPlayed") != null) {
            player.setGamesPlayed(((Long) data.get("gamesPlayed")).intValue());
        }
        if (data.get("gamesWon") != null) {
            player.setGamesWon(((Long) data.get("gamesWon")).intValue());
        }
        if (data.get("createdAt") != null) {
            com.google.cloud.Timestamp ts = (com.google.cloud.Timestamp) data.get("createdAt");
            player.setCreatedAt(java.time.LocalDateTime.ofInstant(
                ts.toDate().toInstant(), java.time.ZoneId.systemDefault()));
        }
        if (data.get("lastPlayed") != null) {
            com.google.cloud.Timestamp ts = (com.google.cloud.Timestamp) data.get("lastPlayed");
            player.setLastPlayed(java.time.LocalDateTime.ofInstant(
                ts.toDate().toInstant(), java.time.ZoneId.systemDefault()));
        }
        
        return player;
    }
    
    /**
     * Convertir Player en Map pour Firestore
     */
    private Map<String, Object> playerToMap(Player player) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", player.getId());
        map.put("username", player.getUsername());
        map.put("totalScore", player.getTotalScore());
        map.put("gamesPlayed", player.getGamesPlayed());
        map.put("gamesWon", player.getGamesWon());
        map.put("createdAt", player.getCreatedAt() != null ? 
            com.google.cloud.Timestamp.of(java.sql.Timestamp.valueOf(player.getCreatedAt())) :
            com.google.cloud.Timestamp.now());
        map.put("lastPlayed", player.getLastPlayed() != null ? 
            com.google.cloud.Timestamp.of(java.sql.Timestamp.valueOf(player.getLastPlayed())) :
            com.google.cloud.Timestamp.now());
        return map;
    }
}
