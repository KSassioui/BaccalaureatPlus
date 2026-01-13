-- ============================================
-- Script d'initialisation de la base de données
-- Baccalauréat+ / لعبة الحروف
-- ============================================

-- Création de la base de données
CREATE DATABASE IF NOT EXISTS baccalaureat_plus
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE baccalaureat_plus;

-- ============================================
-- Table des catégories
-- ============================================
CREATE TABLE IF NOT EXISTS categories (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_categories_name (name),
    INDEX idx_categories_active (is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================
-- Table des joueurs
-- ============================================
CREATE TABLE IF NOT EXISTS players (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,
    email VARCHAR(100),
    avatar_url VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_played_at TIMESTAMP NULL,
    INDEX idx_players_name (name),
    INDEX idx_players_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================
-- Table des mots validés (cache local)
-- ============================================
CREATE TABLE IF NOT EXISTS validated_words (
    id INT AUTO_INCREMENT PRIMARY KEY,
    word VARCHAR(100) NOT NULL,
    category_id INT NOT NULL,
    letter CHAR(1) NOT NULL,
    language VARCHAR(10) DEFAULT 'fr',
    is_valid BOOLEAN DEFAULT TRUE,
    api_source VARCHAR(50),
    validated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE CASCADE,
    UNIQUE KEY uk_word_category_letter (word, category_id, letter),
    INDEX idx_validated_word (word),
    INDEX idx_validated_letter (letter),
    INDEX idx_validated_category (category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================
-- Table des sessions de jeu
-- ============================================
CREATE TABLE IF NOT EXISTS game_sessions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    session_code VARCHAR(20) UNIQUE,
    game_mode ENUM('solo', 'multiplayer') DEFAULT 'solo',
    status ENUM('waiting', 'in_progress', 'finished', 'cancelled') DEFAULT 'waiting',
    current_round INT DEFAULT 0,
    total_rounds INT DEFAULT 10,
    round_time INT DEFAULT 60,
    current_letter CHAR(1),
    host_player_id INT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP NULL,
    finished_at TIMESTAMP NULL,
    FOREIGN KEY (host_player_id) REFERENCES players(id) ON DELETE SET NULL,
    INDEX idx_sessions_code (session_code),
    INDEX idx_sessions_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================
-- Table des joueurs dans une session
-- ============================================
CREATE TABLE IF NOT EXISTS session_players (
    id INT AUTO_INCREMENT PRIMARY KEY,
    session_id INT NOT NULL,
    player_id INT NOT NULL,
    score INT DEFAULT 0,
    is_ready BOOLEAN DEFAULT FALSE,
    joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (session_id) REFERENCES game_sessions(id) ON DELETE CASCADE,
    FOREIGN KEY (player_id) REFERENCES players(id) ON DELETE CASCADE,
    UNIQUE KEY uk_session_player (session_id, player_id),
    INDEX idx_session_players_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================
-- Table des réponses de jeu
-- ============================================
CREATE TABLE IF NOT EXISTS game_answers (
    id INT AUTO_INCREMENT PRIMARY KEY,
    session_id INT NOT NULL,
    player_id INT NOT NULL,
    round_number INT NOT NULL,
    category_id INT NOT NULL,
    letter CHAR(1) NOT NULL,
    answer VARCHAR(100),
    is_valid BOOLEAN DEFAULT FALSE,
    is_unique BOOLEAN DEFAULT FALSE,
    points_earned INT DEFAULT 0,
    submitted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (session_id) REFERENCES game_sessions(id) ON DELETE CASCADE,
    FOREIGN KEY (player_id) REFERENCES players(id) ON DELETE CASCADE,
    FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE CASCADE,
    INDEX idx_answers_session (session_id),
    INDEX idx_answers_player (player_id),
    INDEX idx_answers_round (session_id, round_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================
-- Table des statistiques des joueurs
-- ============================================
CREATE TABLE IF NOT EXISTS game_statistics (
    id INT AUTO_INCREMENT PRIMARY KEY,
    player_id INT NOT NULL UNIQUE,
    total_score INT DEFAULT 0,
    games_played INT DEFAULT 0,
    games_won INT DEFAULT 0,
    words_validated INT DEFAULT 0,
    best_score INT DEFAULT 0,
    average_score DECIMAL(10, 2) DEFAULT 0,
    favorite_category_id INT,
    total_play_time INT DEFAULT 0,
    last_updated TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (player_id) REFERENCES players(id) ON DELETE CASCADE,
    FOREIGN KEY (favorite_category_id) REFERENCES categories(id) ON DELETE SET NULL,
    INDEX idx_stats_player (player_id),
    INDEX idx_stats_score (total_score DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================
-- Table des catégories sélectionnées par session
-- ============================================
CREATE TABLE IF NOT EXISTS session_categories (
    session_id INT NOT NULL,
    category_id INT NOT NULL,
    PRIMARY KEY (session_id, category_id),
    FOREIGN KEY (session_id) REFERENCES game_sessions(id) ON DELETE CASCADE,
    FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================
-- Insertion des catégories par défaut
-- ============================================
INSERT INTO categories (name, description, is_active) VALUES
    ('Pays', 'Nom d''un pays du monde', TRUE),
    ('Ville', 'Nom d''une ville (mondiale)', TRUE),
    ('Animal', 'Nom d''un animal (terrestre, marin, aérien)', TRUE),
    ('Fruit', 'Nom d''un fruit', TRUE),
    ('Légume', 'Nom d''un légume', TRUE),
    ('Métier', 'Nom d''une profession ou métier', TRUE),
    ('Prénom', 'Prénom masculin ou féminin', TRUE),
    ('Objet', 'Nom d''un objet du quotidien', TRUE),
    ('Marque', 'Nom d''une marque commerciale', TRUE),
    ('Film', 'Titre d''un film', TRUE),
    ('Sport', 'Nom d''un sport', TRUE),
    ('Fleur', 'Nom d''une fleur ou plante', TRUE),
    ('Célébrité', 'Nom d''une personnalité connue', TRUE),
    ('Couleur', 'Nom d''une couleur', TRUE),
    ('Vêtement', 'Nom d''un vêtement', TRUE)
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- ============================================
-- Insertion de quelques mots validés d'exemple
-- ============================================
INSERT INTO validated_words (word, category_id, letter, language, is_valid, api_source) VALUES
    ('France', 1, 'F', 'fr', TRUE, 'wikipedia'),
    ('Allemagne', 1, 'A', 'fr', TRUE, 'wikipedia'),
    ('Belgique', 1, 'B', 'fr', TRUE, 'wikipedia'),
    ('Paris', 2, 'P', 'fr', TRUE, 'wikipedia'),
    ('Lyon', 2, 'L', 'fr', TRUE, 'wikipedia'),
    ('Marseille', 2, 'M', 'fr', TRUE, 'wikipedia'),
    ('Chat', 3, 'C', 'fr', TRUE, 'dictionary'),
    ('Chien', 3, 'C', 'fr', TRUE, 'dictionary'),
    ('Éléphant', 3, 'E', 'fr', TRUE, 'dictionary'),
    ('Pomme', 4, 'P', 'fr', TRUE, 'dictionary'),
    ('Banane', 4, 'B', 'fr', TRUE, 'dictionary'),
    ('Orange', 4, 'O', 'fr', TRUE, 'dictionary'),
    ('Carotte', 5, 'C', 'fr', TRUE, 'dictionary'),
    ('Tomate', 5, 'T', 'fr', TRUE, 'dictionary'),
    ('Médecin', 6, 'M', 'fr', TRUE, 'dictionary'),
    ('Avocat', 6, 'A', 'fr', TRUE, 'dictionary')
ON DUPLICATE KEY UPDATE word = VALUES(word);

-- ============================================
-- Création d'un joueur de démonstration
-- ============================================
INSERT INTO players (name, email) VALUES
    ('Joueur1', 'joueur1@example.com')
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- ============================================
-- Vues utiles
-- ============================================

-- Vue du classement
CREATE OR REPLACE VIEW v_leaderboard AS
SELECT 
    p.id,
    p.name,
    gs.total_score,
    gs.games_played,
    gs.games_won,
    ROUND(CASE WHEN gs.games_played > 0 THEN (gs.games_won * 100.0 / gs.games_played) ELSE 0 END, 1) AS win_rate,
    gs.words_validated,
    gs.best_score,
    RANK() OVER (ORDER BY gs.total_score DESC) AS rank
FROM players p
JOIN game_statistics gs ON p.id = gs.player_id
ORDER BY gs.total_score DESC;

-- Vue des catégories avec nombre de mots
CREATE OR REPLACE VIEW v_categories_stats AS
SELECT 
    c.id,
    c.name,
    c.description,
    c.is_active,
    COUNT(vw.id) AS words_count
FROM categories c
LEFT JOIN validated_words vw ON c.id = vw.category_id
GROUP BY c.id, c.name, c.description, c.is_active;

-- ============================================
-- Procédures stockées
-- ============================================

DELIMITER //

-- Procédure pour mettre à jour les statistiques d'un joueur
CREATE PROCEDURE IF NOT EXISTS update_player_stats(IN p_player_id INT)
BEGIN
    DECLARE v_total_score INT DEFAULT 0;
    DECLARE v_games_count INT DEFAULT 0;
    DECLARE v_wins_count INT DEFAULT 0;
    DECLARE v_words_count INT DEFAULT 0;
    DECLARE v_best_score INT DEFAULT 0;
    
    -- Calculer les statistiques
    SELECT 
        COALESCE(SUM(sp.score), 0),
        COUNT(DISTINCT sp.session_id),
        COALESCE(MAX(sp.score), 0)
    INTO v_total_score, v_games_count, v_best_score
    FROM session_players sp
    JOIN game_sessions gs ON sp.session_id = gs.id
    WHERE sp.player_id = p_player_id AND gs.status = 'finished';
    
    -- Calculer les victoires
    SELECT COUNT(*)
    INTO v_wins_count
    FROM (
        SELECT sp.session_id
        FROM session_players sp
        JOIN game_sessions gs ON sp.session_id = gs.id
        WHERE sp.player_id = p_player_id 
          AND gs.status = 'finished'
          AND sp.score = (
              SELECT MAX(sp2.score) 
              FROM session_players sp2 
              WHERE sp2.session_id = sp.session_id
          )
    ) wins;
    
    -- Calculer les mots validés
    SELECT COUNT(*)
    INTO v_words_count
    FROM game_answers
    WHERE player_id = p_player_id AND is_valid = TRUE;
    
    -- Insérer ou mettre à jour les statistiques
    INSERT INTO game_statistics (player_id, total_score, games_played, games_won, words_validated, best_score, average_score)
    VALUES (p_player_id, v_total_score, v_games_count, v_wins_count, v_words_count, v_best_score, 
            CASE WHEN v_games_count > 0 THEN v_total_score / v_games_count ELSE 0 END)
    ON DUPLICATE KEY UPDATE
        total_score = v_total_score,
        games_played = v_games_count,
        games_won = v_wins_count,
        words_validated = v_words_count,
        best_score = GREATEST(best_score, v_best_score),
        average_score = CASE WHEN v_games_count > 0 THEN v_total_score / v_games_count ELSE 0 END;
END //

DELIMITER ;

-- ============================================
-- Index supplémentaires pour performances
-- ============================================
CREATE INDEX IF NOT EXISTS idx_answers_valid ON game_answers(is_valid);
CREATE INDEX IF NOT EXISTS idx_sessions_mode ON game_sessions(game_mode);
CREATE INDEX IF NOT EXISTS idx_words_valid ON validated_words(is_valid);
