package com.baccalaureatplus.controller;

import com.baccalaureatplus.dao.GameStatisticsDAO;
import com.baccalaureatplus.dao.PlayerDAO;
import com.baccalaureatplus.model.GameStatistics;
import com.baccalaureatplus.model.Player;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.text.DecimalFormat;
import java.util.List;
import java.util.ResourceBundle;

/**
 * Contrôleur de la page du classement
 */
public class LeaderboardController implements Initializable {
    
    private static final Logger logger = LoggerFactory.getLogger(LeaderboardController.class);
    
    @FXML private TableView<LeaderboardEntry> leaderboardTable;
    @FXML private TableColumn<LeaderboardEntry, Integer> rankColumn;
    @FXML private TableColumn<LeaderboardEntry, String> playerColumn;
    @FXML private TableColumn<LeaderboardEntry, Integer> scoreColumn;
    @FXML private TableColumn<LeaderboardEntry, Integer> gamesColumn;
    @FXML private TableColumn<LeaderboardEntry, Integer> winsColumn;
    @FXML private TableColumn<LeaderboardEntry, String> winRateColumn;
    @FXML private TableColumn<LeaderboardEntry, Integer> wordsColumn;
    
    @FXML private ComboBox<String> periodCombo;
    @FXML private ComboBox<String> sortByCombo;
    @FXML private TextField searchField;
    @FXML private Button refreshButton;
    
    @FXML private Label playerRankLabel;
    @FXML private Label playerScoreLabel;
    @FXML private Label playerGamesLabel;
    @FXML private Label playerWinsLabel;
    @FXML private Label playerWordsLabel;
    @FXML private ImageView playerAvatarView;
    
    @FXML private Label topPlayerLabel;
    @FXML private Label topScoreLabel;
    @FXML private Label totalPlayersLabel;
    @FXML private Label totalGamesLabel;
    
    @FXML private Button backButton;
    
    private final NavigationManager navigation = NavigationManager.getInstance();
    private final PlayerDAO playerDAO = new PlayerDAO();
    private final GameStatisticsDAO statsDAO = new GameStatisticsDAO();
    
    private final ObservableList<LeaderboardEntry> leaderboard = FXCollections.observableArrayList();
    private String currentPlayerName;
    
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupComboBoxes();
        setupTable();
        setupSearch();
        loadLeaderboard();
        loadGlobalStats();
        
