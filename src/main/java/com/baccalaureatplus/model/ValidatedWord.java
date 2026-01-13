package com.baccalaureatplus.model;

import javafx.beans.property.*;
import java.time.LocalDateTime;
import java.time.ZoneId;
import com.google.cloud.Timestamp;

/**
 * Modèle représentant un mot validé dans la base de données
 */
public class ValidatedWord {
    
    private final IntegerProperty id;
    private final StringProperty word;
    private final IntegerProperty categoryId;
    private final StringProperty categoryName;
    private final BooleanProperty valid;
    private final StringProperty validationSource;
    private final ObjectProperty<LocalDateTime> validatedAt;
    
    public ValidatedWord() {
        this(0, "", 0, "", true, "", LocalDateTime.now());
    }
    
    public ValidatedWord(String word, int categoryId, boolean valid, String validationSource) {
        this(0, word, categoryId, "", valid, validationSource, LocalDateTime.now());
    }
    
    public ValidatedWord(int id, String word, int categoryId, String categoryName, 
                         boolean valid, String validationSource, LocalDateTime validatedAt) {
        this.id = new SimpleIntegerProperty(id);
        this.word = new SimpleStringProperty(word);
        this.categoryId = new SimpleIntegerProperty(categoryId);
        this.categoryName = new SimpleStringProperty(categoryName);
        this.valid = new SimpleBooleanProperty(valid);
        this.validationSource = new SimpleStringProperty(validationSource);
        this.validatedAt = new SimpleObjectProperty<>(validatedAt);
    }
    
    // ID
    public int getId() { return id.get(); }
    public void setId(int id) { this.id.set(id); }
    public IntegerProperty idProperty() { return id; }
    
    // Word
    public String getWord() { return word.get(); }
    public void setWord(String word) { this.word.set(word); }
    public StringProperty wordProperty() { return word; }
    
    // Category ID
    public int getCategoryId() { return categoryId.get(); }
    public void setCategoryId(int categoryId) { this.categoryId.set(categoryId); }
    public IntegerProperty categoryIdProperty() { return categoryId; }
    
    // Category Name
    public String getCategoryName() { return categoryName.get(); }
    public void setCategoryName(String categoryName) { this.categoryName.set(categoryName); }
    public StringProperty categoryNameProperty() { return categoryName; }
    
    // Valid
    public boolean isValid() { return valid.get(); }
    public void setValid(boolean valid) { this.valid.set(valid); }
    public BooleanProperty validProperty() { return valid; }

    // Compat Firestore: accepte le champ isValid
    public boolean getIsValid() { return valid.get(); }
    public void setIsValid(boolean isValid) { this.valid.set(isValid); }
    
    // Validation Source
    public String getValidationSource() { return validationSource.get(); }
    public void setValidationSource(String validationSource) { this.validationSource.set(validationSource); }
    public StringProperty validationSourceProperty() { return validationSource; }
    
    // Validated At
    public LocalDateTime getValidatedAt() { return validatedAt.get(); }
    public void setValidatedAt(Object timestampOrLocalDateTime) {
        if (timestampOrLocalDateTime instanceof LocalDateTime) {
            this.validatedAt.set((LocalDateTime) timestampOrLocalDateTime);
        } else if (timestampOrLocalDateTime instanceof Timestamp) {
            Timestamp ts = (Timestamp) timestampOrLocalDateTime;
            this.validatedAt.set(ts.toDate().toInstant()
                .atZone(ZoneId.systemDefault()).toLocalDateTime());
        } else if (timestampOrLocalDateTime != null) {
            // Fallback: essayer de le convertir en string
            this.validatedAt.set(LocalDateTime.now());
        }
    }
    public ObjectProperty<LocalDateTime> validatedAtProperty() { return validatedAt; }
    
    @Override
    public String toString() {
        return word.get() + " (" + categoryName.get() + ")";
    }
}
