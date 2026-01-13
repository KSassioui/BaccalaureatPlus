package com.baccalaureatplus.controller;

import com.baccalaureatplus.dao.CategoryDAO;
import com.baccalaureatplus.dao.ValidatedWordDAO;
import com.baccalaureatplus.model.Category;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.util.Arrays;
import java.util.List;
import java.util.ResourceBundle;

/**
 * Contrôleur de la gestion des catégories
 */
public class CategoriesController implements Initializable {
    
    private static final Logger logger = LoggerFactory.getLogger(CategoriesController.class);
    
    @FXML private TableView<CategoryDisplay> categoriesTable;
    @FXML private TableColumn<CategoryDisplay, Boolean> activeColumn;
    @FXML private TableColumn<CategoryDisplay, String> nameColumn;
    @FXML private TableColumn<CategoryDisplay, String> descriptionColumn;
    @FXML private TableColumn<CategoryDisplay, Integer> wordsCountColumn;
    
    @FXML private Button addButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private Button toggleActiveButton;
    
    @FXML private VBox editForm;
    @FXML private Label formTitle;
    @FXML private TextField nameField;
    @FXML private TextArea descriptionField;
    @FXML private CheckBox activeCheckBox;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;
    
    @FXML private Label statsLabel;
    @FXML private Button resetDefaultButton;
    @FXML private Button backButton;
    
    private final NavigationManager navigation = NavigationManager.getInstance();
    private final CategoryDAO categoryDAO = new CategoryDAO();
    private final ValidatedWordDAO wordDAO = new ValidatedWordDAO();
    
    private final ObservableList<CategoryDisplay> categories = FXCollections.observableArrayList();
    private CategoryDisplay selectedCategory;
    private boolean isEditing = false;
    
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupTable();
        loadCategories();
        setupSelectionListener();
        
