package com.baccalaureatplus.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires pour le modèle Player
 */
class PlayerTest {
    
    private Player player;
    
    @BeforeEach
    void setUp() {
        player = new Player("TestPlayer");
    }
    
    @Test
    void testPlayerCreation() {
        assertNotNull(player);
        assertEquals("TestPlayer", player.getUsername());
        assertEquals("TestPlayer", player.getName());
        assertEquals(0, player.getId());
    }
    
    @Test
    void testPlayerWithId() {
        Player playerWithId = new Player(1, "Player1");
        assertEquals(1, playerWithId.getId());
        assertEquals("Player1", playerWithId.getUsername());
    }
    
    @Test
    void testCurrentScore() {
        assertEquals(0, player.getCurrentScore());
        player.setCurrentScore(100);
        assertEquals(100, player.getCurrentScore());
        
        player.addToCurrentScore(50);
        assertEquals(150, player.getCurrentScore());
    }
    
    @Test
    void testResetForNewGame() {
        player.setCurrentScore(200);
        player.setReady(true);
        player.setFinished(true);
        
        player.resetForNewGame();
        
        assertEquals(0, player.getCurrentScore());
        assertFalse(player.isReady());
        assertFalse(player.isFinished());
    }
    
    @Test
    void testWinRate() {
        // Aucune partie jouée
        assertEquals(0, player.getWinRate());
        
        // 5 parties jouées, 2 gagnées
        player.setGamesPlayed(5);
        player.setGamesWon(2);
        assertEquals(40.0, player.getWinRate(), 0.01);
    }
    
    @Test
    void testEquality() {
        Player player1 = new Player("Player1");
        Player player2 = new Player("Player1");
        Player player3 = new Player("Player2");
        
        assertEquals(player1, player2);
        assertNotEquals(player1, player3);
    }
    
    @Test
    void testToString() {
        assertEquals("TestPlayer", player.toString());
    }
}