        logger.info("Classement initialisé");
    }
    
    /**
     * Définir le joueur actuel pour afficher ses stats
     */
    public void setCurrentPlayer(String playerName) {
        this.currentPlayerName = playerName;
        loadPlayerStats();
    }
    
    /**
     * Configurer les ComboBox
     */
    private void setupComboBoxes() {
        // Périodes
        periodCombo.getItems().addAll(
            "Tout le temps",
            "Cette semaine",
            "Ce mois",
            "Cette année"
        );
        periodCombo.setValue("Tout le temps");
        periodCombo.setOnAction(e -> loadLeaderboard());
        
        // Tri
        sortByCombo.getItems().addAll(
            "Score total",
            "Nombre de victoires",
            "Taux de victoire",
            "Nombre de parties",
            "Mots validés"
        );
        sortByCombo.setValue("Score total");
        sortByCombo.setOnAction(e -> loadLeaderboard());
    }
    
    /**
     * Configurer le tableau
     */
    private void setupTable() {
        rankColumn.setCellValueFactory(data -> data.getValue().rankProperty().asObject());
        playerColumn.setCellValueFactory(data -> data.getValue().playerNameProperty());
        scoreColumn.setCellValueFactory(data -> data.getValue().totalScoreProperty().asObject());
        gamesColumn.setCellValueFactory(data -> data.getValue().gamesPlayedProperty().asObject());
        winsColumn.setCellValueFactory(data -> data.getValue().winsProperty().asObject());
        winRateColumn.setCellValueFactory(data -> data.getValue().winRateProperty());
        wordsColumn.setCellValueFactory(data -> data.getValue().validatedWordsProperty().asObject());
        
        // Mise en forme de la colonne rang
        rankColumn.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    if (item == 1) {
                        setText("🥇");
                    } else if (item == 2) {
                        setText("🥈");
                    } else if (item == 3) {
                        setText("🥉");
                    } else {
                        setText(String.valueOf(item));
                    }
                }
            }
        });
        
        // Mise en surbrillance du joueur actuel
        leaderboardTable.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(LeaderboardEntry item, boolean empty) {
                super.updateItem(item, empty);
                if (item != null && currentPlayerName != null && 
                    item.getPlayerName().equals(currentPlayerName)) {
                    setStyle("-fx-background-color: #e3f2fd;");
                } else {
                    setStyle("");
                }
            }
        });
        
        leaderboardTable.setItems(leaderboard);
    }
    
    /**
     * Configurer la recherche
     */
    private void setupSearch() {
        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            filterLeaderboard(newVal);
        });
    }
    
    /**
     * Charger le classement
     */
    private void loadLeaderboard() {
        leaderboard.clear();
        
        try {
            String sortBy = getSortColumn();
            List<GameStatistics> stats = statsDAO.getLeaderboard(sortBy, 100);
            
            int rank = 1;
            for (GameStatistics stat : stats) {
                Player player = playerDAO.findById(stat.getPlayerId());
            if (player != null) {
                double winRate = stat.getGamesPlayed() > 0 
                    ? (double) stat.getGamesWon() / stat.getGamesPlayed() * 100 
                    : 0;
                
                LeaderboardEntry entry = new LeaderboardEntry(
                    rank++,
                    player.getName(),
                    stat.getTotalScore(),
                    stat.getGamesPlayed(),
                    stat.getGamesWon(),
                    winRate,
                    stat.getWordsValidated()
                );
                leaderboard.add(entry);
            }
        }
        } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
            logger.error("Erreur lors du chargement du classement", e);
        }
        
        // Si la liste est vide, ajouter des données de démonstration
        if (leaderboard.isEmpty()) {
            addDemoData();
        }
    }
    
    /**
     * Ajouter des données de démonstration
     */
    private void addDemoData() {
        leaderboard.addAll(
            new LeaderboardEntry(1, "Champion", 15000, 50, 35, 70.0, 450),
            new LeaderboardEntry(2, "Expert", 12500, 45, 28, 62.2, 380),
            new LeaderboardEntry(3, "ProPlayer", 10000, 40, 22, 55.0, 320),
            new LeaderboardEntry(4, "Challenger", 8500, 35, 18, 51.4, 280),
            new LeaderboardEntry(5, "Rookie", 5000, 20, 8, 40.0, 150)
        );
    }
    
    /**
     * Obtenir la colonne de tri
     */
    private String getSortColumn() {
        String sortBy = sortByCombo.getValue();
        switch (sortBy) {
            case "Score total":
                return "total_score";
            case "Nombre de victoires":
                return "games_won";
            case "Taux de victoire":
                return "games_won"; // On trie par victoires, le taux est calculé
            case "Nombre de parties":
                return "games_played";
            case "Mots validés":
                return "words_validated";
            default:
                return "total_score";
        }
    }
    
    /**
     * Filtrer le classement par recherche
     */
    private void filterLeaderboard(String query) {
        if (query == null || query.isEmpty()) {
            leaderboardTable.setItems(leaderboard);
        } else {
            ObservableList<LeaderboardEntry> filtered = FXCollections.observableArrayList();
            for (LeaderboardEntry entry : leaderboard) {
                if (entry.getPlayerName().toLowerCase().contains(query.toLowerCase())) {
                    filtered.add(entry);
                }
            }
            leaderboardTable.setItems(filtered);
        }
    }
    
    /**
     * Charger les stats du joueur actuel
     */
    private void loadPlayerStats() {
        if (currentPlayerName == null) {
            playerRankLabel.setText("-");
            playerScoreLabel.setText("-");
            playerGamesLabel.setText("-");
            playerWinsLabel.setText("-");
            playerWordsLabel.setText("-");
            return;
        }
        
        try {
            Player player = playerDAO.findByName(currentPlayerName);
            if (player == null) {
                return;
            }
            
            GameStatistics stats = statsDAO.findByPlayerId(player.getId());
        if (stats != null) {
            // Trouver le rang
            int rank = findPlayerRank(currentPlayerName);
            playerRankLabel.setText(rank > 0 ? "#" + rank : "-");
            playerScoreLabel.setText(String.valueOf(stats.getTotalScore()));
            playerGamesLabel.setText(String.valueOf(stats.getGamesPlayed()));
            playerWinsLabel.setText(String.valueOf(stats.getGamesWon()));
            playerWordsLabel.setText(String.valueOf(stats.getWordsValidated()));
        }
        } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
            logger.error("Erreur lors de la mise à jour des stats du joueur", e);
        }
    }
    
    /**
     * Trouver le rang d'un joueur
     */
    private int findPlayerRank(String playerName) {
        for (LeaderboardEntry entry : leaderboard) {
            if (entry.getPlayerName().equals(playerName)) {
                return entry.getRank();
            }
        }
        return -1;
    }
    
    /**
     * Charger les statistiques globales
     */
    private void loadGlobalStats() {
        if (!leaderboard.isEmpty()) {
            LeaderboardEntry top = leaderboard.get(0);
            topPlayerLabel.setText(top.getPlayerName());
            topScoreLabel.setText(String.valueOf(top.getTotalScore()) + " pts");
        } else {
            topPlayerLabel.setText("-");
            topScoreLabel.setText("-");
        }
        
        try {
            int totalPlayers = playerDAO.count();
            int totalGames = statsDAO.getTotalGamesPlayed();
        
            totalPlayersLabel.setText(String.valueOf(totalPlayers > 0 ? totalPlayers : leaderboard.size()));
            totalGamesLabel.setText(String.valueOf(totalGames > 0 ? totalGames : calculateTotalGames()));
        } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
            logger.error("Erreur lors de la mise à jour des stats globales", e);
        }
    }
    
    private int calculateTotalGames() {
        int total = 0;
        for (LeaderboardEntry entry : leaderboard) {
            total += entry.getGamesPlayed();
        }
        return total;
    }
    
    @FXML
    private void handleRefresh() {
        loadLeaderboard();
        loadPlayerStats();
        loadGlobalStats();
    }
    
    @FXML
    private void handleBack() {
        navigation.showMainMenu();
    }
    
    /**
     * Classe pour les entrées du classement
     */
    public static class LeaderboardEntry {
        private final SimpleIntegerProperty rank;
        private final SimpleStringProperty playerName;
        private final SimpleIntegerProperty totalScore;
        private final SimpleIntegerProperty gamesPlayed;
        private final SimpleIntegerProperty wins;
        private final SimpleStringProperty winRate;
        private final SimpleIntegerProperty validatedWords;
        
        private static final DecimalFormat PERCENT_FORMAT = new DecimalFormat("0.0");
        
        public LeaderboardEntry(int rank, String playerName, int totalScore, 
                                int gamesPlayed, int wins, double winRate, int validatedWords) {
            this.rank = new SimpleIntegerProperty(rank);
            this.playerName = new SimpleStringProperty(playerName);
            this.totalScore = new SimpleIntegerProperty(totalScore);
            this.gamesPlayed = new SimpleIntegerProperty(gamesPlayed);
            this.wins = new SimpleIntegerProperty(wins);
            this.winRate = new SimpleStringProperty(PERCENT_FORMAT.format(winRate) + "%");
            this.validatedWords = new SimpleIntegerProperty(validatedWords);
        }
        
        public int getRank() { return rank.get(); }
        public SimpleIntegerProperty rankProperty() { return rank; }
        
        public String getPlayerName() { return playerName.get(); }
        public SimpleStringProperty playerNameProperty() { return playerName; }
        
        public int getTotalScore() { return totalScore.get(); }
        public SimpleIntegerProperty totalScoreProperty() { return totalScore; }
        
        public int getGamesPlayed() { return gamesPlayed.get(); }
        public SimpleIntegerProperty gamesPlayedProperty() { return gamesPlayed; }
        
        public int getWins() { return wins.get(); }
        public SimpleIntegerProperty winsProperty() { return wins; }
        
        public String getWinRate() { return winRate.get(); }
        public SimpleStringProperty winRateProperty() { return winRate; }
        
        public int getValidatedWords() { return validatedWords.get(); }
        public SimpleIntegerProperty validatedWordsProperty() { return validatedWords; }
    }
}
