package com.baccalaureatplus;

import com.baccalaureatplus.controller.NavigationManager;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.Objects;

/**
 * Classe principale de l'application Baccalauréat+
 * Point d'entrée de l'application JavaFX
 */
public class MainApp extends Application {
    
    private static final Logger logger = LoggerFactory.getLogger(MainApp.class);
    
    public static final String APP_NAME = "Baccalauréat+ | لعبة الحروف";
    public static final String APP_VERSION = "1.0.0";
    public static final int DEFAULT_WIDTH = 1200;
    public static final int DEFAULT_HEIGHT = 800;
    public static final int MIN_WIDTH = 900;
    public static final int MIN_HEIGHT = 600;
    
    private static Stage primaryStage;
    
    @Override
    public void init() throws Exception {
        logger.info("Initialisation de l'application {} v{}", APP_NAME, APP_VERSION);
        // Mode Firestore: aucune base de données locale MySQL/PostgreSQL n'est initialisée.
        logger.info("Mode Firestore activé - aucune base de données locale");
    }
    
    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        
        try {
            // Créer la scène racine
            StackPane root = new StackPane();
            Scene scene = new Scene(root, DEFAULT_WIDTH, DEFAULT_HEIGHT);
            
            // Charger le CSS
            loadStylesheet(scene);
            
            // Configurer la fenêtre principale
            configureStage(stage, scene);
            
            // Initialiser le gestionnaire de navigation
            NavigationManager navigation = NavigationManager.getInstance();
            navigation.initialize(stage, scene, root);
            
            // Afficher le menu principal
            navigation.showMainMenu();
            
            // Afficher la fenêtre
            stage.show();
            
            logger.info("Application démarrée avec succès");
            
        } catch (Exception e) {
            logger.error("Erreur lors du démarrage de l'application", e);
            showErrorDialog("Erreur de démarrage", 
                "Impossible de démarrer l'application.\n" + e.getMessage());
            Platform.exit();
        }
    }
    
    /**
     * Configurer la fenêtre principale
     */
    private void configureStage(Stage stage, Scene scene) {
        stage.setTitle(APP_NAME);
        stage.setScene(scene);
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        stage.setWidth(DEFAULT_WIDTH);
        stage.setHeight(DEFAULT_HEIGHT);
        stage.centerOnScreen();
        
        // Charger l'icône de l'application
        loadAppIcon(stage);
        
        // Gérer la fermeture
        stage.setOnCloseRequest(event -> {
            logger.info("Fermeture de l'application demandée");
            shutdown();
        });
    }
    
    /**
     * Charger la feuille de style CSS
     */
    private void loadStylesheet(Scene scene) {
        try {
            String css = Objects.requireNonNull(
                getClass().getResource("/css/style.css")
            ).toExternalForm();
            scene.getStylesheets().add(css);
            logger.debug("Feuille de style chargée");
        } catch (Exception e) {
            logger.warn("Impossible de charger la feuille de style: {}", e.getMessage());
        }
    }
    
    /**
     * Charger l'icône de l'application
     */
    private void loadAppIcon(Stage stage) {
        try {
            InputStream iconStream = getClass().getResourceAsStream("/images/icon.png");
            if (iconStream != null) {
                stage.getIcons().add(new Image(iconStream));
                logger.debug("Icône de l'application chargée");
            }
        } catch (Exception e) {
            logger.warn("Impossible de charger l'icône: {}", e.getMessage());
        }
    }
    
    /**
     * Afficher une boîte de dialogue d'erreur
     */
    private void showErrorDialog(String title, String message) {
        javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
            javafx.scene.control.Alert.AlertType.ERROR
        );
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    
    @Override
    public void stop() {
        logger.info("Arrêt de l'application");
        shutdown();
    }
    
    /**
     * Arrêter proprement l'application
     */
    private void shutdown() {
        try {
            // Fermer les connexions réseau
            NavigationManager navigation = NavigationManager.getInstance();
            // Le NavigationManager gère la déconnexion si nécessaire
            
            logger.info("Application arrêtée proprement");
        } catch (Exception e) {
            logger.error("Erreur lors de l'arrêt de l'application", e);
        }
    }
    
    /**
     * Obtenir la fenêtre principale
     */
    public static Stage getPrimaryStage() {
        return primaryStage;
    }
    
    /**
     * Changer le thème de l'application
     */
    public static void setTheme(String theme) {
        if (primaryStage == null || primaryStage.getScene() == null) return;
        
        Scene scene = primaryStage.getScene();
        scene.getStylesheets().clear();
        
        try {
            String baseCss = Objects.requireNonNull(
                MainApp.class.getResource("/css/style.css")
            ).toExternalForm();
            scene.getStylesheets().add(baseCss);
            
            if ("dark".equalsIgnoreCase(theme)) {
                // Le thème sombre est géré par la classe CSS .dark-theme
                scene.getRoot().getStyleClass().add("dark-theme");
                logger.info("Thème sombre activé");
            } else {
                scene.getRoot().getStyleClass().remove("dark-theme");
                logger.info("Thème clair activé");
            }
        } catch (Exception e) {
            logger.error("Erreur lors du changement de thème", e);
        }
    }
    
    /**
     * Point d'entrée principal
     */
    public static void main(String[] args) {
        logger.info("Démarrage de {} v{}", APP_NAME, APP_VERSION);
        launch(args);
    }
}
