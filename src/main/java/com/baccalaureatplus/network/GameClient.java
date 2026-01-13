package com.baccalaureatplus.network;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.Socket;
import java.util.*;

/**
 * Client réseau pour le mode multijoueur
 */
public class GameClient {
    
    private static final Logger logger = LoggerFactory.getLogger(GameClient.class);
    private static final Gson gson = new GsonBuilder().create();
    
    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private Thread listenerThread;
    private boolean connected;
    
    // Propriétés observables
    private final StringProperty playerId;
    private final StringProperty playerName;
    private final StringProperty sessionId;
    private final StringProperty currentLetter;
    private final IntegerProperty remainingTime;
    private final BooleanProperty gameInProgress;
    private final BooleanProperty isHost;
    private final ObservableList<String> players;
    private final ObservableList<String> categories;
    private final ObservableList<String> chatMessages;

    // playerId -> playerName (utile pour le classement)
    private final MapProperty<String, String> playerNamesById;

    // Détails de fin de partie (multijoueur)
    private Map<String, Map<String, Boolean>> lastValidByPlayer = new HashMap<>();
    private Map<String, Map<String, Integer>> lastPointsByPlayer = new HashMap<>();
    
    // Callback pour les événements
    private ClientEventListener eventListener;
    
    public GameClient() {
        this.playerId = new SimpleStringProperty(UUID.randomUUID().toString());
        this.playerName = new SimpleStringProperty("");
        this.sessionId = new SimpleStringProperty("");
        this.currentLetter = new SimpleStringProperty("");
        this.remainingTime = new SimpleIntegerProperty(0);
        this.gameInProgress = new SimpleBooleanProperty(false);
        this.isHost = new SimpleBooleanProperty(false);
        this.players = FXCollections.observableArrayList();
        this.categories = FXCollections.observableArrayList();
        this.chatMessages = FXCollections.observableArrayList();

        ObservableMap<String, String> nameMap = FXCollections.observableHashMap();
        this.playerNamesById = new SimpleMapProperty<>(nameMap);
    }
    
    /**
     * Se connecter au serveur
     */
    public boolean connect(String host, int port) {
        try {
            socket = new Socket(host, port);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new PrintWriter(socket.getOutputStream(), true);
            connected = true;
            
            // Démarrer le thread d'écoute
            listenerThread = new Thread(this::listenForMessages, "GameClient-Listener");
            listenerThread.setDaemon(true);
            listenerThread.start();
            
            logger.info("Connecté au serveur {}:{}", host, port);
            return true;
        } catch (IOException e) {
            logger.error("Erreur de connexion au serveur", e);
            if (eventListener != null) {
                Platform.runLater(() -> eventListener.onConnectionError(e.getMessage()));
            }
            return false;
        }
    }
    
    /**
     * Se déconnecter du serveur
     */
    public void disconnect() {
        connected = false;
        
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            logger.error("Erreur lors de la déconnexion", e);
        }
        
        Platform.runLater(() -> {
            sessionId.set("");
            gameInProgress.set(false);
            players.clear();
        });
        
