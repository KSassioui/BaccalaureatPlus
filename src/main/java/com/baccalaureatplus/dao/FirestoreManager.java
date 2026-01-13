package com.baccalaureatplus.dao;

import com.google.cloud.firestore.Firestore;
import com.baccalaureatplus.config.FirebaseConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Gestionnaire Firestore (Singleton)
 * Remplace DatabaseManager
 */
public class FirestoreManager {
    
    private static final Logger logger = LoggerFactory.getLogger(FirestoreManager.class);
    private static FirestoreManager instance;
    private Firestore db;
    private boolean initialized;
    
    private FirestoreManager() {
        FirebaseConfig.initialize();
        this.db = FirebaseConfig.getFirestore();
        this.initialized = FirebaseConfig.isInitialized();
    }
    
    /**
     * Obtenir instance Firestore Manager
     */
    public static synchronized FirestoreManager getInstance() {
        if (instance == null) {
            instance = new FirestoreManager();
        }
        return instance;
    }
    
    /**
     * Obtenir Firestore instance
     */
    public Firestore getFirestore() {
        return db;
    }
    
    /**
     * Vérifier si Firestore est initialisé
     */
    public boolean isInitialized() {
        return initialized && db != null;
    }
    
    /**
     * Tester connexion Firestore
     */
    public boolean testConnection() {
        try {
            if (!isInitialized()) {
                logger.warn("Firestore non initialisé");
                return false;
            }
            
            // Essayer une requête simple
            db.collection("__test__").document("test").get().get();
            logger.info("Connexion Firestore OK");
            return true;
        } catch (Exception e) {
            logger.error("Erreur connexion Firestore: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * Arrêter le manager
     */
    public void shutdown() {
        FirebaseConfig.shutdown();
        instance = null;
    }
}
