package com.baccalaureatplus.controller;

import com.baccalaureatplus.model.Category;
import com.baccalaureatplus.model.GameSession;
import com.baccalaureatplus.model.Player;
import com.baccalaureatplus.network.GameClient;
import com.baccalaureatplus.service.GameService;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.ResourceBundle;

/**
 * Contrôleur de l'écran de jeu
 */
public class GameController implements Initializable {
    
    private static final Logger logger = LoggerFactory.getLogger(GameController.class);
    
    @FXML private Label playerNameLabel;
    @FXML private Label letterLabel;
    @FXML private Label timerLabel;
    @FXML private ProgressBar timerProgress;
    @FXML private Label scoreLabel;
    @FXML private VBox categoriesContainer;
    @FXML private Button submitButton;
    @FXML private Button newLetterButton;
    @FXML private Button quitButton;
    
    private final NavigationManager navigation = NavigationManager.getInstance();
    private final GameService gameService = GameService.getInstance();
    
    private GameSession session;
    private Player currentPlayer;
    private Timeline timer;
    private int totalDuration;

    private boolean multiplayerMode;
    private GameClient client;
    
    // Map des champs de saisie par catégorie
    private final Map<Category, TextField> categoryFields = new HashMap<>();

    // Mode multijoueur: catégories = String
    private final Map<String, TextField> multiplayerFields = new HashMap<>();
    
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // Détection robuste: si un GameClient est présent, on est en multijoueur.
        client = navigation.getData("gameClient");
        multiplayerMode = client != null;

        if (multiplayerMode) {
            initMultiplayer();
            return;
        }

        // Mode solo (existant)
        session = gameService.getCurrentSession();
        currentPlayer = gameService.getCurrentPlayer();

        if (session == null || currentPlayer == null) {
            logger.error("Session ou joueur non trouvé");
            navigation.showMainMenu();
            return;
        }

        setupUI();
        setupCategoryFields();
        startGame();

