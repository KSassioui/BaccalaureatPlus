package com.baccalaureatplus.network;

import com.baccalaureatplus.model.Category;
import com.baccalaureatplus.model.GameSession;
import com.baccalaureatplus.model.Player;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Serveur TCP pour le mode multijoueur
 */
public class GameServer {
    
    private static final Logger logger = LoggerFactory.getLogger(GameServer.class);
    private static final int DEFAULT_PORT = 5555;
    // IMPORTANT: le client lit les messages ligne-par-ligne (readLine). Le JSON doit donc tenir sur UNE ligne.
    // Ne pas activer prettyPrinting ici (sinon JSON multi-lignes -> parse error côté client).
    private static final Gson gson = new GsonBuilder().create();
    
    private ServerSocket serverSocket;
    private final int port;
    private boolean running;
    private final ExecutorService clientExecutor;

    private final CountDownLatch startedLatch = new CountDownLatch(1);
    private volatile boolean startedOk;
    private volatile String startError;
    
    // Sessions actives
    private final Map<String, ServerGameSession> sessions;
    // Clients connectés
    private final Map<String, ClientHandler> clients;
    
    // Callback pour les événements
    private ServerEventListener eventListener;
    
    public GameServer() {
        this(DEFAULT_PORT);
    }
    
    public GameServer(int port) {
        this.port = port;
        this.sessions = new ConcurrentHashMap<>();
        this.clients = new ConcurrentHashMap<>();
        this.clientExecutor = Executors.newCachedThreadPool();
    }
    
