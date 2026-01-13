package com.baccalaureatplus.network;

import java.util.HashMap;
import java.util.Map;

/**
 * Message réseau pour la communication client-serveur
 */
public class NetworkMessage {
    
    public enum Type {
        // Client -> Serveur
        CREATE_SESSION,      // Créer une nouvelle session
        JOIN_SESSION,        // Rejoindre une session existante
        LEAVE_SESSION,       // Quitter la session
        PLAYER_READY,        // Joueur prêt
        START_GAME,          // Démarrer la partie (hôte uniquement)
        SUBMIT_ANSWERS,      // Soumettre les réponses
        CHAT_MESSAGE,        // Message de chat
        
        // Serveur -> Client
        SESSION_CREATED,     // Session créée avec succès
        SESSION_JOINED,      // Session rejointe avec succès
        PLAYER_JOINED,       // Un joueur a rejoint
        PLAYER_LEFT,         // Un joueur a quitté
        PLAYER_READY_UPDATE, // Mise à jour du statut prêt
        GAME_STARTED,        // La partie a commencé
        TIME_UPDATE,         // Mise à jour du temps restant
        PLAYER_FINISHED,     // Un joueur a terminé
        GAME_ENDED,          // La partie est terminée
        ERROR                // Erreur
    }
    
    private Type type;
    private String sessionId;
    private String playerId;
    private Map<String, String> data;
    
    public NetworkMessage() {
        this.data = new HashMap<>();
    }
    
    public NetworkMessage(Type type) {
        this.type = type;
        this.data = new HashMap<>();
    }
    
    // Type
    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }
    
    // Session ID
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    
    // Player ID
    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    
    // Data
    public Map<String, String> getData() { return data; }
    public void setData(Map<String, String> data) { this.data = data; }
    
    public void putData(String key, String value) {
        if (data == null) {
            data = new HashMap<>();
        }
        data.put(key, value);
    }
    
    public String getData(String key) {
        return data != null ? data.get(key) : null;
    }
    
    @Override
    public String toString() {
        return "NetworkMessage{" +
               "type=" + type +
               ", sessionId='" + sessionId + '\'' +
               ", playerId='" + playerId + '\'' +
               ", data=" + data +
               '}';
    }
}
