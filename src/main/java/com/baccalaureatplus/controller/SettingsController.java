package com.baccalaureatplus.controller;

import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Properties;
import java.util.ResourceBundle;

/**
 * Contrôleur de la page des paramètres
 */
public class SettingsController implements Initializable {
    
    private static final Logger logger = LoggerFactory.getLogger(SettingsController.class);
    
    // Base de données
    @FXML private ComboBox<String> dbTypeCombo;
    @FXML private TextField dbHostField;
    @FXML private TextField dbPortField;
    @FXML private TextField dbNameField;
    @FXML private TextField dbUserField;
    @FXML private PasswordField dbPasswordField;
    @FXML private Button testDbButton;
    @FXML private Label dbStatusLabel;
    
    // API
    @FXML private ComboBox<String> apiTypeCombo;
    @FXML private TextField apiUrlField;
    @FXML private TextField apiKeyField;
    @FXML private Spinner<Integer> apiTimeoutSpinner;
    @FXML private CheckBox useLocalCacheCheckBox;
    @FXML private Button testApiButton;
    @FXML private Label apiStatusLabel;
    
    // Jeu
    @FXML private Spinner<Integer> roundTimeSpinner;
    @FXML private Spinner<Integer> roundsPerGameSpinner;
    @FXML private Spinner<Integer> pointsCorrectSpinner;
    @FXML private Spinner<Integer> pointsUniqueSpinner;
    @FXML private CheckBox allowDuplicatesCheckBox;
    
    // Interface
    @FXML private ComboBox<String> themeCombo;
    @FXML private ComboBox<String> languageCombo;
    @FXML private CheckBox soundEnabledCheckBox;
    @FXML private Slider soundVolumeSlider;
    @FXML private CheckBox animationsCheckBox;
    
    // Réseau
    @FXML private TextField serverPortField;
    @FXML private Spinner<Integer> maxPlayersSpinner;
    @FXML private TextField defaultServerField;
    
    // Actions
    @FXML private Button saveButton;
    @FXML private Button resetButton;
    @FXML private Button backButton;
    @FXML private VBox mainContainer;
    
    private final NavigationManager navigation = NavigationManager.getInstance();
    
    private Properties dbProperties;
    private Properties apiProperties;
    private Properties gameProperties;
    
    private static final String CONFIG_DIR = "config/";
    private static final String DB_CONFIG_FILE = CONFIG_DIR + "database.properties";
    private static final String API_CONFIG_FILE = CONFIG_DIR + "api.properties";
    private static final String GAME_CONFIG_FILE = CONFIG_DIR + "game.properties";
    
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupComboBoxes();
        setupSpinners();
        loadConfigurations();
        setupListeners();
        