        logger.info("Déconnecté du serveur");
    }
    
    /**
     * Écouter les messages du serveur
     */
    private void listenForMessages() {
        try {
            String line;
            while (connected && (line = reader.readLine()) != null) {
                handleMessage(line);
            }

            // Si le serveur ferme proprement la connexion (EOF), on le signale aussi.
            if (connected) {
                connected = false;
                Platform.runLater(() -> {
                    if (eventListener != null) {
                        eventListener.onConnectionLost();
                    }
                });
            }
        } catch (IOException e) {
            if (connected) {
                logger.error("Erreur de lecture", e);
                connected = false;
                Platform.runLater(() -> {
                    if (eventListener != null) {
                        eventListener.onConnectionLost();
                    }
                });
            }
        }
    }
    
    /**
     * Traiter un message reçu
     */
    private void handleMessage(String json) {
        try {
            NetworkMessage message = gson.fromJson(json, NetworkMessage.class);

            if (message == null || message.getType() == null) {
                logger.warn("Message invalide reçu: {}", json);
                return;
            }
            
            Platform.runLater(() -> {
                switch (message.getType()) {
                    case SESSION_CREATED -> handleSessionCreated(message);
                    case SESSION_JOINED -> handleSessionJoined(message);
                    case PLAYER_JOINED -> handlePlayerJoined(message);
                    case PLAYER_LEFT -> handlePlayerLeft(message);
                    case PLAYER_READY_UPDATE -> handlePlayerReadyUpdate(message);
                    case GAME_STARTED -> handleGameStarted(message);
                    case TIME_UPDATE -> handleTimeUpdate(message);
                    case PLAYER_FINISHED -> handlePlayerFinished(message);
                    case GAME_ENDED -> handleGameEnded(message);
                    case CHAT_MESSAGE -> handleChatMessage(message);
                    case ERROR -> handleError(message);
                    default -> logger.warn("Type de message inconnu: {}", message.getType());
                }
            });
        } catch (Exception e) {
            logger.error("Erreur lors du traitement du message", e);
        }
    }
    
    // ======================= GESTIONNAIRES DE MESSAGES =======================
    
    private void handleSessionCreated(NetworkMessage message) {
        sessionId.set(message.getSessionId());
        isHost.set(true);

        logger.info("Session créée - sessionId={}", sessionId.get());
        
        // Charger les catégories
        String categoriesJson = message.getData("categories");
        if (categoriesJson != null) {
            List<String> cats = gson.fromJson(categoriesJson, new TypeToken<List<String>>(){}.getType());
            categories.setAll(cats);
        }
        
        players.add(playerName.get());
        
        if (eventListener != null) {
            eventListener.onSessionCreated(sessionId.get());
        }
    }
    
    private void handleSessionJoined(NetworkMessage message) {
        sessionId.set(message.getSessionId());
        isHost.set(false);

        logger.info("Session rejointe - sessionId={}", sessionId.get());
        
        // Charger les joueurs
        String playersJson = message.getData("players");
        if (playersJson != null) {
            List<String> playerList = gson.fromJson(playersJson, new TypeToken<List<String>>(){}.getType());
            players.setAll(playerList);
        }
        
        // Charger les catégories
        String categoriesJson = message.getData("categories");
        if (categoriesJson != null) {
            List<String> cats = gson.fromJson(categoriesJson, new TypeToken<List<String>>(){}.getType());
            categories.setAll(cats);
        }
        
        if (eventListener != null) {
            eventListener.onSessionJoined(sessionId.get());
        }
    }
    
    private void handlePlayerJoined(NetworkMessage message) {
        String newPlayer = message.getData("playerName");
        
        // Mettre à jour la liste des joueurs
        String playersJson = message.getData("players");
        if (playersJson != null) {
            List<String> playerList = gson.fromJson(playersJson, new TypeToken<List<String>>(){}.getType());
            players.setAll(playerList);
        }
        
        if (eventListener != null) {
            eventListener.onPlayerJoined(newPlayer);
        }
    }
    
    private void handlePlayerLeft(NetworkMessage message) {
        String leftPlayerId = message.getData("playerId");
        
        if (eventListener != null) {
            eventListener.onPlayerLeft(leftPlayerId);
        }
    }
    
    private void handlePlayerReadyUpdate(NetworkMessage message) {
        String readyPlayerId = message.getData("playerId");
        boolean ready = Boolean.parseBoolean(message.getData("ready"));
        boolean allReady = Boolean.parseBoolean(message.getData("allReady"));
        
        if (eventListener != null) {
            eventListener.onPlayerReadyChanged(readyPlayerId, ready, allReady);
        }
    }
    
    private void handleGameStarted(NetworkMessage message) {
        currentLetter.set(message.getData("letter"));
        remainingTime.set(Integer.parseInt(message.getData("duration")));
        gameInProgress.set(true);
        
        // Charger les catégories
        String categoriesJson = message.getData("categories");
        if (categoriesJson != null) {
            List<String> cats = gson.fromJson(categoriesJson, new TypeToken<List<String>>(){}.getType());
            categories.setAll(cats);
        }
        
        if (eventListener != null) {
            eventListener.onGameStarted(currentLetter.get(), remainingTime.get());
        }
    }
    
    private void handleTimeUpdate(NetworkMessage message) {
        int remaining = Integer.parseInt(message.getData("remaining"));
        remainingTime.set(remaining);
        
        if (eventListener != null) {
            eventListener.onTimeUpdate(remaining);
        }
    }
    
    private void handlePlayerFinished(NetworkMessage message) {
        String finishedPlayerId = message.getData("playerId");
        
        if (eventListener != null) {
            eventListener.onPlayerFinished(finishedPlayerId);
        }
    }
    
    private void handleGameEnded(NetworkMessage message) {
        gameInProgress.set(false);
        
        String scoresJson = message.getData("scores");
        String answersJson = message.getData("answers");
        
        Map<String, Integer> scores = new HashMap<>();
        Map<String, Map<String, String>> answers = new HashMap<>();
        
        if (scoresJson != null) {
            scores = gson.fromJson(scoresJson, new TypeToken<Map<String, Integer>>(){}.getType());
        }
        if (answersJson != null) {
            answers = gson.fromJson(answersJson, new TypeToken<Map<String, Map<String, String>>>(){}.getType());
        }

        String namesJson = message.getData("playerNames");
        if (namesJson != null) {
            try {
                Map<String, String> names = gson.fromJson(namesJson, new TypeToken<Map<String, String>>(){}.getType());
                if (names != null) {
                    playerNamesById.clear();
                    playerNamesById.putAll(names);
                }
            } catch (Exception e) {
                logger.warn("Impossible de parser playerNames: {}", e.getMessage());
            }
        }

        String validJson = message.getData("validByPlayer");
        if (validJson != null) {
            try {
                Map<String, Map<String, Boolean>> valid = gson.fromJson(
                    validJson,
                    new TypeToken<Map<String, Map<String, Boolean>>>(){}.getType()
                );
                lastValidByPlayer = valid != null ? valid : new HashMap<>();
            } catch (Exception e) {
                logger.warn("Impossible de parser validByPlayer: {}", e.getMessage());
                lastValidByPlayer = new HashMap<>();
            }
        } else {
            lastValidByPlayer = new HashMap<>();
        }

        String pointsJson = message.getData("pointsByPlayer");
        if (pointsJson != null) {
            try {
                Map<String, Map<String, Integer>> pts = gson.fromJson(
                    pointsJson,
                    new TypeToken<Map<String, Map<String, Integer>>>(){}.getType()
                );
                lastPointsByPlayer = pts != null ? pts : new HashMap<>();
            } catch (Exception e) {
                logger.warn("Impossible de parser pointsByPlayer: {}", e.getMessage());
                lastPointsByPlayer = new HashMap<>();
            }
        } else {
            lastPointsByPlayer = new HashMap<>();
        }

        logger.info("Game ended - scores={} playerNames={} ", scores, playerNamesById);
        
        if (eventListener != null) {
            eventListener.onGameEnded(scores, answers);
        }
    }

    public Map<String, Map<String, Boolean>> getLastValidByPlayer() {
        return lastValidByPlayer;
    }

    public Map<String, Map<String, Integer>> getLastPointsByPlayer() {
        return lastPointsByPlayer;
    }
    
    private void handleChatMessage(NetworkMessage message) {
        String senderName = message.getData("playerName");
        String chatText = message.getData("message");
        
        String formattedMessage = senderName + ": " + chatText;
        chatMessages.add(formattedMessage);
        
        if (eventListener != null) {
            eventListener.onChatMessage(senderName, chatText);
        }
    }
    
    private void handleError(NetworkMessage message) {
        String errorMessage = message.getData("message");
        
        if (eventListener != null) {
            eventListener.onError(errorMessage);
        }
    }
    
    // ======================= ENVOI DE MESSAGES =======================
    
    /**
     * Créer une nouvelle session
     */
    public void createSession(String playerName) {
        this.playerName.set(playerName);
        
        NetworkMessage message = new NetworkMessage(NetworkMessage.Type.CREATE_SESSION);
        message.setPlayerId(playerId.get());
        message.putData("playerName", playerName);
        send(message);
    }
    
    /**
     * Rejoindre une session existante
     */
    public void joinSession(String sessionId, String playerName) {
        this.playerName.set(playerName);
        
        NetworkMessage message = new NetworkMessage(NetworkMessage.Type.JOIN_SESSION);
        message.setPlayerId(playerId.get());
        message.setSessionId(sessionId);
        message.putData("playerName", playerName);
        send(message);
    }
    
    /**
     * Quitter la session actuelle
     */
    public void leaveSession() {
        NetworkMessage message = new NetworkMessage(NetworkMessage.Type.LEAVE_SESSION);
        message.setPlayerId(playerId.get());
        message.setSessionId(sessionId.get());
        send(message);
        
        sessionId.set("");
        players.clear();
    }
    
    /**
     * Indiquer que le joueur est prêt
     */
    public void setReady(boolean ready) {
        NetworkMessage message = new NetworkMessage(NetworkMessage.Type.PLAYER_READY);
        message.setPlayerId(playerId.get());
        message.setSessionId(sessionId.get());
        message.putData("ready", String.valueOf(ready));
        send(message);
    }
    
    /**
     * Démarrer la partie (hôte uniquement)
     */
    public void startGame() {
        if (!isHost.get()) return;
        
        NetworkMessage message = new NetworkMessage(NetworkMessage.Type.START_GAME);
        message.setPlayerId(playerId.get());
        message.setSessionId(sessionId.get());
        send(message);
    }
    
    /**
     * Soumettre les réponses
     */
    public void submitAnswers(Map<String, String> answers) {
        NetworkMessage message = new NetworkMessage(NetworkMessage.Type.SUBMIT_ANSWERS);
        message.setPlayerId(playerId.get());
        message.setSessionId(sessionId.get());
        message.putData("answers", gson.toJson(answers));
        send(message);
    }
    
    /**
     * Envoyer un message de chat
     */
    public void sendChatMessage(String text) {
        NetworkMessage message = new NetworkMessage(NetworkMessage.Type.CHAT_MESSAGE);
        message.setPlayerId(playerId.get());
        message.setSessionId(sessionId.get());
        message.putData("playerName", playerName.get());
        message.putData("message", text);
        send(message);
    }
    
    private void send(NetworkMessage message) {
        if (writer != null) {
            writer.println(gson.toJson(message));
        }
    }
    
    // ======================= GETTERS POUR LES PROPRIÉTÉS =======================
    
    public StringProperty playerIdProperty() { return playerId; }
    public StringProperty playerNameProperty() { return playerName; }
    public StringProperty sessionIdProperty() { return sessionId; }
    public StringProperty currentLetterProperty() { return currentLetter; }
    public IntegerProperty remainingTimeProperty() { return remainingTime; }
    public BooleanProperty gameInProgressProperty() { return gameInProgress; }
    public BooleanProperty isHostProperty() { return isHost; }
    public ObservableList<String> getPlayers() { return players; }
    public ObservableList<String> getCategories() { return categories; }
    public ObservableList<String> getChatMessages() { return chatMessages; }

    public MapProperty<String, String> playerNamesByIdProperty() { return playerNamesById; }
    public Map<String, String> getPlayerNamesById() { return playerNamesById.get(); }
    
    public boolean isConnected() { return connected; }
    
    public void setEventListener(ClientEventListener listener) {
        this.eventListener = listener;
    }
    
    // ======================= INTERFACE ÉVÉNEMENTS =======================
    
    /**
     * Interface pour les événements client
     */
    public interface ClientEventListener {
        default void onConnectionError(String error) {}
        default void onConnectionLost() {}
        default void onSessionCreated(String sessionId) {}
        default void onSessionJoined(String sessionId) {}
        default void onPlayerJoined(String playerName) {}
        default void onPlayerLeft(String playerId) {}
        default void onPlayerReadyChanged(String playerId, boolean ready, boolean allReady) {}
        default void onGameStarted(String letter, int duration) {}
        default void onTimeUpdate(int remaining) {}
        default void onPlayerFinished(String playerId) {}
        default void onGameEnded(Map<String, Integer> scores, Map<String, Map<String, String>> answers) {}
        default void onChatMessage(String sender, String message) {}
        default void onError(String error) {}
    }
}
