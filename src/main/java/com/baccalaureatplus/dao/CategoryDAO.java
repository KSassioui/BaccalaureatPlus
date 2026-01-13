package com.baccalaureatplus.dao;

import com.baccalaureatplus.model.Category;
import com.google.cloud.firestore.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * DAO pour la gestion des catégories - Firestore Version
 */
public class CategoryDAO {
    
    private static final Logger logger = LoggerFactory.getLogger(CategoryDAO.class);
    private static final String COLLECTION = "categories";
    
    private final Firestore db;
    
    public CategoryDAO() {
        this.db = FirestoreManager.getInstance().getFirestore();
    }

    /**
     * Fallback local par défaut si Firestore n'est pas initialisé.
     */
    private List<Category> fallbackDefaults() {
        List<String> defaults = java.util.List.of("Ville", "Animal", "Objet", "Pays", "Prénom", "Métier");
        List<Category> list = new ArrayList<>();
        int i = 1;
        for (String name : defaults) {
            list.add(new Category(i++, name, "", true));
        }
        logger.warn("Firestore non initialisé - utilisation des catégories par défaut locales ({})", list.size());
        return list;
    }

    /**
     * S'assurer que des catégories par défaut existent dans Firestore.
     */
    public List<Category> ensureDefaultCategories(List<String> defaultNames) throws ExecutionException, InterruptedException {
        if (db == null) {
            List<Category> list = new ArrayList<>();
            int i = 1;
            for (String name : defaultNames) {
                list.add(new Category(i++, name, "", true));
            }
            return list;
        }
        List<Category> existing = findAll();
        int nextId = existing.size() + 1;
        for (String name : defaultNames) {
            boolean exists = existing.stream().anyMatch(c -> name.equalsIgnoreCase(c.getName()));
            if (exists) {
                continue;
            }
            Category category = new Category(nextId++, name, "", true);
            create(category);
            existing.add(category);
            logger.info("Catégorie par défaut créée: {}", name);
        }
        return existing;
    }
    
    /**
     * Récupérer toutes les catégories
     */
    public List<Category> findAll() throws ExecutionException, InterruptedException {
        if (db == null) {
            return fallbackDefaults();
        }
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .orderBy("name")
            .get()
            .get();
        
        List<Category> categories = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            Category category = documentToCategory(doc);
            if (category != null) {
                categories.add(category);
            }
        }
        logger.debug("Récupération de {} catégories", categories.size());
        return categories;
    }
    
    /**
     * Récupérer uniquement les catégories actives
     */
    public List<Category> findActive() throws ExecutionException, InterruptedException {
        if (db == null) {
            return fallbackDefaults();
        }
        List<Category> all = new ArrayList<>();
        QuerySnapshot snapshot = db.collection(COLLECTION).get().get();
        
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            Category category = documentToCategory(doc);
            if (category != null) {
                all.add(category);
            }
        }
        
        logger.info("Total des catégories en Firestore: {} - [{}]", all.size(), 
            all.stream().map(c -> c.getName() + ":active=" + c.isActive()).toList());
        
        // Filtrer les cat├®gories actives, supprimer les doublons par nom, et trier c├┤t├® client
        List<Category> categories = all.stream()
            .filter(c -> c.isActive()) // Les cat├®gories cr├®├®es par Category(name, desc) sont active=true par d├®faut
            .distinct() // Remove duplicates by object equality
            .sorted(Comparator.comparing(Category::getName, String.CASE_INSENSITIVE_ORDER))
            .toList();
        
        logger.info("Catégories actives trouvées: {} - [{}]", categories.size(), 
            categories.stream().map(Category::getName).toList());
        return new ArrayList<>(categories);
    }
    
    /**
     * Récupérer une catégorie par son ID
     */
    public Category findById(int id) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("id", id)
            .limit(1)
            .get()
            .get();
        
        if (!snapshot.isEmpty()) {
            return documentToCategory(snapshot.getDocuments().get(0));
        }
        return null;
    }
    
    /**
     * Récupérer une catégorie par son nom
     */
    public Category findByName(String name) throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION)
            .whereEqualTo("name", name)
            .limit(1)
            .get()
            .get();
        
        if (!snapshot.isEmpty()) {
            return documentToCategory(snapshot.getDocuments().get(0));
        }
        return null;
    }
    
    /**
     * Créer une catégorie
     */
    public Category create(Category category) throws ExecutionException, InterruptedException {
        Map<String, Object> data = categoryToMap(category);
        
        db.collection(COLLECTION)
            .document(category.getName())
            .set(data)
            .get();
        
        logger.info("Catégorie créée: {}", category.getName());
        return category;
    }
    
    /**
     * Mettre à jour une catégorie
     */
    public boolean update(Category category) throws ExecutionException, InterruptedException {
        Map<String, Object> data = categoryToMap(category);
        
        db.collection(COLLECTION)
            .document(category.getName())
            .update(data)
            .get();
        
        logger.info("Catégorie mise à jour: {}", category.getName());
        return true;
    }
    
    /**
     * Supprimer une catégorie
     */
    public boolean delete(int id) throws ExecutionException, InterruptedException {
        Category category = findById(id);
        if (category != null) {
            db.collection(COLLECTION)
                .document(category.getName())
                .delete()
                .get();
            
            logger.info("Catégorie supprimée: {}", category.getName());
            return true;
        }
        return false;
    }
    
    /**
     * Activer/désactiver une catégorie
     */
    public boolean toggleActive(int id, boolean active) throws ExecutionException, InterruptedException {
        Category category = findById(id);
        if (category != null) {
            Map<String, Object> updates = new HashMap<>();
            updates.put("active", active);
            
            db.collection(COLLECTION)
                .document(category.getName())
                .update(updates)
                .get();
            
            return true;
        }
        return false;
    }
    
    /**
     * Compter le nombre de catégories
     */
    public int count() throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = db.collection(COLLECTION).get().get();
        return snapshot.size();
    }
    
    /**
     * Convertir Document Firestore en Category
     */
    private Category documentToCategory(DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        
        Map<String, Object> data = doc.getData();
        if (data == null) {
            return null;
        }
        
        int id = data.get("id") != null ? ((Long) data.get("id")).intValue() : 0;
        String name = (String) data.get("name");
        String description = data.get("description") != null ? (String) data.get("description") : "";
        // Si "active" n'existe pas dans Firestore, considérer comme true par défaut
        boolean active = data.get("active") != null ? (Boolean) data.get("active") : true;
        
        return new Category(id, name, description, active);
    }
    
    /**
     * Convertir Category en Map pour Firestore
     */
    private Map<String, Object> categoryToMap(Category category) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", category.getId());
        map.put("name", category.getName());
        map.put("description", category.getDescription());
        map.put("active", category.isActive());
        return map;
    }
}
