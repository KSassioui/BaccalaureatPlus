package com.baccalaureatplus.controller;

import com.baccalaureatplus.network.GameClient;
import com.baccalaureatplus.network.GameServer;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.util.Map;
import java.util.ResourceBundle;

/**
 * Contrôleur du lobby multijoueur
 */
public class MultiplayerLobbyController implements Initializable, GameClient.ClientEventListener {
    
    private static final Logger logger = LoggerFactory.getLogger(MultiplayerLobbyController.class);
    
    @FXML private Label sessionIdLabel;
    @FXML private Button copyButton;
    @FXML private ListView<String> playersListView;
    @FXML private Label playersCountLabel;
    @FXML private CheckBox readyCheckBox;
    @FXML private VBox hostConfigSection;
    @FXML private Spinner<Integer> durationSpinner;
    @FXML private Button manageCategoriesButton;
    @FXML private Button startGameButton;
    @FXML private ListView<String> chatListView;
    @FXML private TextField chatInput;
    @FXML private Button sendChatButton;
    @FXML private Label statusLabel;
    @FXML private Button leaveButton;
    
    private final NavigationManager navigation = NavigationManager.getInstance();
    
    private GameClient client;
    private GameServer server;
    private boolean isHost;
    
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // Récupérer le client et les informations
        client = navigation.getData("gameClient");
        server = navigation.getData("gameServer");
        isHost = Boolean.TRUE.equals(navigation.getData("isHost"));
        
        if (client == null) {
            logger.error("Client non trouvé");
            navigation.showMainMenu();
            return;
        }
        
        // Configurer l'écouteur d'événements
        client.setEventListener(this);
        
        setupUI();
        setupBindings();
        
