package com.baccalaureatplus.controller;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Gestionnaire de navigation entre les écrans
 */
public class NavigationManager {
    
    private static final Logger logger = LoggerFactory.getLogger(NavigationManager.class);
    private static NavigationManager instance;
    
    private Stage primaryStage;
    private final Map<String, Object> sharedData;
    
    // Chemins des vues FXML
    public static final String MAIN_MENU = "/fxml/MainMenu.fxml";
    public static final String GAME = "/fxml/Game.fxml";
    public static final String RESULTS = "/fxml/Results.fxml";
    public static final String MULTIPLAYER_LOBBY = "/fxml/MultiplayerLobby.fxml";
    public static final String CATEGORIES = "/fxml/Categories.fxml";
    public static final String SETTINGS = "/fxml/Settings.fxml";
    public static final String LEADERBOARD = "/fxml/Leaderboard.fxml";
    
    private NavigationManager() {
        this.sharedData = new HashMap<>();
    }
    
    public static synchronized NavigationManager getInstance() {
        if (instance == null) {
            instance = new NavigationManager();
        }
        return instance;
    }
    
    public void setPrimaryStage(Stage stage) {
        this.primaryStage = stage;
    }
    
    /**
     * Initialiser le gestionnaire de navigation
     */
    public void initialize(Stage stage, Scene scene, javafx.scene.layout.StackPane root) {
        this.primaryStage = stage;
        logger.info("NavigationManager initialisé");
    }
    
    public Stage getPrimaryStage() {
        return primaryStage;
    }
    
    /**
     * Naviguer vers une vue
     */
    public void navigateTo(String fxmlPath) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            Parent root = loader.load();
            
            Scene scene = new Scene(root);
            scene.getStylesheets().add(getClass().getResource("/css/style.css").toExternalForm());
            
            primaryStage.setScene(scene);
            primaryStage.show();
            
            logger.info("Navigation vers: {}", fxmlPath);
        } catch (IOException e) {
            logger.error("Erreur lors de la navigation vers {}", fxmlPath, e);
        }
    }
    
    /**
     * Naviguer vers une vue et récupérer le contrôleur
     */
    public <T> T navigateToAndGetController(String fxmlPath) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            Parent root = loader.load();
            
            Scene scene = new Scene(root);
            scene.getStylesheets().add(getClass().getResource("/css/style.css").toExternalForm());
            
            primaryStage.setScene(scene);
            primaryStage.show();
            
            logger.info("Navigation vers: {}", fxmlPath);
            return loader.getController();
        } catch (IOException e) {
            logger.error("Erreur lors de la navigation vers {}", fxmlPath, e);
            return null;
        }
    }
    
    /**
     * Stocker des données partagées entre les écrans
     */
    public void putData(String key, Object value) {
        sharedData.put(key, value);
    }
    
    /**
     * Récupérer des données partagées
     */
    @SuppressWarnings("unchecked")
    public <T> T getData(String key) {
        return (T) sharedData.get(key);
    }
    
    /**
     * Supprimer des données partagées
     */
    public void removeData(String key) {
        sharedData.remove(key);
    }
    
    /**
     * Nettoyer toutes les données partagées
     */
    public void clearData() {
        sharedData.clear();
    }
    
    /**
     * Afficher le menu principal
     */
    public void showMainMenu() {
        navigateTo(MAIN_MENU);
    }
    
    /**
     * Afficher l'écran de jeu
     */
    public void showGame() {
        navigateTo(GAME);
    }
    
    /**
     * Afficher les résultats
     */
    public void showResults() {
        navigateTo(RESULTS);
    }
    
    /**
     * Afficher le lobby multijoueur
     */
    public void showMultiplayerLobby() {
        navigateTo(MULTIPLAYER_LOBBY);
    }
    
    /**
     * Afficher la gestion des catégories
     */
    public void showCategories() {
        navigateTo(CATEGORIES);
    }
    
    /**
     * Afficher les paramètres
     */
    public void showSettings() {
        navigateTo(SETTINGS);
    }
    
    /**
     * Afficher le classement
     */
    public void showLeaderboard() {
        navigateTo(LEADERBOARD);
    }
}
