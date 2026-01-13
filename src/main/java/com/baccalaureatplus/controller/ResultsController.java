package com.baccalaureatplus.controller;

import com.baccalaureatplus.model.Category;
import com.baccalaureatplus.model.GameSession;
import com.baccalaureatplus.model.GameStatistics;
import com.baccalaureatplus.model.Player;
import com.baccalaureatplus.network.GameClient;
import com.baccalaureatplus.network.GameServer;
import com.baccalaureatplus.service.ExportService;
import com.baccalaureatplus.service.GameService;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.ResourceBundle;

/**
 * Contrôleur de l'écran des résultats
 */
public class ResultsController implements Initializable {
    
    private static final Logger logger = LoggerFactory.getLogger(ResultsController.class);
    
    @FXML private Label letterLabel;
    @FXML private Label totalScoreLabel;
    @FXML private Label validatedCountLabel;
    @FXML private TableView<ResultEntry> resultsTable;
    @FXML private TableColumn<ResultEntry, String> categoryColumn;
    @FXML private TableColumn<ResultEntry, String> wordColumn;
    @FXML private TableColumn<ResultEntry, String> statusColumn;
    @FXML private TableColumn<ResultEntry, Integer> pointsColumn;
    @FXML private VBox multiplayerResults;
    @FXML private TableView<RankingEntry> rankingTable;
    @FXML private Button playAgainButton;
    @FXML private Button exportPdfButton;
    @FXML private Button exportCsvButton;
    @FXML private Button menuButton;
    
    private final NavigationManager navigation = NavigationManager.getInstance();
    private final GameService gameService = GameService.getInstance();
    private final ExportService exportService = new ExportService();
    
    private GameSession session;
    private Player currentPlayer;
    private final ObservableList<ResultEntry> results = FXCollections.observableArrayList();

    private final ObservableList<RankingEntry> ranking = FXCollections.observableArrayList();

    private boolean displayingNetworkMultiplayerResults = false;
    
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        session = gameService.getCurrentSession();
        currentPlayer = gameService.getCurrentPlayer();

        setupTable();

        // Mode multijoueur "réseau": pas de session GameService côté client.
        Map<String, Integer> multiplayerScores = navigation.getData("multiplayerScores");
        Map<String, Map<String, String>> multiplayerAnswers = navigation.getData("multiplayerAnswers");
        Map<String, String> multiplayerNames = navigation.getData("multiplayerPlayerNames");
        String multiplayerLetter = navigation.getData("multiplayerLetter");

        // IMPORTANT: si des résultats multijoueur sont présents dans NavigationManager,
        // on DOIT les afficher en priorité (même si une ancienne session solo existe encore dans GameService).
        if (multiplayerScores != null && multiplayerAnswers != null) {
            displayingNetworkMultiplayerResults = true;
            loadMultiplayerResults(multiplayerLetter, multiplayerScores, multiplayerAnswers, multiplayerNames);
            logger.info("Écran des résultats initialisé (multijoueur)");

            // Éviter d'afficher des résultats obsolètes si l'utilisateur rejoue ensuite en solo.
            navigation.removeData("multiplayerScores");
            navigation.removeData("multiplayerAnswers");
            navigation.removeData("multiplayerPlayerNames");
            navigation.removeData("multiplayerLetter");
            return;
        }

        if (session == null || currentPlayer == null) {
            logger.error("Session ou joueur non trouvé");
            navigation.showMainMenu();
            return;
        }

        loadResults();

        // Afficher le classement en mode multijoueur (mode GameService)
        if (session.getGameMode() == GameSession.GameMode.MULTIPLAYER) {
            multiplayerResults.setVisible(true);
            multiplayerResults.setManaged(true);
            loadMultiplayerRanking();
        }
        
