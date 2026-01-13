package com.baccalaureatplus.dao;

import com.baccalaureatplus.model.ValidatedWord;
import com.google.cloud.firestore.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * DAO pour la gestion des mots validés - Firestore Version
 */
public class ValidatedWordDAO {
    
    private static final Logger logger = LoggerFactory.getLogger(ValidatedWordDAO.class);
    private static final String COLLECTION = "validatedWords";
    
    private final Firestore db;
    
    public ValidatedWordDAO() {
        this.db = FirestoreManager.getInstance().getFirestore();
    }
    
    /**
     * Vérifier si un mot est déjà validé pour une catégorie
     */
    public ValidatedWord findByWordAndCategory(String word, int categoryId) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("word", word.toLowerCase())
            .whereEqualTo("categoryId", categoryId)
            .limit(1)
            .get()
            .get();
        
        if (!snapshot.isEmpty()) {
            return snapshot.getDocuments().get(0).toObject(ValidatedWord.class);
        }
        return null;
    }
    
    /**
     * Vérifier si un mot est déjà validé pour une catégorie par nom
     */
    public ValidatedWord findByWordAndCategoryName(String word, String categoryName) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("word", word.toLowerCase())
            .whereEqualTo("categoryName", categoryName.toLowerCase())
            .limit(1)
            .get()
            .get();
        
        if (!snapshot.isEmpty()) {
            return snapshot.getDocuments().get(0).toObject(ValidatedWord.class);
        }
        return null;
    }
    
    /**
     * Vérifier si un mot existe
     */
    public boolean wordExists(String word) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("word", word.toLowerCase())
            .limit(1)
            .get()
            .get();
        
        return !snapshot.isEmpty();
    }
    
    /**
     * Récupérer tous les mots d'une catégorie
     */
    public List<ValidatedWord> findByCategory(int categoryId) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("categoryId", categoryId)
            .get()
            .get();
        
        List<ValidatedWord> words = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            ValidatedWord word = doc.toObject(ValidatedWord.class);
            if (word != null) words.add(word);
        }
        return words;
    }
    
    /**
     * Récupérer les mots commençant par une lettre
     */
    public List<ValidatedWord> findByCategoryAndLetter(int categoryId, String letter) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("categoryId", categoryId)
            .whereEqualTo("letter", letter.toUpperCase())
            .get()
            .get();
        
        List<ValidatedWord> words = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            ValidatedWord word = doc.toObject(ValidatedWord.class);
            if (word != null) words.add(word);
        }
        return words;
    }
    
    /**
     * Créer ou mettre à jour un mot validé
     */
    public ValidatedWord createOrUpdate(ValidatedWord word) throws ExecutionException, InterruptedException {
        String docId = word.getWord().toLowerCase() + "_" + word.getCategoryId();
        Map<String, Object> data = wordToMap(word);
        db.collection(COLLECTION).document(docId).set(data).get();
        logger.info("Mot créé/mis à jour: {} - Catégorie: {}", word.getWord(), word.getCategoryId());
        return word;
    }

    /**
     * Créer un mot validé (alias pour createOrUpdate)
     */
    public void create(ValidatedWord word) throws ExecutionException, InterruptedException {
        createOrUpdate(word);
    }

    /**
     * Mettre à jour un mot par mot et catégorie
     */
    public boolean updateByWordAndCategory(String word, int categoryId, boolean isValid, String apiSource, 
                                         java.time.LocalDateTime validatedAt) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("word", word.toLowerCase())
            .whereEqualTo("categoryId", categoryId)
            .limit(1)
            .get()
            .get();
        
        if (!snapshot.isEmpty()) {
            DocumentReference docRef = snapshot.getDocuments().get(0).getReference();
            Map<String, Object> updates = new HashMap<>();
            updates.put("valid", isValid);
            updates.put("validationSource", apiSource);
            updates.put("validatedAt", com.google.cloud.Timestamp.of(
                java.sql.Timestamp.valueOf(validatedAt)));
            docRef.update(updates).get();
            return true;
        }
        return false;
    }
    
    /**
     * Supprimer un mot validé
     */
    public boolean delete(int wordId) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("id", wordId)
            .limit(1)
            .get()
            .get();
        
        if (!snapshot.isEmpty()) {
            snapshot.getDocuments().get(0).getReference().delete().get();
            return true;
        }
        return false;
    }
    
    /**
     * Récupérer tous les mots
     */
    public List<ValidatedWord> findAll() throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION).get().get();
        
        List<ValidatedWord> words = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            ValidatedWord word = doc.toObject(ValidatedWord.class);
            if (word != null) words.add(word);
        }
        return words;
    }
    
    /**
     * Compter le nombre de mots validés
     */
    public int count() throws ExecutionException, InterruptedException {
        return (int) db.collection(COLLECTION).get().get().size();
    }
    
    /**
     * Compter les mots d'une catégorie
     */
    public int countByCategory(int categoryId) throws ExecutionException, InterruptedException {
        return (int) db.collection(COLLECTION)
            .whereEqualTo("categoryId", categoryId)
            .get()
            .get()
            .size();
    }
    
    /**
     * Vider le cache des mots
     */
    public void clearCache() throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION).get().get();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            doc.getReference().delete().get();
        }
        logger.info("Cache des mots validés vidé");
    }
    
    /**
     * Créer ou mettre à jour un mot validé avec le nom de catégorie
     */
    public ValidatedWord createOrUpdateWithCategoryName(ValidatedWord word, String categoryName) throws ExecutionException, InterruptedException {
        String docId = word.getWord().toLowerCase() + "_" + categoryName.toLowerCase();
        Map<String, Object> data = wordToMap(word);
        data.put("categoryName", categoryName.toLowerCase());
        db.collection(COLLECTION).document(docId).set(data).get();
        logger.info("Mot créé/mis à jour: {} - Catégorie: {}", word.getWord(), categoryName);
        return word;
    }
    
    /**
     * Convertir ValidatedWord en Map pour Firestore
     */
    private Map<String, Object> wordToMap(ValidatedWord word) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", word.getId());
        map.put("word", word.getWord().toLowerCase());
        map.put("categoryId", word.getCategoryId());
        map.put("categoryName", word.getCategoryName() != null ? word.getCategoryName().toLowerCase() : "");
        map.put("valid", word.isValid());
        map.put("validationSource", word.getValidationSource());
        map.put("validatedAt", word.getValidatedAt() != null ? 
            com.google.cloud.Timestamp.of(java.sql.Timestamp.valueOf(word.getValidatedAt())) :
            com.google.cloud.Timestamp.now());
        return map;
    }
}