        logger.info("Écran de jeu initialisé pour {}", currentPlayer.getUsername());
    }

    private void initMultiplayer() {
        String playerName = navigation.getData("playerName");

        if (client == null) {
            logger.error("Client multijoueur introuvable");
            navigation.showMainMenu();
            return;
        }

        // UI de base
        playerNameLabel.setText(playerName != null && !playerName.isBlank() ? playerName : "Joueur");
        scoreLabel.setText("0");

        // En multi: pas de nouvelle lettre locale
        newLetterButton.setVisible(false);
        newLetterButton.setManaged(false);

        // Construire les champs dès qu'on a des catégories
        rebuildMultiplayerCategoryFields();
        client.getCategories().addListener((javafx.collections.ListChangeListener<String>) c -> rebuildMultiplayerCategoryFields());

        // Lettre + prompts
        letterLabel.setText("?");
        client.currentLetterProperty().addListener((obs, oldVal, newVal) -> applyMultiplayerLetter(newVal));
        // IMPORTANT: le listener ne se déclenche que si la valeur change.
        // Si la lettre est déjà définie avant l'ouverture de l'écran, on l'affiche immédiatement.
        applyMultiplayerLetter(client.currentLetterProperty().get());

        // Timer (piloté par serveur via TIME_UPDATE)
        Integer configuredDuration = navigation.getData("multiplayerDuration");
        totalDuration = configuredDuration != null && configuredDuration > 0 ? configuredDuration : 0;
        int initialRemaining = client.remainingTimeProperty().get();
        if (initialRemaining > 0) {
            if (totalDuration <= 0) {
                totalDuration = initialRemaining;
            }
            updateTimerDisplay(initialRemaining);
        } else {
            updateTimerDisplay(totalDuration > 0 ? totalDuration : 120);
        }

        client.remainingTimeProperty().addListener((obs, oldVal, newVal) -> {
            int remaining = newVal == null ? 0 : newVal.intValue();
            if (totalDuration <= 0 && remaining > 0) {
                totalDuration = remaining;
            }
            updateTimerDisplay(remaining);
            if (remaining <= 0) {
                handleTimeUpMultiplayer();
            }
        });

        // Boutons
        submitButton.setDisable(false);
        submitButton.setText("✓ Envoyer mes réponses");

        // Résultats: quand le serveur envoie GAME_ENDED, on stocke et on navigue.
        client.setEventListener(new GameClient.ClientEventListener() {
            @Override
            public void onGameEnded(Map<String, Integer> scores, Map<String, Map<String, String>> answers) {
                navigation.putData("multiplayerScores", scores);
                navigation.putData("multiplayerAnswers", answers);
                navigation.putData("multiplayerPlayerNames", new HashMap<>(client.getPlayerNamesById()));
                navigation.putData("multiplayerLetter", client.currentLetterProperty().get());
                navigation.putData("multiplayerValidByPlayer", client.getLastValidByPlayer());
                navigation.putData("multiplayerPointsByPlayer", client.getLastPointsByPlayer());
                navigation.showResults();
            }

            @Override
            public void onConnectionLost() {
                navigation.showMainMenu();
            }

            @Override
            public void onError(String error) {
                logger.warn("Erreur multijoueur: {}", error);
            }
        });

        logger.info("Écran de jeu initialisé (multijoueur) pour {}", playerNameLabel.getText());
    }

    private void applyMultiplayerLetter(String rawLetter) {
        Platform.runLater(() -> {
            String letter = rawLetter == null ? "" : rawLetter.trim();
            if (letter.isEmpty()) {
                letterLabel.setText("?");
                return;
            }
            letterLabel.setText(letter);
            updateMultiplayerPrompts(letter);
        });
    }
    
    /**
     * Configurer l'interface utilisateur
     */
    private void setupUI() {
        playerNameLabel.setText(currentPlayer.getUsername());
        scoreLabel.setText("0");
        
        // Masquer le bouton nouvelle lettre en mode multijoueur
        if (session.getGameMode() == GameSession.GameMode.MULTIPLAYER) {
            newLetterButton.setVisible(false);
            newLetterButton.setManaged(false);
        }
    }
    
    /**
     * Créer les champs de saisie pour chaque catégorie
     */
    private void setupCategoryFields() {
        categoriesContainer.getChildren().clear();
        categoryFields.clear();
        
        logger.info("Setup category fields - session has {} categories", session.getCategories().size());
        for (Category category : session.getCategories()) {
            logger.debug("Adding category field for: {}", category.getName());
            HBox row = createCategoryRow(category);
            categoriesContainer.getChildren().add(row);
        }
        logger.info("Total category fields created: {}", categoryFields.size());
    }
    
    /**
     * Créer une ligne de catégorie
     */
    private HBox createCategoryRow(Category category) {
        HBox row = new HBox(15);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("category-row");
        row.setPadding(new Insets(10, 15, 10, 15));
        
        // Label de la catégorie
        Label label = new Label(category.getName());
        label.getStyleClass().add("category-label");
        label.setMinWidth(150);
        
        // Champ de saisie
        TextField textField = new TextField();
        textField.setPromptText("Entrez un mot commençant par...");
        textField.getStyleClass().add("category-input");
        HBox.setHgrow(textField, Priority.ALWAYS);
        
        // Icône de statut
        Label statusIcon = new Label("⚪");
        statusIcon.getStyleClass().add("category-status");
        
        // Écouter les changements
        textField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.isEmpty()) {
                String letter = session.getCurrentLetter();
                if (newVal.toUpperCase().startsWith(letter)) {
                    statusIcon.setText("✅");
                } else {
                    statusIcon.setText("❌");
                }
            } else {
                statusIcon.setText("⚪");
            }
        });
        
        row.getChildren().addAll(label, textField, statusIcon);
        categoryFields.put(category, textField);
        
        return row;
    }
    
    /**
     * Démarrer la partie
     */
    private void startGame() {
        // Générer une lettre aléatoire si pas encore fait
        if (session.getCurrentLetter() == null || session.getCurrentLetter().isEmpty()) {
            session.generateRandomLetter();
        }
        
        letterLabel.setText(session.getCurrentLetter());
        
        // Mettre à jour les prompts
        String letter = session.getCurrentLetter();
        categoryFields.values().forEach(field -> 
            field.setPromptText("Mot commençant par " + letter + "..."));
        
        // Démarrer le timer
        totalDuration = session.getTimerDuration();
        session.setRemainingTime(totalDuration);
        startTimer();
        
        // Démarrer la session
        session.setGameState(GameSession.GameState.IN_PROGRESS);
        session.setStartTime(java.time.LocalDateTime.now());
        
        // Focus sur le premier champ
        if (!categoryFields.isEmpty()) {
            categoryFields.values().iterator().next().requestFocus();
        }
    }
    
    /**
     * Démarrer le timer
     */
    private void startTimer() {
        if (timer != null) {
            timer.stop();
        }
        
        timer = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            int remaining = session.getRemainingTime() - 1;
            session.setRemainingTime(remaining);
            
            updateTimerDisplay(remaining);
            
            if (remaining <= 0) {
                timer.stop();
                handleTimeUp();
            }
        }));
        timer.setCycleCount(Timeline.INDEFINITE);
        timer.play();
    }
    
    /**
     * Mettre à jour l'affichage du timer
     */
    private void updateTimerDisplay(int remaining) {
        int minutes = remaining / 60;
        int seconds = remaining % 60;
        timerLabel.setText(String.format("%02d:%02d", minutes, seconds));

        double progress = totalDuration > 0 ? (double) remaining / totalDuration : 0.0;
        timerProgress.setProgress(progress);
        
        // Changer la couleur selon le temps restant
        timerLabel.getStyleClass().removeAll("warning", "danger");
        if (remaining <= 10) {
            timerLabel.getStyleClass().add("danger");
        } else if (remaining <= 30) {
            timerLabel.getStyleClass().add("warning");
        }
    }
    
    /**
     * Gérer la fin du temps
     */
    private void handleTimeUp() {
        Platform.runLater(() -> {
            // Désactiver les champs
            categoryFields.values().forEach(field -> field.setDisable(true));
            submitButton.setDisable(true);
            
            // Soumettre automatiquement
            submitAnswers();
        });
    }
    
    @FXML
    private void handleSubmit() {
        if (multiplayerMode) {
            submitMultiplayerAnswers();
            return;
        }

        if (timer != null) {
            timer.stop();
        }
        submitAnswers();
    }
    
    /**
     * Soumettre les réponses
     */
    private void submitAnswers() {
        // Collecter les réponses
        Map<Category, String> answers = new HashMap<>();
        categoryFields.forEach((category, field) -> {
            answers.put(category, field.getText().trim());
        });
        
        // Désactiver les boutons pendant la validation
        submitButton.setDisable(true);
        submitButton.setText("Validation en cours...");
        
        // Enregistrer les réponses et attendre la validation
        gameService.submitAnswers(currentPlayer, answers)
            .thenRunAsync(() -> {
                // Navigation vers les résultats une fois la validation terminée
                javafx.application.Platform.runLater(() -> {
                    navigation.showResults();
                });
            });
    }
    
    @FXML
    private void handleNewLetter() {
        if (multiplayerMode) {
            return;
        }
        // Confirmer le changement de lettre
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Nouvelle lettre");
        alert.setHeaderText("Changer de lettre ?");
        alert.setContentText("Vos réponses actuelles seront effacées.");
        
        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                // Réinitialiser
                session.generateRandomLetter();
                letterLabel.setText(session.getCurrentLetter());
                
                // Effacer les champs
                categoryFields.values().forEach(field -> field.clear());
                
                // Mettre à jour les prompts
                String letter = session.getCurrentLetter();
                categoryFields.values().forEach(field -> 
                    field.setPromptText("Mot commençant par " + letter + "..."));
                
                // Réinitialiser le timer
                session.setRemainingTime(totalDuration);
                startTimer();
                
                logger.info("Nouvelle lettre: {}", letter);
            }
        });
    }
    
    @FXML
    private void handleQuit() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Quitter");
        alert.setHeaderText("Quitter la partie ?");
        alert.setContentText("Votre progression sera perdue.");
        
        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                if (timer != null) {
                    timer.stop();
                }
                gameService.stopTimer();
                navigation.showMainMenu();
            }
        });
    }

    private void rebuildMultiplayerCategoryFields() {
        categoriesContainer.getChildren().clear();
        multiplayerFields.clear();

        for (String categoryName : client.getCategories()) {
            if (categoryName == null || categoryName.isBlank()) continue;
            HBox row = createMultiplayerCategoryRow(categoryName.trim());
            categoriesContainer.getChildren().add(row);
        }
    }

    private HBox createMultiplayerCategoryRow(String categoryName) {
        HBox row = new HBox(15);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("category-row");
        row.setPadding(new Insets(10, 15, 10, 15));

        Label label = new Label(categoryName);
        label.getStyleClass().add("category-label");
        label.setMinWidth(150);

        TextField textField = new TextField();
        textField.getStyleClass().add("category-input");
        HBox.setHgrow(textField, Priority.ALWAYS);

        Label statusIcon = new Label("⚪");
        statusIcon.getStyleClass().add("category-status");

        textField.textProperty().addListener((obs, oldVal, newVal) -> {
            String letter = client.currentLetterProperty().get();
            if (newVal != null && !newVal.isEmpty() && letter != null && !letter.isBlank()) {
                if (newVal.toUpperCase().startsWith(letter.trim().toUpperCase())) {
                    statusIcon.setText("✅");
                } else {
                    statusIcon.setText("❌");
                }
            } else {
                statusIcon.setText("⚪");
            }
        });

        row.getChildren().addAll(label, textField, statusIcon);
        multiplayerFields.put(categoryName, textField);

        // Prompt
        String letter = client.currentLetterProperty().get();
        if (letter != null && !letter.isBlank()) {
            textField.setPromptText("Mot commençant par " + letter.trim() + "...");
        } else {
            textField.setPromptText("Entrez un mot commençant par...");
        }

        return row;
    }

    private void updateMultiplayerPrompts(String letter) {
        if (letter == null) return;
        String l = letter.trim();
        if (l.isEmpty()) return;
        multiplayerFields.values().forEach(field -> field.setPromptText("Mot commençant par " + l + "..."));
    }

    private void submitMultiplayerAnswers() {
        // Collecter les réponses
        Map<String, String> answers = new HashMap<>();
        multiplayerFields.forEach((categoryName, field) -> answers.put(categoryName, field.getText().trim()));

        // Désactiver l'UI
        submitButton.setDisable(true);
        submitButton.setText("Réponses envoyées (en attente...)");
        multiplayerFields.values().forEach(field -> field.setDisable(true));

        // Envoyer au serveur
        client.submitAnswers(answers);
    }

    private void handleTimeUpMultiplayer() {
        // Soumission automatique à la fin du temps (si pas déjà envoyé)
        if (!submitButton.isDisabled()) {
            submitMultiplayerAnswers();
        }
    }
    
    /**
     * Méthode appelée lors de la fermeture de la vue
     */
    public void cleanup() {
        if (timer != null) {
            timer.stop();
        }
    }
}
