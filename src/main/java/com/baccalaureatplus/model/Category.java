package com.baccalaureatplus.model;

import javafx.beans.property.*;

/**
 * Modèle représentant une catégorie de jeu (Pays, Ville, Animal, etc.)
 */
public class Category {
    
    private final IntegerProperty id;
    private final StringProperty name;
    private final StringProperty description;
    private final BooleanProperty active;
    
    public Category() {
        this(0, "", "", true);
    }
    
    public Category(int id, String name, String description, boolean active) {
        this.id = new SimpleIntegerProperty(id);
        this.name = new SimpleStringProperty(name);
        this.description = new SimpleStringProperty(description);
        this.active = new SimpleBooleanProperty(active);
    }
    
    public Category(String name, String description) {
        this(0, name, description, true);
    }
    
    // ID
    public int getId() { return id.get(); }
    public void setId(int id) { this.id.set(id); }
    public IntegerProperty idProperty() { return id; }
    
    // Name
    public String getName() { return name.get(); }
    public void setName(String name) { this.name.set(name); }
    public StringProperty nameProperty() { return name; }
    
    // Description
    public String getDescription() { return description.get(); }
    public void setDescription(String description) { this.description.set(description); }
    public StringProperty descriptionProperty() { return description; }
    
    // Active
    public boolean isActive() { return active.get(); }
    public void setActive(boolean active) { this.active.set(active); }
    public BooleanProperty activeProperty() { return active; }
    
    @Override
    public String toString() {
        return name.get();
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Category category = (Category) obj;
        return id.get() == category.id.get();
    }
    
    @Override
    public int hashCode() {
        return Integer.hashCode(id.get());
    }
}