        logger.info("Paramètres initialisés");
    }
    
    /**
     * Configurer les ComboBox
     */
    private void setupComboBoxes() {
        // Types de base de données
        dbTypeCombo.getItems().addAll("MySQL", "PostgreSQL", "SQLite");
        dbTypeCombo.setValue("MySQL");
        
        // Types d'API
        apiTypeCombo.getItems().addAll(
            "Dictionary API (dictionaryapi.dev)",
            "Datamuse API",
            "Wikipedia API",
            "API personnalisée"
        );
        apiTypeCombo.setValue("Dictionary API (dictionaryapi.dev)");
        
        // Thèmes
        themeCombo.getItems().addAll("Clair", "Sombre", "Système");
        themeCombo.setValue("Clair");
        
        // Langues
        languageCombo.getItems().addAll("Français", "العربية", "English");
        languageCombo.setValue("Français");
    }
    
    /**
     * Configurer les Spinners
     */
    private void setupSpinners() {
        apiTimeoutSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(5, 60, 10));
        roundTimeSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(30, 300, 60));
        roundsPerGameSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 20, 10));
        pointsCorrectSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(5, 50, 10));
        pointsUniqueSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(10, 100, 20));
        maxPlayersSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(2, 10, 4));
    }
    
    /**
     * Configurer les écouteurs
     */
    private void setupListeners() {
        // Changer le port selon le type de BDD
        dbTypeCombo.setOnAction(e -> {
            String type = dbTypeCombo.getValue();
            switch (type) {
                case "MySQL":
                    dbPortField.setText("3306");
                    break;
                case "PostgreSQL":
                    dbPortField.setText("5432");
                    break;
                case "SQLite":
                    dbPortField.setText("");
                    dbPortField.setDisable(true);
                    dbHostField.setDisable(true);
                    break;
            }
            if (!type.equals("SQLite")) {
                dbPortField.setDisable(false);
                dbHostField.setDisable(false);
            }
        });
        
        // Changer l'URL selon le type d'API
        apiTypeCombo.setOnAction(e -> {
            String type = apiTypeCombo.getValue();
            switch (type) {
                case "Dictionary API (dictionaryapi.dev)":
                    apiUrlField.setText("https://api.dictionaryapi.dev/api/v2/entries/");
                    apiKeyField.setDisable(true);
                    break;
                case "Datamuse API":
                    apiUrlField.setText("https://api.datamuse.com/words");
                    apiKeyField.setDisable(true);
                    break;
                case "Wikipedia API":
                    apiUrlField.setText("https://fr.wikipedia.org/w/api.php");
                    apiKeyField.setDisable(true);
                    break;
                case "API personnalisée":
                    apiUrlField.setText("");
                    apiKeyField.setDisable(false);
                    break;
            }
        });
        
        // Activer/désactiver le volume selon le son
        soundEnabledCheckBox.selectedProperty().addListener((obs, oldVal, newVal) -> {
            soundVolumeSlider.setDisable(!newVal);
        });
    }
    
    /**
     * Charger les configurations
     */
    private void loadConfigurations() {
        loadDatabaseConfig();
        loadApiConfig();
        loadGameConfig();
    }
    
    private void loadDatabaseConfig() {
        dbProperties = new Properties();
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(DB_CONFIG_FILE)) {
            if (is != null) {
                dbProperties.load(is);
                
                String type = dbProperties.getProperty("db.type", "MySQL");
                dbTypeCombo.setValue(type);
                dbHostField.setText(dbProperties.getProperty("db.host", "localhost"));
                dbPortField.setText(dbProperties.getProperty("db.port", "3306"));
                dbNameField.setText(dbProperties.getProperty("db.name", "baccalaureat_plus"));
                dbUserField.setText(dbProperties.getProperty("db.user", "root"));
                dbPasswordField.setText(dbProperties.getProperty("db.password", ""));
            }
        } catch (IOException e) {
            logger.warn("Configuration BDD non trouvée, utilisation des valeurs par défaut");
            setDefaultDbValues();
        }
    }
    
    private void setDefaultDbValues() {
        dbTypeCombo.setValue("MySQL");
        dbHostField.setText("localhost");
        dbPortField.setText("3306");
        dbNameField.setText("baccalaureat_plus");
        dbUserField.setText("root");
        dbPasswordField.setText("");
    }
    
    private void loadApiConfig() {
        apiProperties = new Properties();
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(API_CONFIG_FILE)) {
            if (is != null) {
                apiProperties.load(is);
                
                String type = apiProperties.getProperty("api.type", "Dictionary API (dictionaryapi.dev)");
                apiTypeCombo.setValue(type);
                apiUrlField.setText(apiProperties.getProperty("api.url", "https://api.dictionaryapi.dev/api/v2/entries/"));
                apiKeyField.setText(apiProperties.getProperty("api.key", ""));
                apiTimeoutSpinner.getValueFactory().setValue(Integer.parseInt(apiProperties.getProperty("api.timeout", "10")));
                useLocalCacheCheckBox.setSelected(Boolean.parseBoolean(apiProperties.getProperty("api.useCache", "true")));
            }
        } catch (IOException e) {
            logger.warn("Configuration API non trouvée, utilisation des valeurs par défaut");
            setDefaultApiValues();
        }
    }
    
    private void setDefaultApiValues() {
        apiTypeCombo.setValue("Dictionary API (dictionaryapi.dev)");
        apiUrlField.setText("https://api.dictionaryapi.dev/api/v2/entries/");
        apiKeyField.setText("");
        apiTimeoutSpinner.getValueFactory().setValue(10);
        useLocalCacheCheckBox.setSelected(true);
    }
    
    private void loadGameConfig() {
        gameProperties = new Properties();
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(GAME_CONFIG_FILE)) {
            if (is != null) {
                gameProperties.load(is);
                
                roundTimeSpinner.getValueFactory().setValue(Integer.parseInt(gameProperties.getProperty("game.roundTime", "60")));
                roundsPerGameSpinner.getValueFactory().setValue(Integer.parseInt(gameProperties.getProperty("game.roundsPerGame", "10")));
                pointsCorrectSpinner.getValueFactory().setValue(Integer.parseInt(gameProperties.getProperty("game.pointsCorrect", "10")));
                pointsUniqueSpinner.getValueFactory().setValue(Integer.parseInt(gameProperties.getProperty("game.pointsUnique", "20")));
                allowDuplicatesCheckBox.setSelected(Boolean.parseBoolean(gameProperties.getProperty("game.allowDuplicates", "false")));
                
                themeCombo.setValue(gameProperties.getProperty("ui.theme", "Clair"));
                languageCombo.setValue(gameProperties.getProperty("ui.language", "Français"));
                soundEnabledCheckBox.setSelected(Boolean.parseBoolean(gameProperties.getProperty("ui.soundEnabled", "true")));
                soundVolumeSlider.setValue(Double.parseDouble(gameProperties.getProperty("ui.soundVolume", "0.8")));
                animationsCheckBox.setSelected(Boolean.parseBoolean(gameProperties.getProperty("ui.animations", "true")));
                
                serverPortField.setText(gameProperties.getProperty("network.serverPort", "5555"));
                maxPlayersSpinner.getValueFactory().setValue(Integer.parseInt(gameProperties.getProperty("network.maxPlayers", "4")));
                defaultServerField.setText(gameProperties.getProperty("network.defaultServer", "localhost"));
            }
        } catch (IOException e) {
            logger.warn("Configuration jeu non trouvée, utilisation des valeurs par défaut");
            setDefaultGameValues();
        }
    }
    
    private void setDefaultGameValues() {
        roundTimeSpinner.getValueFactory().setValue(60);
        roundsPerGameSpinner.getValueFactory().setValue(10);
        pointsCorrectSpinner.getValueFactory().setValue(10);
        pointsUniqueSpinner.getValueFactory().setValue(20);
        allowDuplicatesCheckBox.setSelected(false);
        
        themeCombo.setValue("Clair");
        languageCombo.setValue("Français");
        soundEnabledCheckBox.setSelected(true);
        soundVolumeSlider.setValue(0.8);
        animationsCheckBox.setSelected(true);
        
        serverPortField.setText("5555");
        maxPlayersSpinner.getValueFactory().setValue(4);
        defaultServerField.setText("localhost");
    }
    
    @FXML
    private void handleTestDatabase() {
        // MySQL/PostgreSQL désactivés: Firestore est utilisé.
        dbStatusLabel.setText("Firestore utilisé - test base locale désactivé");
        dbStatusLabel.setStyle("-fx-text-fill: #666;");
    }
    
    private String buildDatabaseUrl() {
        String type = dbTypeCombo.getValue();
        String host = dbHostField.getText().trim();
        String port = dbPortField.getText().trim();
        String name = dbNameField.getText().trim();
        
        switch (type) {
            case "MySQL":
                return "jdbc:mysql://" + host + ":" + port + "/" + name + "?useSSL=false&serverTimezone=UTC";
            case "PostgreSQL":
                return "jdbc:postgresql://" + host + ":" + port + "/" + name;
            case "SQLite":
                return "jdbc:sqlite:" + name + ".db";
            default:
                return "";
        }
    }
    
    @FXML
    private void handleTestApi() {
        apiStatusLabel.setText("Test en cours...");
        apiStatusLabel.setStyle("-fx-text-fill: #666;");
        
        String baseUrl = apiUrlField.getText().trim();
        
        new Thread(() -> {
            try {
                String testUrl = baseUrl;
                String apiType = apiTypeCombo.getValue();
                
                // Construire l'URL de test selon le type d'API
                switch (apiType) {
                    case "Dictionary API (dictionaryapi.dev)":
                        testUrl = baseUrl + "fr/test";
                        break;
                    case "Datamuse API":
                        testUrl = baseUrl + "?sp=test";
                        break;
                    case "Wikipedia API":
                        testUrl = baseUrl + "?action=query&format=json&titles=Test";
                        break;
                }
                
                URL url = new URL(testUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(apiTimeoutSpinner.getValue() * 1000);
                conn.setReadTimeout(apiTimeoutSpinner.getValue() * 1000);
                
                int responseCode = conn.getResponseCode();
                
                javafx.application.Platform.runLater(() -> {
                    if (responseCode >= 200 && responseCode < 400) {
                        apiStatusLabel.setText("✓ API accessible (HTTP " + responseCode + ")");
                        apiStatusLabel.setStyle("-fx-text-fill: #2e7d32;");
                    } else {
                        apiStatusLabel.setText("✗ API inaccessible (HTTP " + responseCode + ")");
                        apiStatusLabel.setStyle("-fx-text-fill: #c62828;");
                    }
                });
                
                conn.disconnect();
            } catch (Exception e) {
                javafx.application.Platform.runLater(() -> {
                    apiStatusLabel.setText("✗ Erreur: " + e.getMessage());
                    apiStatusLabel.setStyle("-fx-text-fill: #c62828;");
                });
            }
        }).start();
    }
    
    @FXML
    private void handleSave() {
        try {
            saveDatabaseConfig();
            saveApiConfig();
            saveGameConfig();
            
            showInfo("Paramètres sauvegardés avec succès");
            logger.info("Paramètres sauvegardés");
        } catch (Exception e) {
            showError("Erreur lors de la sauvegarde: " + e.getMessage());
            logger.error("Erreur sauvegarde paramètres", e);
        }
    }
    
    private void saveDatabaseConfig() throws IOException {
        Properties props = new Properties();
        props.setProperty("db.type", dbTypeCombo.getValue());
        props.setProperty("db.host", dbHostField.getText().trim());
        props.setProperty("db.port", dbPortField.getText().trim());
        props.setProperty("db.name", dbNameField.getText().trim());
        props.setProperty("db.user", dbUserField.getText().trim());
        props.setProperty("db.password", dbPasswordField.getText());
        
        saveProperties(props, DB_CONFIG_FILE);
    }
    
    private void saveApiConfig() throws IOException {
        Properties props = new Properties();
        props.setProperty("api.type", apiTypeCombo.getValue());
        props.setProperty("api.url", apiUrlField.getText().trim());
        props.setProperty("api.key", apiKeyField.getText().trim());
        props.setProperty("api.timeout", String.valueOf(apiTimeoutSpinner.getValue()));
        props.setProperty("api.useCache", String.valueOf(useLocalCacheCheckBox.isSelected()));
        
        saveProperties(props, API_CONFIG_FILE);
    }
    
    private void saveGameConfig() throws IOException {
        Properties props = new Properties();
        
        // Jeu
        props.setProperty("game.roundTime", String.valueOf(roundTimeSpinner.getValue()));
        props.setProperty("game.roundsPerGame", String.valueOf(roundsPerGameSpinner.getValue()));
        props.setProperty("game.pointsCorrect", String.valueOf(pointsCorrectSpinner.getValue()));
        props.setProperty("game.pointsUnique", String.valueOf(pointsUniqueSpinner.getValue()));
        props.setProperty("game.allowDuplicates", String.valueOf(allowDuplicatesCheckBox.isSelected()));
        
        // Interface
        props.setProperty("ui.theme", themeCombo.getValue());
        props.setProperty("ui.language", languageCombo.getValue());
        props.setProperty("ui.soundEnabled", String.valueOf(soundEnabledCheckBox.isSelected()));
        props.setProperty("ui.soundVolume", String.valueOf(soundVolumeSlider.getValue()));
        props.setProperty("ui.animations", String.valueOf(animationsCheckBox.isSelected()));
        
        // Réseau
        props.setProperty("network.serverPort", serverPortField.getText().trim());
        props.setProperty("network.maxPlayers", String.valueOf(maxPlayersSpinner.getValue()));
        props.setProperty("network.defaultServer", defaultServerField.getText().trim());
        
        saveProperties(props, GAME_CONFIG_FILE);
    }
    
    private void saveProperties(Properties props, String filename) throws IOException {
        File configDir = new File("src/main/resources/" + CONFIG_DIR);
        if (!configDir.exists()) {
            configDir.mkdirs();
        }
        
        File file = new File("src/main/resources/" + filename);
        try (OutputStream os = new FileOutputStream(file)) {
            props.store(os, "Baccalauréat+ Configuration");
        }
    }
    
    @FXML
    private void handleReset() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Réinitialiser");
        alert.setHeaderText("Réinitialiser les paramètres ?");
        alert.setContentText("Tous les paramètres seront remis à leurs valeurs par défaut.");
        
        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                setDefaultDbValues();
                setDefaultApiValues();
                setDefaultGameValues();
                showInfo("Paramètres réinitialisés");
            }
        });
    }
    
    @FXML
    private void handleBack() {
        navigation.showMainMenu();
    }
    
    private void showInfo(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Information");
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