    /**
     * Démarrer le serveur
     */
    public void start() {
        running = true;
        startedOk = false;
        startError = null;
        // NOTE: si start() est appelé plusieurs fois, on ne réinitialise pas startedLatch.
        // Dans l'app actuelle, un GameServer n'est créé qu'une fois par partie.
        
        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(port);
                startedOk = true;
                startedLatch.countDown();
                logger.info("Serveur démarré sur le port {}", port);
                
                if (eventListener != null) {
                    eventListener.onServerStarted(port);
                }
                
                while (running) {
                    try {
                        Socket clientSocket = serverSocket.accept();
                        logger.info("Nouveau client connecté: {}", clientSocket.getInetAddress());
                        
                        ClientHandler handler = new ClientHandler(clientSocket);
                        clientExecutor.submit(handler);
                    } catch (IOException e) {
                        if (running) {
                            logger.error("Erreur lors de l'acceptation d'un client", e);
                        }
                    }
                }
            } catch (IOException e) {
                logger.error("Erreur lors du démarrage du serveur", e);
                startedOk = false;
                startError = e.getMessage();
                startedLatch.countDown();
                if (eventListener != null) {
                    eventListener.onServerError("Impossible de démarrer le serveur: " + e.getMessage());
                }
            }
        }, "GameServer-Main").start();
    }

    /**
     * Attendre que le serveur soit effectivement démarré (socket bind). Utile avant de connecter un client local.
     */
    public boolean awaitStarted(long timeoutMillis) {
        try {
            boolean signaled = startedLatch.await(Math.max(0, timeoutMillis), TimeUnit.MILLISECONDS);
            return signaled && startedOk;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public String getStartError() {
        return startError;
    }
    
    /**
     * Arrêter le serveur
     */
    public void stop() {
        running = false;
        
        // Déconnecter tous les clients
        clients.values().forEach(ClientHandler::disconnect);
        clients.clear();
        
        // Fermer toutes les sessions
        sessions.clear();
        
        // Fermer le serveur
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            logger.error("Erreur lors de la fermeture du serveur", e);
        }
        
        clientExecutor.shutdown();
        logger.info("Serveur arrêté");
        
        if (eventListener != null) {
            eventListener.onServerStopped();
        }
    }
    
    /**
     * Créer une nouvelle session de jeu
     */
    public String createSession(String hostId) {
        ServerGameSession session = new ServerGameSession();
        session.setHostId(hostId);
        sessions.put(session.getSessionId(), session);
        
        logger.info("Session créée: {} par {}", session.getSessionId(), hostId);
        return session.getSessionId();
    }
    
    /**
     * Obtenir une session par son ID
     */
    public ServerGameSession getSession(String sessionId) {
        return sessions.get(sessionId);
    }
    
    /**
     * Diffuser un message à tous les clients d'une session
     */
    private void broadcastToSession(String sessionId, NetworkMessage message) {
        ServerGameSession session = sessions.get(sessionId);
        if (session == null) return;
        
        String json = gson.toJson(message);
        session.getPlayerIds().forEach(playerId -> {
            ClientHandler client = clients.get(playerId);
            if (client != null) {
                client.send(json);
            }
        });
    }
    
    public void setEventListener(ServerEventListener listener) {
        this.eventListener = listener;
    }
    
    public int getPort() {
        return port;
    }
    
    public boolean isRunning() {
        return running;
    }
    
    public Collection<ServerGameSession> getActiveSessions() {
        return sessions.values();
    }
    
    // ======================= CLIENT HANDLER =======================
    
    /**
     * Gestionnaire de client
     */
    private class ClientHandler implements Runnable {
        
        private final Socket socket;
        private BufferedReader reader;
        private PrintWriter writer;
        private String playerId;
        private String sessionId;
        private boolean connected;
        
        public ClientHandler(Socket socket) {
            this.socket = socket;
            this.connected = true;
        }
        
        @Override
        public void run() {
            try {
                reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                writer = new PrintWriter(socket.getOutputStream(), true);
                
                String line;
                while (connected && (line = reader.readLine()) != null) {
                    handleMessage(line);
                }
            } catch (IOException e) {
                if (connected) {
                    logger.error("Erreur de communication avec le client", e);
                }
            } finally {
                disconnect();
            }
        }
        
        /**
         * Traiter un message reçu
         */
        private void handleMessage(String json) {
            try {
                NetworkMessage message = gson.fromJson(json, NetworkMessage.class);
                
                switch (message.getType()) {
                    case JOIN_SESSION -> handleJoinSession(message);
                    case CREATE_SESSION -> handleCreateSession(message);
                    case PLAYER_READY -> handlePlayerReady(message);
                    case START_GAME -> handleStartGame(message);
                    case SUBMIT_ANSWERS -> handleSubmitAnswers(message);
                    case CHAT_MESSAGE -> handleChatMessage(message);
                    case LEAVE_SESSION -> handleLeaveSession(message);
                    default -> logger.warn("Type de message inconnu: {}", message.getType());
                }
            } catch (Exception e) {
                logger.error("Erreur lors du traitement du message", e);
                sendError("Erreur de traitement: " + e.getMessage());
            }
        }
        
        private void handleCreateSession(NetworkMessage message) {
            playerId = message.getPlayerId();
            String playerName = message.getData("playerName");
            
            // Créer la session
            ServerGameSession session = new ServerGameSession();
            session.setHostId(playerId);
            session.addPlayer(playerId, playerName);
            sessions.put(session.getSessionId(), session);
            
            sessionId = session.getSessionId();
            clients.put(playerId, this);
            
            // Répondre avec l'ID de session
            NetworkMessage response = new NetworkMessage(NetworkMessage.Type.SESSION_CREATED);
            response.setSessionId(session.getSessionId());
            response.putData("categories", gson.toJson(session.getCategories()));
            send(gson.toJson(response));
            
            logger.info("Session {} créée par {}", sessionId, playerName);
        }
        
        private void handleJoinSession(NetworkMessage message) {
            playerId = message.getPlayerId();
            sessionId = message.getSessionId();
            String playerName = message.getData("playerName");
            
            ServerGameSession session = sessions.get(sessionId);
            if (session == null) {
                sendError("Session introuvable: " + sessionId);
                return;
            }
            
            if (session.getState() != GameSession.GameState.WAITING) {
                sendError("La partie a déjà commencé");
                return;
            }
            
            // Ajouter le joueur
            session.addPlayer(playerId, playerName);
            clients.put(playerId, this);
            
            // Confirmer au joueur
            NetworkMessage response = new NetworkMessage(NetworkMessage.Type.SESSION_JOINED);
            response.setSessionId(sessionId);
            response.putData("players", gson.toJson(session.getPlayerNames()));
            response.putData("categories", gson.toJson(session.getCategories()));
            send(gson.toJson(response));
            
            // Notifier les autres joueurs
            NetworkMessage notification = new NetworkMessage(NetworkMessage.Type.PLAYER_JOINED);
            notification.setSessionId(sessionId);
            notification.putData("playerName", playerName);
            notification.putData("players", gson.toJson(session.getPlayerNames()));
            broadcastToSession(sessionId, notification);
            
            logger.info("{} a rejoint la session {}", playerName, sessionId);
        }
        
        private void handlePlayerReady(NetworkMessage message) {
            ServerGameSession session = sessions.get(sessionId);
            if (session == null) return;
            
            boolean ready = Boolean.parseBoolean(message.getData("ready"));
            session.setPlayerReady(playerId, ready);
            
            // Notifier tous les joueurs
            NetworkMessage notification = new NetworkMessage(NetworkMessage.Type.PLAYER_READY_UPDATE);
            notification.setSessionId(sessionId);
            notification.putData("playerId", playerId);
            notification.putData("ready", String.valueOf(ready));
            notification.putData("allReady", String.valueOf(session.allPlayersReady()));
            broadcastToSession(sessionId, notification);
        }
        
        private void handleStartGame(NetworkMessage message) {
            ServerGameSession session = sessions.get(sessionId);
            if (session == null) return;
            
            // Vérifier que c'est l'hôte
            if (!playerId.equals(session.getHostId())) {
                sendError("Seul l'hôte peut démarrer la partie");
                return;
            }
            
            // Démarrer la partie
            session.start();
            
            // Notifier tous les joueurs
            NetworkMessage notification = new NetworkMessage(NetworkMessage.Type.GAME_STARTED);
            notification.setSessionId(sessionId);
            notification.putData("letter", session.getLetter());
            notification.putData("duration", String.valueOf(session.getDuration()));
            notification.putData("categories", gson.toJson(session.getCategories()));
            broadcastToSession(sessionId, notification);
            
            logger.info("Partie démarrée - Session: {}, Lettre: {}", sessionId, session.getLetter());
            
            // Démarrer le timer côté serveur
            startSessionTimer(session);
        }
        
        private void handleSubmitAnswers(NetworkMessage message) {
            ServerGameSession session = sessions.get(sessionId);
            if (session == null) return;
            
            String answersJson = message.getData("answers");
            session.submitAnswers(playerId, answersJson);
            
            // Notifier que le joueur a fini
            NetworkMessage notification = new NetworkMessage(NetworkMessage.Type.PLAYER_FINISHED);
            notification.setSessionId(sessionId);
            notification.putData("playerId", playerId);
            broadcastToSession(sessionId, notification);
            
            // Vérifier si tous ont fini
            if (session.allPlayersFinished()) {
                endSession(session);
            }
        }
        
        private void handleChatMessage(NetworkMessage message) {
            String chatText = message.getData("message");
            String playerName = message.getData("playerName");
            
            // Diffuser à tous les joueurs de la session
            NetworkMessage notification = new NetworkMessage(NetworkMessage.Type.CHAT_MESSAGE);
            notification.setSessionId(sessionId);
            notification.putData("playerName", playerName);
            notification.putData("message", chatText);
            broadcastToSession(sessionId, notification);
        }
        
        private void handleLeaveSession(NetworkMessage message) {
            ServerGameSession session = sessions.get(sessionId);
            if (session != null) {
                session.removePlayer(playerId);
                
                // Notifier les autres
                NetworkMessage notification = new NetworkMessage(NetworkMessage.Type.PLAYER_LEFT);
                notification.setSessionId(sessionId);
                notification.putData("playerId", playerId);
                broadcastToSession(sessionId, notification);
                
                // Supprimer la session si vide
                if (session.getPlayerIds().isEmpty()) {
                    sessions.remove(sessionId);
                }
            }
            
            clients.remove(playerId);
            sessionId = null;
        }
        
        public void send(String message) {
            if (writer != null) {
                writer.println(message);
            }
        }
        
        private void sendError(String errorMessage) {
            NetworkMessage error = new NetworkMessage(NetworkMessage.Type.ERROR);
            error.putData("message", errorMessage);
            send(gson.toJson(error));
        }
        
        public void disconnect() {
            connected = false;
            
            // Quitter la session proprement
            if (sessionId != null) {
                handleLeaveSession(new NetworkMessage(NetworkMessage.Type.LEAVE_SESSION));
            }
            
            try {
                if (socket != null && !socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException e) {
                logger.error("Erreur lors de la déconnexion", e);
            }
        }
    }
    
    /**
     * Démarrer le timer pour une session
     */
    private void startSessionTimer(ServerGameSession session) {
        Timer timer = new Timer();
        timer.scheduleAtFixedRate(new TimerTask() {
            int remaining = session.getDuration();
            
            @Override
            public void run() {
                remaining--;
                
                // Envoyer la mise à jour du temps
                NetworkMessage timeUpdate = new NetworkMessage(NetworkMessage.Type.TIME_UPDATE);
                timeUpdate.setSessionId(session.getSessionId());
                timeUpdate.putData("remaining", String.valueOf(remaining));
                broadcastToSession(session.getSessionId(), timeUpdate);
                
                if (remaining <= 0) {
                    timer.cancel();
                    endSession(session);
                }
            }
        }, 1000, 1000);
    }
    
    /**
     * Terminer une session
     */
    private void endSession(ServerGameSession session) {
        session.end();
        
        // Calculer les résultats
        ServerGameSession.ScoreDetails details = session.calculateScoresWithDetails();
        Map<String, Integer> scores = details.scores;
        
        // Notifier tous les joueurs
        NetworkMessage notification = new NetworkMessage(NetworkMessage.Type.GAME_ENDED);
        notification.setSessionId(session.getSessionId());
        notification.putData("scores", gson.toJson(scores));
        notification.putData("answers", gson.toJson(session.getAllAnswers()));
        notification.putData("playerNames", gson.toJson(session.getPlayersMap()));
        notification.putData("validByPlayer", gson.toJson(details.validByPlayer));
        notification.putData("pointsByPlayer", gson.toJson(details.pointsByPlayer));
        broadcastToSession(session.getSessionId(), notification);
        
        logger.info("Partie terminée - Session: {}", session.getSessionId());
    }
    
    // ======================= INTERFACES =======================
    
    /**
     * Interface pour les événements serveur
     */
    public interface ServerEventListener {
        void onServerStarted(int port);
        void onServerStopped();
        void onServerError(String error);
        void onClientConnected(String clientId);
        void onClientDisconnected(String clientId);
    }
}
