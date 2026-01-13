package com.baccalaureatplus.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;

/**
 * Configuration Firebase Firestore
 */
public class FirebaseConfig {
    
    private static final Logger logger = LoggerFactory.getLogger(FirebaseConfig.class);
    private static FirebaseApp app;
    private static Firestore db;
    
    /**
     * Initialiser Firebase avec fichier credentials
     */
    public static void initialize() {
        if (app != null) {
            logger.info("Firebase déjà initialisé");
            return;
        }
        
        try {
            // Essayer plusieurs chemins pour les credentials
            InputStream serviceAccount = null;
            String[] paths = {
                "firebase-credentials.json",
                "config/firebase-credentials.json",
                "/firebase-credentials.json",
                "/config/firebase-credentials.json"
            };
            
            for (String path : paths) {
                logger.debug("Tentative de chargement: {}", path);
                serviceAccount = FirebaseConfig.class.getClassLoader().getResourceAsStream(path);
                if (serviceAccount != null) {
                    logger.info("Credentials trouvés: {}", path);
                    break;
                }
            }
            
            if (serviceAccount == null) {
                logger.warn("firebase-credentials.json non trouvé dans les ressources. Mode offline activé.");
                return;
            }
            
            // Initialiser Firebase
            FirebaseOptions options = new FirebaseOptions.Builder()
                .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                .build();
            
            app = FirebaseApp.initializeApp(options);
            db = FirestoreClient.getFirestore(app);
            
            logger.info("Firebase Firestore initialisé avec succès");
            
        } catch (Exception e) {
            logger.error("Erreur initialisation Firebase", e);
        }
    }
    
    /**
     * Obtenir instance Firestore
     */
    public static Firestore getFirestore() {
        if (db == null) {
            initialize();
        }
        return db;
    }
    
    /**
     * Obtenir instance FirebaseApp
     */
    public static FirebaseApp getFirebaseApp() {
        if (app == null) {
            initialize();
        }
        return app;
    }
    
    /**
     * Vérifier si Firebase est initialisé
     */
    public static boolean isInitialized() {
        return app != null && db != null;
    }
    
    /**
     * Arrêter Firebase
     */
    public static void shutdown() {
        if (app != null) {
            try {
                app.delete();
                db = null;
                app = null;
                logger.info("Firebase arrêté");
            } catch (Exception e) {
                logger.error("Erreur arrêt Firebase", e);
            }
        }
    }
}