        logger.info("Écran des résultats initialisé");
    }
    
    /**
     * Configurer le tableau
     */
    private void setupTable() {
        categoryColumn.setCellValueFactory(data -> data.getValue().categoryProperty());
        wordColumn.setCellValueFactory(data -> data.getValue().wordProperty());
        statusColumn.setCellValueFactory(data -> data.getValue().statusProperty());
        pointsColumn.setCellValueFactory(data -> data.getValue().pointsProperty().asObject());
        
        // Colorer les lignes selon le statut
        resultsTable.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(ResultEntry item, boolean empty) {
                super.updateItem(item, empty);
                if (item == null || empty) {
                    setStyle("");
                } else if (item.getPoints() > 0) {
                    setStyle("-fx-background-color: #d4edda;");
                } else if (!item.getWord().isEmpty()) {
                    setStyle("-fx-background-color: #f8d7da;");
                } else {
                    setStyle("");
                }
            }
        });
        
        resultsTable.setItems(results);
    }
    
    /**
     * Charger les résultats
     */
    private void loadResults() {
        letterLabel.setText(session.getCurrentLetter());
        
        Map<Category, GameSession.WordEntry> answers = session.getPlayerAnswers(currentPlayer);
        
        int totalScore = 0;
        int validated = 0;
        int total = session.getCategories().size();
        
        results.clear();
        
        for (Category category : session.getCategories()) {
            GameSession.WordEntry entry = answers.get(category);
            
            String word = "";
            String status = "Non rempli";
            int points = 0;
            
            if (entry != null) {
                word = entry.getWord();
                
                if (entry.isValid()) {
                    status = "✅ Validé";
                    points = entry.getScore();
                    validated++;
                } else if (word != null && !word.isEmpty()) {
                    status = "❌ Rejeté";
                }
            }
            
            totalScore += points;
            results.add(new ResultEntry(category.getName(), word, status, points));
        }
        
        totalScoreLabel.setText(String.valueOf(totalScore));
        validatedCountLabel.setText(validated + "/" + total);
        
        currentPlayer.setCurrentScore(totalScore);
    }
    
    /**
     * Charger le classement multijoueur
     */
    private void loadMultiplayerRanking() {
        // TODO: Implémenter le classement multijoueur
    }

    private void loadMultiplayerResults(
        String letter,
        Map<String, Integer> scores,
        Map<String, Map<String, String>> allAnswers,
        Map<String, String> playerNames
    ) {
        Map<String, Map<String, Boolean>> validByPlayer = navigation.getData("multiplayerValidByPlayer");
        Map<String, Map<String, Integer>> pointsByPlayer = navigation.getData("multiplayerPointsByPlayer");

        GameClient client = navigation.getData("gameClient");
        String myPlayerId = client != null ? client.playerIdProperty().get() : null;
        if (myPlayerId == null) {
            // Fallback: prendre le premier joueur
            myPlayerId = allAnswers.keySet().stream().findFirst().orElse(null);
        }
        if (myPlayerId == null) {
            showError("Impossible d'afficher les résultats (joueur introuvable)");
            navigation.showMainMenu();
            return;
        }

        String safeLetter = letter != null ? letter.trim() : "";
        if (safeLetter.isEmpty() && client != null) {
            safeLetter = client.currentLetterProperty().get();
            safeLetter = safeLetter != null ? safeLetter.trim() : "";
        }

        letterLabel.setText(!safeLetter.isEmpty() ? safeLetter : "?");

        int totalScore = scores.getOrDefault(myPlayerId, 0);
        totalScoreLabel.setText(String.valueOf(totalScore));

        // Déduire la liste des catégories (union des clés)
        List<String> categories = new ArrayList<>();
        for (Map<String, String> byCat : allAnswers.values()) {
            if (byCat == null) continue;
            for (String cat : byCat.keySet()) {
                if (cat != null && !cat.isBlank() && !categories.contains(cat)) {
                    categories.add(cat);
                }
            }
        }

        // Construire le détail de MES réponses avec la même règle de points que le serveur:
        // Le serveur peut envoyer pointsByPlayer/validByPlayer. Si présents, on les utilise.
        // Sinon fallback: 10 si unique, 5 si partagé, 0 si vide ou mauvaise lettre.
        results.clear();
        Map<String, String> myAnswers = allAnswers.getOrDefault(myPlayerId, new HashMap<>());

        int validated = 0;
        for (String category : categories) {
            String word = myAnswers.getOrDefault(category, "");
            word = word == null ? "" : word.trim();

            int points = 0;
            String status = "Non rempli";

            Boolean serverValid = null;
            Integer serverPoints = null;
            if (validByPlayer != null) {
                Map<String, Boolean> byCat = validByPlayer.get(myPlayerId);
                if (byCat != null) serverValid = byCat.get(category);
            }
            if (pointsByPlayer != null) {
                Map<String, Integer> byCat = pointsByPlayer.get(myPlayerId);
                if (byCat != null) serverPoints = byCat.get(category);
            }

            if (serverValid != null) {
                boolean isValid = serverValid;
                points = serverPoints != null ? serverPoints : 0;
                if (word.isEmpty()) {
                    status = "Non rempli";
                } else if (isValid) {
                    status = "✅ Validé";
                    validated++;
                } else {
                    status = "❌ Rejeté";
                }
            } else {
                // Fallback ancien: seulement lettre + unicité
                if (!word.isEmpty() && !safeLetter.isEmpty() && word.toUpperCase().startsWith(safeLetter.toUpperCase())) {
                    String normalized = word.toLowerCase();
                    int count = 0;
                    for (Map<String, String> byCat : allAnswers.values()) {
                        if (byCat == null) continue;
                        String w = byCat.get(category);
                        if (w != null && !w.isBlank() && w.trim().toUpperCase().startsWith(safeLetter.toUpperCase())) {
                            if (w.trim().toLowerCase().equals(normalized)) {
                                count++;
                            }
                        }
                    }

                    points = (count <= 1) ? 10 : 5;
                    status = "✅ Compté";
                    validated++;
                } else if (!word.isEmpty()) {
                    status = "❌ Rejeté";
                }
            }

            results.add(new ResultEntry(category, word, status, points));
        }

        validatedCountLabel.setText(validated + "/" + categories.size());

        // Classement
        multiplayerResults.setVisible(true);
        multiplayerResults.setManaged(true);

        ranking.clear();
        List<Map.Entry<String, Integer>> sorted = scores.entrySet().stream()
            .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
            .collect(Collectors.toList());

        int rankPos = 1;
        for (Map.Entry<String, Integer> entry : sorted) {
            String pid = entry.getKey();
            String pname = (playerNames != null) ? playerNames.get(pid) : null;
            if (pname == null || pname.isBlank()) {
                pname = pid.length() >= 6 ? pid.substring(0, 6) : pid;
            }
            ranking.add(new RankingEntry(rankPos++, pname, entry.getValue()));
        }

        setupRankingTable();

        // Activer l'export pour les résultats multijoueur affichés
        exportPdfButton.setDisable(results.isEmpty());
        exportCsvButton.setDisable(results.isEmpty());
    }

    private void setupRankingTable() {
        // Les colonnes sont définies dans le FXML (sans fx:id), on les récupère par index.
        if (rankingTable.getColumns().size() >= 3) {
            @SuppressWarnings("unchecked")
            TableColumn<RankingEntry, Number> rankCol = (TableColumn<RankingEntry, Number>) rankingTable.getColumns().get(0);
            @SuppressWarnings("unchecked")
            TableColumn<RankingEntry, String> playerCol = (TableColumn<RankingEntry, String>) rankingTable.getColumns().get(1);
            @SuppressWarnings("unchecked")
            TableColumn<RankingEntry, Number> scoreCol = (TableColumn<RankingEntry, Number>) rankingTable.getColumns().get(2);

            rankCol.setCellValueFactory(data -> data.getValue().rankProperty());
            playerCol.setCellValueFactory(data -> data.getValue().playerProperty());
            scoreCol.setCellValueFactory(data -> data.getValue().scoreProperty());
        }

        rankingTable.setItems(ranking);
    }
    
    @FXML
    private void handlePlayAgain() {
        // Multijoueur "réseau": on revient au lobby.
        if (displayingNetworkMultiplayerResults) {
            navigation.showMultiplayerLobby();
            return;
        }

        // Créer une nouvelle session
        String playerName = currentPlayer.getUsername();
        
        try {
            if (session.getGameMode() == GameSession.GameMode.SOLO) {
                gameService.createSoloSession(playerName);
                navigation.showGame();
            } else {
                // En multijoueur, retourner au lobby
                navigation.showMultiplayerLobby();
            }
        } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
            logger.error("Erreur lors de la création de la session", e);
        }
    }
    
    @FXML
    private void handleExportPdf() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Exporter en PDF");
        fileChooser.setInitialFileName("resultats_baccalaureat.pdf");
        fileChooser.getExtensionFilters().add(
            new FileChooser.ExtensionFilter("PDF Files", "*.pdf")
        );
        
        File file = fileChooser.showSaveDialog(navigation.getPrimaryStage());
        if (file != null) {
            try {
                if (displayingNetworkMultiplayerResults) {
                    exportService.exportMultiplayerResultsToPdf(
                        letterLabel.getText(),
                        results.stream()
                            .map(r -> new ExportService.MultiplayerResultRow(r.getCategory(), r.getWord(), r.getStatus(), r.getPoints()))
                            .collect(Collectors.toList()),
                        ranking.stream()
                            .map(r -> new ExportService.MultiplayerRankingRow(r.getRank(), r.getPlayer(), r.getScore()))
                            .collect(Collectors.toList()),
                        file.toPath()
                    );
                } else {
                    List<GameStatistics> stats = gameService.getRecentGames(1);
                    exportService.exportToPdf(stats, file.toPath());
                }
                showInfo("Export réussi", "Fichier PDF créé avec succès");
            } catch (Exception e) {
                showError("Erreur lors de l'export PDF: " + e.getMessage());
                logger.error("Erreur export PDF", e);
            }
        }
    }
    
    @FXML
    private void handleExportCsv() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Exporter en CSV");
        fileChooser.setInitialFileName("resultats_baccalaureat.csv");
        fileChooser.getExtensionFilters().add(
            new FileChooser.ExtensionFilter("CSV Files", "*.csv")
        );
        
        File file = fileChooser.showSaveDialog(navigation.getPrimaryStage());
        if (file != null) {
            try {
                if (displayingNetworkMultiplayerResults) {
                    exportService.exportMultiplayerResultsToCsv(
                        letterLabel.getText(),
                        results.stream()
                            .map(r -> new ExportService.MultiplayerResultRow(r.getCategory(), r.getWord(), r.getStatus(), r.getPoints()))
                            .collect(Collectors.toList()),
                        ranking.stream()
                            .map(r -> new ExportService.MultiplayerRankingRow(r.getRank(), r.getPlayer(), r.getScore()))
                            .collect(Collectors.toList()),
                        file.toPath()
                    );
                } else {
                    List<GameStatistics> stats = gameService.getRecentGames(1);
                    exportService.exportToCsv(stats, file.toPath());
                }
                showInfo("Export réussi", "Fichier CSV créé avec succès");
            } catch (Exception e) {
                showError("Erreur lors de l'export CSV: " + e.getMessage());
                logger.error("Erreur export CSV", e);
            }
        }
    }
    
    @FXML
    private void handleMainMenu() {
        displayingNetworkMultiplayerResults = false;

        // Si on vient d'une partie multijoueur réseau, on libère la connexion.
        cleanupMultiplayerState();
        navigation.showMainMenu();
    }

    private void cleanupMultiplayerState() {
        GameClient client = navigation.getData("gameClient");
        if (client != null) {
            try {
                client.leaveSession();
            } catch (Exception ignored) {
                // best-effort
            }
            client.disconnect();
        }

        GameServer server = navigation.getData("gameServer");
        if (server != null) {
            try {
                server.stop();
            } catch (Exception ignored) {
                // best-effort
            }
        }

        navigation.removeData("gameClient");
        navigation.removeData("gameServer");
        navigation.removeData("joinCode");
        navigation.removeData("isHost");
        navigation.removeData("multiplayerLetter");
        navigation.removeData("multiplayerDuration");
        navigation.removeData("multiplayerScores");
        navigation.removeData("multiplayerAnswers");
        navigation.removeData("multiplayerPlayerNames");
        navigation.removeData("multiplayerValidByPlayer");
        navigation.removeData("multiplayerPointsByPlayer");
    }
    
    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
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
     * Classe pour les entrées du tableau de résultats
     */
    public static class ResultEntry {
        private final SimpleStringProperty category;
        private final SimpleStringProperty word;
        private final SimpleStringProperty status;
        private final SimpleIntegerProperty points;
        
        public ResultEntry(String category, String word, String status, int points) {
            this.category = new SimpleStringProperty(category);
            this.word = new SimpleStringProperty(word != null ? word : "");
            this.status = new SimpleStringProperty(status);
            this.points = new SimpleIntegerProperty(points);
        }
        
        public String getCategory() { return category.get(); }
        public SimpleStringProperty categoryProperty() { return category; }
        
        public String getWord() { return word.get(); }
        public SimpleStringProperty wordProperty() { return word; }
        
        public String getStatus() { return status.get(); }
        public SimpleStringProperty statusProperty() { return status; }
        
        public int getPoints() { return points.get(); }
        public SimpleIntegerProperty pointsProperty() { return points; }
    }

    public static class RankingEntry {
        private final SimpleIntegerProperty rank;
        private final SimpleStringProperty player;
        private final SimpleIntegerProperty score;

        public RankingEntry(int rank, String player, int score) {
            this.rank = new SimpleIntegerProperty(rank);
            this.player = new SimpleStringProperty(player);
            this.score = new SimpleIntegerProperty(score);
        }

        public int getRank() { return rank.get(); }
        public String getPlayer() { return player.get(); }
        public int getScore() { return score.get(); }

        public SimpleIntegerProperty rankProperty() { return rank; }
        public SimpleStringProperty playerProperty() { return player; }
        public SimpleIntegerProperty scoreProperty() { return score; }
    }
}
