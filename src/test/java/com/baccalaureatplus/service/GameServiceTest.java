package com.baccalaureatplus.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires pour le service de jeu
 */
class GameServiceTest {
    
    private GameService gameService;
    
    @BeforeEach
    void setUp() {
        gameService = new GameService();
    }
    
    @Test
    void testGenerateRandomLetter() {
        String letter = gameService.generateRandomLetter();
        assertNotNull(letter);
        assertEquals(1, letter.length());
        assertTrue(letter.charAt(0) >= 'A' && letter.charAt(0) <= 'Z');
    }
    
    @Test
    void testGenerateUniqueLetters() {
        // Générer plusieurs lettres et vérifier qu'elles sont valides
        for (int i = 0; i < 26; i++) {
            String letter = gameService.generateRandomLetter();
            assertTrue(Character.isUpperCase(letter.charAt(0)));
        }
    }
    
    @Test
    void testGenerateSessionCode() {
        String code1 = gameService.generateSessionCode();
        String code2 = gameService.generateSessionCode();
        
        assertNotNull(code1);
        assertNotNull(code2);
        assertEquals(8, code1.length());
        assertEquals(8, code2.length());
        assertNotEquals(code1, code2); // Les codes doivent être uniques
    }
    
    @Test
    void testCalculateScore() {
        // Score pour mot valide
        int scoreValid = gameService.calculateScore(true, false);
        assertEquals(10, scoreValid);
        
        // Score pour mot unique
        int scoreUnique = gameService.calculateScore(true, true);
        assertEquals(20, scoreUnique);
        
        // Score pour mot invalide
        int scoreInvalid = gameService.calculateScore(false, false);
        assertEquals(0, scoreInvalid);
    }
}