        logger.info("Lobby multijoueur initialisé - Host: {}", isHost);
    }
    
    /**
     * Configurer l'interface utilisateur
     */
    private void setupUI() {
        // Afficher/masquer la section hôte
        hostConfigSection.setVisible(isHost);
        hostConfigSection.setManaged(isHost);
        
        // Configuration du spinner
        SpinnerValueFactory<Integer> valueFactory = 
            new SpinnerValueFactory.IntegerSpinnerValueFactory(30, 300, 120, 10);
        durationSpinner.setValueFactory(valueFactory);
        
        // Liste des joueurs
        playersListView.setItems(client.getPlayers());
        
        // Chat
        chatListView.setItems(client.getChatMessages());
    }
    
    /**
     * Configurer les bindings
     */
    private void setupBindings() {
        // Code à partager : si on a un "joinCode" (local: host+port+session) on l'affiche,
        // sinon on retombe sur l'ID de session (central).
        String joinCode = navigation.getData("joinCode");
        if (joinCode != null && !joinCode.trim().isEmpty()) {
            sessionIdLabel.setText(joinCode.trim());
            copyButton.setDisable(false);
            statusLabel.setText("Code unique prêt à partager");
        } else {
            sessionIdLabel.textProperty().bind(client.sessionIdProperty());

            // Tant que le code n'est pas reçu, on désactive le bouton Copier et on affiche un statut.
            copyButton.setDisable(true);
            statusLabel.setText("En attente du code de session...");
            client.sessionIdProperty().addListener((obs, oldVal, newVal) -> {
                String code = newVal == null ? "" : newVal.trim();
                boolean hasCode = !code.isEmpty();
                copyButton.setDisable(!hasCode);
                if (hasCode) {
                    statusLabel.setText("Code de session reçu");
                }
            });
        }
        
        // Nombre de joueurs - Utiliser un binding direct avec la taille de la liste
        javafx.beans.binding.IntegerBinding sizeBinding = javafx.beans.binding.Bindings.size(client.getPlayers());
        playersCountLabel.textProperty().bind(
            javafx.beans.binding.Bindings.createStringBinding(
                () -> sizeBinding.get() + "/8 joueurs",
                sizeBinding
            )
        );
        
        // Activer le bouton de démarrage quand tous sont prêts
        if (isHost) {
            startGameButton.setDisable(true);
        }
    }
    
    /**
     * Mettre à jour le compteur de joueurs (non utilisé avec le binding)
     */
    private void updatePlayersCount() {
        int count = client.getPlayers().size();
        playersCountLabel.setText(count + "/8 joueurs");
    }
    
    @FXML
    private void handleCopySessionId() {
        String code = sessionIdLabel.getText();
        code = code == null ? "" : code.trim();
        if (code.isEmpty()) {
            showError("Le code de session n'est pas encore disponible");
            return;
        }

        Clipboard clipboard = Clipboard.getSystemClipboard();
        ClipboardContent content = new ClipboardContent();
        content.putString(code);
        clipboard.setContent(content);

        showInfo("Copié !", "Code: " + code + "\n\n(Le code a été copié dans le presse-papiers)");
    }
    
    @FXML
    private void handleReadyToggle() {
        client.setReady(readyCheckBox.isSelected());
    }
    
    @FXML
    private void handleManageCategories() {
        // TODO: Ouvrir un dialog de gestion des catégories
        navigation.showCategories();
    }
    
    @FXML
    private void handleStartGame() {
        if (!isHost) return;
        
        client.startGame();
    }
    
    @FXML
    private void handleSendChat() {
        String message = chatInput.getText().trim();
        if (!message.isEmpty()) {
            client.sendChatMessage(message);
            chatInput.clear();
        }
    }
    
    @FXML
    private void handleLeave() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Quitter");
        alert.setHeaderText("Quitter le salon ?");
        alert.setContentText("Êtes-vous sûr de vouloir quitter ?");
        
        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                cleanup();
                navigation.showMainMenu();
            }
        });
    }
    
    /**
     * Nettoyer les ressources
     */
    private void cleanup() {
        if (client != null) {
            client.leaveSession();
            client.disconnect();
        }
        
        if (server != null && isHost) {
            server.stop();
        }
        
        navigation.removeData("gameClient");
        navigation.removeData("gameServer");
        navigation.removeData("joinCode");
    }
    
    // ============= ÉVÉNEMENTS CLIENT =============
    
    @Override
    public void onPlayerJoined(String playerName) {
        Platform.runLater(() -> {
            statusLabel.setText(playerName + " a rejoint le salon");
            updatePlayersCount();
        });
    }
    
    @Override
    public void onPlayerLeft(String playerId) {
        Platform.runLater(() -> {
            statusLabel.setText("Un joueur a quitté le salon");
            updatePlayersCount();
        });
    }
    
    @Override
    public void onPlayerReadyChanged(String playerId, boolean ready, boolean allReady) {
        Platform.runLater(() -> {
            if (isHost) {
                startGameButton.setDisable(!allReady || client.getPlayers().size() < 2);
            }
            statusLabel.setText(allReady ? "Tous les joueurs sont prêts !" : "En attente...");
        });
    }
    
    @Override
    public void onGameStarted(String letter, int duration) {
        Platform.runLater(() -> {
            // Stocker les informations
            navigation.putData("multiplayerLetter", letter);
            navigation.putData("multiplayerDuration", duration);
            
            // Naviguer vers l'écran de jeu
            navigation.showGame();
        });
    }
    
    @Override
    public void onChatMessage(String sender, String message) {
        Platform.runLater(() -> {
            // Auto-scroll vers le dernier message
            chatListView.scrollTo(chatListView.getItems().size() - 1);
        });
    }
    
    @Override
    public void onConnectionLost() {
        Platform.runLater(() -> {
            showError("Connexion perdue avec le serveur");
            navigation.showMainMenu();
        });
    }
    
    @Override
    public void onError(String error) {
        Platform.runLater(() -> {
            showError(error);
        });
    }
    
    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Erreur");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