        logger.info("Gestion des catégories initialisée");
    }
    
    /**
     * Configurer le tableau
     */
    private void setupTable() {
        activeColumn.setCellValueFactory(data -> data.getValue().activeProperty());
        activeColumn.setCellFactory(col -> new CheckBoxTableCell<>());
        
        nameColumn.setCellValueFactory(data -> data.getValue().nameProperty());
        descriptionColumn.setCellValueFactory(data -> data.getValue().descriptionProperty());
        wordsCountColumn.setCellValueFactory(data -> data.getValue().wordsCountProperty().asObject());
        
        categoriesTable.setItems(categories);
    }
    
    /**
     * Configurer l'écouteur de sélection
     */
    private void setupSelectionListener() {
        categoriesTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            selectedCategory = newVal;
            boolean hasSelection = newVal != null;
            
            editButton.setDisable(!hasSelection);
            deleteButton.setDisable(!hasSelection);
            toggleActiveButton.setDisable(!hasSelection);
        });
    }
    
    /**
     * Charger les catégories depuis la base de données
     */
    private void loadCategories() {
        categories.clear();
        
        try {
            List<Category> categoryList = categoryDAO.findAll();
            for (Category cat : categoryList) {
                int wordCount = wordDAO.countByCategory(cat.getId());
                categories.add(new CategoryDisplay(cat, wordCount));
            }
        } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
            logger.error("Erreur lors du chargement des catégories", e);
            showError("Impossible de charger les catégories: " + e.getMessage());
        }
        
        updateStats();
    }
    
    /**
     * Mettre à jour les statistiques
     */
    private void updateStats() {
        int total = categories.size();
        long active = categories.stream().filter(c -> c.isActive()).count();
        statsLabel.setText(total + " catégories (" + active + " actives)");
    }
    
    @FXML
    private void handleAdd() {
        isEditing = false;
        selectedCategory = null;
        showForm("Nouvelle catégorie");
        clearForm();
    }
    
    @FXML
    private void handleEdit() {
        if (selectedCategory == null) return;
        
        isEditing = true;
        showForm("Modifier la catégorie");
        
        nameField.setText(selectedCategory.getName());
        descriptionField.setText(selectedCategory.getDescription());
        activeCheckBox.setSelected(selectedCategory.isActive());
    }
    
    @FXML
    private void handleDelete() {
        if (selectedCategory == null) return;
        
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Supprimer");
        alert.setHeaderText("Supprimer la catégorie ?");
        alert.setContentText("Cette action est irréversible. Les mots validés pour cette catégorie seront également supprimés.");
        
        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                try {
                    if (categoryDAO.delete(selectedCategory.getId())) {
                        categories.remove(selectedCategory);
                        updateStats();
                        showInfo("Catégorie supprimée");
                    } else {
                        showError("Erreur lors de la suppression");
                    }
                } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
                    logger.error("Erreur lors de la suppression", e);
                    showError("Erreur lors de la suppression: " + e.getMessage());
                }
            }
        });
    }
    
    @FXML
    private void handleToggleActive() {
        if (selectedCategory == null) return;
        
        boolean newState = !selectedCategory.isActive();
        try {
            if (categoryDAO.toggleActive(selectedCategory.getId(), newState)) {
                selectedCategory.setActive(newState);
                categoriesTable.refresh();
                updateStats();
            }
        } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
            logger.error("Erreur lors du changement d'état", e);
            showError("Erreur: " + e.getMessage());
        }
    }
    
    @FXML
    private void handleSave() {
        String name = nameField.getText().trim();
        String description = descriptionField.getText().trim();
        boolean active = activeCheckBox.isSelected();
        
        if (name.isEmpty()) {
            showError("Le nom est obligatoire");
            nameField.requestFocus();
            return;
        }
        
        try {
            if (isEditing && selectedCategory != null) {
                // Modification
                Category cat = new Category(selectedCategory.getId(), name, description, active);
                if (categoryDAO.update(cat)) {
                    selectedCategory.setName(name);
                    selectedCategory.setDescription(description);
                    selectedCategory.setActive(active);
                    categoriesTable.refresh();
                    hideForm();
                    showInfo("Catégorie mise à jour");
                } else {
                    showError("Erreur lors de la mise à jour");
                }
            } else {
                // Création
                Category cat = new Category(name, description);
                cat.setActive(active);
                Category created = categoryDAO.create(cat);
                if (created != null) {
                    categories.add(new CategoryDisplay(created, 0));
                    hideForm();
                    updateStats();
                    showInfo("Catégorie créée");
                } else {
                    showError("Erreur lors de la création");
                }
            }
        } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
            logger.error("Erreur lors de l'enregistrement", e);
            showError("Erreur: " + e.getMessage());
        }
    }
    
    @FXML
    private void handleCancel() {
        hideForm();
    }
    
    @FXML
    private void handleResetDefault() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Restaurer par défaut");
        alert.setHeaderText("Restaurer les catégories par défaut ?");
        alert.setContentText("Les catégories actuelles seront conservées, mais les catégories par défaut manquantes seront ajoutées.");
        
        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                createDefaultCategories();
                loadCategories();
                showInfo("Catégories par défaut restaurées");
            }
        });
    }
    
    @FXML
    private void handleBack() {
        navigation.showMainMenu();
    }
    
    /**
     * Afficher le formulaire
     */
    private void showForm(String title) {
        formTitle.setText(title);
        editForm.setVisible(true);
        editForm.setManaged(true);
    }
    
    /**
     * Masquer le formulaire
     */
    private void hideForm() {
        editForm.setVisible(false);
        editForm.setManaged(false);
        clearForm();
    }
    
    /**
     * Effacer le formulaire
     */
    private void clearForm() {
        nameField.clear();
        descriptionField.clear();
        activeCheckBox.setSelected(true);
    }
    
    /**
     * Créer les catégories par défaut
     */
    private void createDefaultCategories() {
        List<String[]> defaults = Arrays.asList(
            new String[]{"Pays", "Nom d'un pays du monde"},
            new String[]{"Ville", "Nom d'une ville"},
            new String[]{"Animal", "Nom d'un animal"},
            new String[]{"Fruit", "Nom d'un fruit"},
            new String[]{"Légume", "Nom d'un légume"},
            new String[]{"Métier", "Nom d'une profession"},
            new String[]{"Prénom", "Prénom masculin ou féminin"},
            new String[]{"Objet", "Nom d'un objet du quotidien"},
            new String[]{"Marque", "Nom d'une marque commerciale"},
            new String[]{"Film", "Titre d'un film"}
        );
        
        try {
            for (String[] def : defaults) {
                if (categoryDAO.findByName(def[0]) == null) {
                    categoryDAO.create(new Category(def[0], def[1]));
                }
            }
        } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
            logger.error("Erreur lors de la création des catégories par défaut", e);
        }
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
    
    /**
     * Classe pour l'affichage des catégories dans le tableau
     */
    public static class CategoryDisplay {
        private final int id;
        private final javafx.beans.property.BooleanProperty active;
        private final SimpleStringProperty name;
        private final SimpleStringProperty description;
        private final SimpleIntegerProperty wordsCount;
        
        public CategoryDisplay(Category category, int wordsCount) {
            this.id = category.getId();
            this.active = new javafx.beans.property.SimpleBooleanProperty(category.isActive());
            this.name = new SimpleStringProperty(category.getName());
            this.description = new SimpleStringProperty(category.getDescription());
            this.wordsCount = new SimpleIntegerProperty(wordsCount);
        }
        
        public int getId() { return id; }
        
        public boolean isActive() { return active.get(); }
        public void setActive(boolean active) { this.active.set(active); }
        public javafx.beans.property.BooleanProperty activeProperty() { return active; }
        
        public String getName() { return name.get(); }
        public void setName(String name) { this.name.set(name); }
        public SimpleStringProperty nameProperty() { return name; }
        
        public String getDescription() { return description.get(); }
        public void setDescription(String description) { this.description.set(description); }
        public SimpleStringProperty descriptionProperty() { return description; }
        
        public int getWordsCount() { return wordsCount.get(); }
        public SimpleIntegerProperty wordsCountProperty() { return wordsCount; }
    }
}
