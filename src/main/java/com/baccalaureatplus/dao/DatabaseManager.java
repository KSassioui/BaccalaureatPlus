package com.baccalaureatplus.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Gestionnaire de connexion à la base de données
 * Supporte MySQL et PostgreSQL
 */
public class DatabaseManager {
    
    private static final Logger logger = LoggerFactory.getLogger(DatabaseManager.class);
    private static DatabaseManager instance;
    
    private String dbUrl;
    private String dbUser;
    private String dbPassword;
    private String dbType;
    private Connection connection;
    
    private DatabaseManager() {
        loadConfiguration();
    }
    
    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager();
        }
        return instance;
    }
    
    private void loadConfiguration() {
        Properties props = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("config/database.properties")) {
            if (input == null) {
                logger.warn("Fichier database.properties non trouvé, utilisation des valeurs par défaut");
                setDefaultConfiguration();
                return;
            }
            props.load(input);
            
            dbType = props.getProperty("db.type", "mysql");
            dbUrl = props.getProperty("db.url");
            dbUser = props.getProperty("db.user");
            dbPassword = props.getProperty("db.password");
            
            if (dbUrl == null || dbUrl.isEmpty()) {
                setDefaultConfiguration();
            }
            
            logger.info("Configuration de base de données chargée: {}", dbType);
        } catch (IOException e) {
            logger.error("Erreur lors du chargement de la configuration", e);
            setDefaultConfiguration();
        }
    }
    
    private void setDefaultConfiguration() {
        dbType = "mysql";
        dbUrl = "jdbc:mysql://localhost:3306/baccalaureat_plus?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
        dbUser = "root";
        dbPassword = "";
        logger.info("Configuration par défaut utilisée");
    }
    
    public Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            try {
                // Charger le driver approprié
                if ("postgresql".equalsIgnoreCase(dbType)) {
                    Class.forName("org.postgresql.Driver");
                } else {
                    Class.forName("com.mysql.cj.jdbc.Driver");
                }
                
                connection = DriverManager.getConnection(dbUrl, dbUser, dbPassword);
                logger.info("Connexion à la base de données établie");
            } catch (ClassNotFoundException e) {
                logger.error("Driver de base de données non trouvé", e);
                throw new SQLException("Driver non trouvé: " + e.getMessage());
            }
        }
        return connection;
    }
    
    public void closeConnection() {
        if (connection != null) {
            try {
                connection.close();
                logger.info("Connexion à la base de données fermée");
            } catch (SQLException e) {
                logger.error("Erreur lors de la fermeture de la connexion", e);
            }
        }
    }
    
    public boolean testConnection() {
        try {
            Connection conn = getConnection();
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            logger.error("Test de connexion échoué", e);
            return false;
        }
    }
    
    /**
     * Tester une connexion avec des paramètres spécifiques
     */
    public boolean testConnection(String url, String user, String password) {
        try {
            Connection testConn = DriverManager.getConnection(url, user, password);
            boolean valid = testConn != null && !testConn.isClosed();
            testConn.close();
            return valid;
        } catch (SQLException e) {
            logger.error("Test de connexion échoué: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * Initialiser la base de données
     */
    public void initialize() {
        try {
            Connection conn = getConnection();
            if (conn != null) {
                logger.info("Base de données initialisée avec succès");
            }
        } catch (SQLException e) {
            logger.warn("Impossible d'initialiser la base de données: {}", e.getMessage());
        }
    }
    
    /**
     * Arrêter le gestionnaire de base de données
     */
    public void shutdown() {
        closeConnection();
        instance = null;
        logger.info("DatabaseManager arrêté");
    }
    
    public void updateConfiguration(String url, String user, String password, String type) {
        this.dbUrl = url;
        this.dbUser = user;
        this.dbPassword = password;
        this.dbType = type;
        closeConnection();
        connection = null;
    }
    
    public String getDbType() {
        return dbType;
    }
    
    public String getDbUrl() {
        return dbUrl;
    }
}
