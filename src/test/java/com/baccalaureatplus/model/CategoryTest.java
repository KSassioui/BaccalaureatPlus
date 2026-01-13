package com.baccalaureatplus.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires pour le modèle Category
 */
class CategoryTest {
    
    private Category category;
    
    @BeforeEach
    void setUp() {
        category = new Category("Pays", "Nom d'un pays du monde");
    }
    
    @Test
    void testCategoryCreation() {
        assertNotNull(category);
        assertEquals("Pays", category.getName());
        assertEquals("Nom d'un pays du monde", category.getDescription());
        assertTrue(category.isActive());
    }
    
    @Test
    void testCategoryWithId() {
        Category catWithId = new Category(1, "Ville", "Nom d'une ville", true);
        assertEquals(1, catWithId.getId());
        assertEquals("Ville", catWithId.getName());
        assertTrue(catWithId.isActive());
    }
    
    @Test
    void testCategoryName() {
        Category namedCat = new Category("Animal");
        assertEquals("Animal", namedCat.getName());
        assertNull(namedCat.getDescription());
    }
    
    @Test
    void testSetActive() {
        assertTrue(category.isActive());
        category.setActive(false);
        assertFalse(category.isActive());
    }
    
    @Test
    void testToString() {
        assertEquals("Pays", category.toString());
    }
}
