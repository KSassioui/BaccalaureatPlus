-- ============================================
-- Script d'initialisation PostgreSQL
-- Baccalauréat+ / لعبة الحروف
-- ============================================

-- Création de la base de données (à exécuter en tant que superuser)
-- CREATE DATABASE baccalaureat_plus WITH ENCODING 'UTF8';

-- ============================================
-- Table des catégories
-- ============================================
CREATE TABLE IF NOT EXISTS categories (
    id SERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_categories_name ON categories(name);
CREATE INDEX IF NOT EXISTS idx_categories_active ON categories(is_active);

-- ============================================
-- Table des joueurs
-- ============================================
CREATE TABLE IF NOT EXISTS players (
    id SERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,
    email VARCHAR(100),
    avatar_url VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_played_at TIMESTAMP NULL
);

CREATE INDEX IF NOT EXISTS idx_players_name ON players(name);
CREATE INDEX IF NOT EXISTS idx_players_email ON players(email);

-- ============================================
-- Table des mots validés
-- ============================================
CREATE TABLE IF NOT EXISTS validated_words (
    id SERIAL PRIMARY KEY,
    word VARCHAR(100) NOT NULL,
    category_id INT NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    letter CHAR(1) NOT NULL,
    language VARCHAR(10) DEFAULT 'fr',
    is_valid BOOLEAN DEFAULT TRUE,
    api_source VARCHAR(50),
    validated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (word, category_id, letter)
);

CREATE INDEX IF NOT EXISTS idx_validated_word ON validated_words(word);
CREATE INDEX IF NOT EXISTS idx_validated_letter ON validated_words(letter);
CREATE INDEX IF NOT EXISTS idx_validated_category ON validated_words(category_id);

-- ============================================
-- Enum pour le mode de jeu
-- ============================================
DO $$ BEGIN
    CREATE TYPE game_mode_enum AS ENUM ('solo', 'multiplayer');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE game_status_enum AS ENUM ('waiting', 'in_progress', 'finished', 'cancelled');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

-- ============================================
-- Table des sessions de jeu
-- ============================================
CREATE TABLE IF NOT EXISTS game_sessions (
    id SERIAL PRIMARY KEY,
    session_code VARCHAR(20) UNIQUE,
    game_mode game_mode_enum DEFAULT 'solo',
    status game_status_enum DEFAULT 'waiting',
    current_round INT DEFAULT 0,
    total_rounds INT DEFAULT 10,
    round_time INT DEFAULT 60,
    current_letter CHAR(1),
    host_player_id INT REFERENCES players(id) ON DELETE SET NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP NULL,
    finished_at TIMESTAMP NULL
);

CREATE INDEX IF NOT EXISTS idx_sessions_code ON game_sessions(session_code);
CREATE INDEX IF NOT EXISTS idx_sessions_status ON game_sessions(status);

-- ============================================
-- Table des joueurs dans une session
-- ============================================
CREATE TABLE IF NOT EXISTS session_players (
    id SERIAL PRIMARY KEY,
    session_id INT NOT NULL REFERENCES game_sessions(id) ON DELETE CASCADE,
    player_id INT NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    score INT DEFAULT 0,
    is_ready BOOLEAN DEFAULT FALSE,
    joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (session_id, player_id)
);

CREATE INDEX IF NOT EXISTS idx_session_players_session ON session_players(session_id);

-- ============================================
-- Table des réponses de jeu
-- ============================================
CREATE TABLE IF NOT EXISTS game_answers (
    id SERIAL PRIMARY KEY,
    session_id INT NOT NULL REFERENCES game_sessions(id) ON DELETE CASCADE,
    player_id INT NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    round_number INT NOT NULL,
    category_id INT NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    letter CHAR(1) NOT NULL,
    answer VARCHAR(100),
    is_valid BOOLEAN DEFAULT FALSE,
    is_unique BOOLEAN DEFAULT FALSE,
    points_earned INT DEFAULT 0,
    submitted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_answers_session ON game_answers(session_id);
CREATE INDEX IF NOT EXISTS idx_answers_player ON game_answers(player_id);
CREATE INDEX IF NOT EXISTS idx_answers_round ON game_answers(session_id, round_number);

-- ============================================
-- Table des statistiques des joueurs
-- ============================================
CREATE TABLE IF NOT EXISTS game_statistics (
    id SERIAL PRIMARY KEY,
    player_id INT NOT NULL UNIQUE REFERENCES players(id) ON DELETE CASCADE,
    total_score INT DEFAULT 0,
    games_played INT DEFAULT 0,
    games_won INT DEFAULT 0,
    words_validated INT DEFAULT 0,
    best_score INT DEFAULT 0,
    average_score DECIMAL(10, 2) DEFAULT 0,
    favorite_category_id INT REFERENCES categories(id) ON DELETE SET NULL,
    total_play_time INT DEFAULT 0,
    last_updated TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_stats_player ON game_statistics(player_id);
CREATE INDEX IF NOT EXISTS idx_stats_score ON game_statistics(total_score DESC);

-- ============================================
-- Table des catégories par session
-- ============================================
CREATE TABLE IF NOT EXISTS session_categories (
    session_id INT NOT NULL REFERENCES game_sessions(id) ON DELETE CASCADE,
    category_id INT NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    PRIMARY KEY (session_id, category_id)
);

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
ON CONFLICT (name) DO NOTHING;

-- ============================================
-- Vue du classement
-- ============================================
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

-- ============================================
-- Vue des catégories avec statistiques
-- ============================================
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
-- Fonction trigger pour updated_at
-- ============================================
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ language 'plpgsql';

-- Trigger pour categories
DROP TRIGGER IF EXISTS update_categories_updated_at ON categories;
CREATE TRIGGER update_categories_updated_at
    BEFORE UPDATE ON categories
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- ============================================
-- Fonction pour mettre à jour les stats joueur
-- ============================================
CREATE OR REPLACE FUNCTION update_player_stats(p_player_id INT)
RETURNS VOID AS $$
DECLARE
    v_total_score INT;
    v_games_count INT;
    v_wins_count INT;
    v_words_count INT;
    v_best_score INT;
BEGIN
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
    
    -- Insérer ou mettre à jour
    INSERT INTO game_statistics (player_id, total_score, games_played, games_won, words_validated, best_score, average_score)
    VALUES (p_player_id, v_total_score, v_games_count, v_wins_count, v_words_count, v_best_score,
            CASE WHEN v_games_count > 0 THEN v_total_score::DECIMAL / v_games_count ELSE 0 END)
    ON CONFLICT (player_id) DO UPDATE SET
        total_score = EXCLUDED.total_score,
        games_played = EXCLUDED.games_played,
        games_won = EXCLUDED.games_won,
        words_validated = EXCLUDED.words_validated,
        best_score = GREATEST(game_statistics.best_score, EXCLUDED.best_score),
        average_score = EXCLUDED.average_score,
        last_updated = CURRENT_TIMESTAMP;
END;
$$ LANGUAGE plpgsql;
