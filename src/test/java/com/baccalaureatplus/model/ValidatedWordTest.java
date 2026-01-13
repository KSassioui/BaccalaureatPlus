package com.baccalaureatplus.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires pour le modèle ValidatedWord
 */
class ValidatedWordTest {
    
    private ValidatedWord word;
    
    @BeforeEach
    void setUp() {
        word = new ValidatedWord("France", 1, "F");
    }
    
    @Test
    void testWordCreation() {
        assertNotNull(word);
        assertEquals("France", word.getWord());
        assertEquals(1, word.getCategoryId());
        assertEquals("F", word.getLetter());
        assertTrue(word.isValid());
    }
    
    @Test
    void testWordWithValidity() {
        ValidatedWord invalidWord = new ValidatedWord("Xyz", 1, "X", false);
        assertEquals("Xyz", invalidWord.getWord());
        assertFalse(invalidWord.isValid());
    }
    
    @Test
    void testSetApiSource() {
        assertNull(word.getApiSource());
        word.setApiSource("dictionary");
        assertEquals("dictionary", word.getApiSource());
    }
    
    @Test
    void testWordNormalization() {
        // Test que le mot est bien stocké tel quel
        ValidatedWord frenchWord = new ValidatedWord("Éléphant", 3, "E");
        assertEquals("Éléphant", frenchWord.getWord());
    }
    
    @Test
    void testToString() {
        assertEquals("France (F) - Catégorie 1", word.toString());
    }
}
