package com.baccalaureatplus.service;

import com.baccalaureatplus.model.GameStatistics;
import com.baccalaureatplus.model.Player;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Service d'export des résultats en PDF et CSV
 */
public class ExportService {
    
    private static final Logger logger = LoggerFactory.getLogger(ExportService.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

        public record MultiplayerResultRow(String category, String word, String status, int points) {}
        public record MultiplayerRankingRow(int rank, String player, int score) {}
    
    /**
     * Exporter les statistiques en PDF
     */
    public void exportToPdf(List<GameStatistics> statistics, Path filePath) throws IOException {
        try (PdfWriter writer = new PdfWriter(filePath.toString());
             PdfDocument pdf = new PdfDocument(writer);
             Document document = new Document(pdf)) {
            
            // Titre
            Paragraph title = new Paragraph("Baccalauréat+ - Historique des parties")
                    .setFontSize(20)
                    .setBold()
                    .setTextAlignment(TextAlignment.CENTER)
                    .setMarginBottom(20);
            document.add(title);
            
            // Date d'export
            document.add(new Paragraph("Exporté le: " + 
                    java.time.LocalDateTime.now().format(DATE_FORMATTER))
                    .setFontSize(10)
                    .setTextAlignment(TextAlignment.RIGHT)
                    .setMarginBottom(20));
            
            // Tableau des statistiques
            Table table = new Table(UnitValue.createPercentArray(new float[]{15, 10, 15, 10, 10, 10, 20}))
                    .useAllAvailableWidth();
            
            // En-têtes
            String[] headers = {"Joueur", "Score", "Mode", "Lettre", "Validés", "Rejetés", "Date"};
            for (String header : headers) {
                Cell cell = new Cell()
                        .add(new Paragraph(header).setBold())
                        .setBackgroundColor(ColorConstants.LIGHT_GRAY)
                        .setTextAlignment(TextAlignment.CENTER);
                table.addHeaderCell(cell);
            }
            
            // Données
            for (GameStatistics stats : statistics) {
                table.addCell(new Cell().add(new Paragraph(stats.getPlayerName())));
                table.addCell(new Cell().add(new Paragraph(String.valueOf(stats.getScore())))
                        .setTextAlignment(TextAlignment.CENTER));
                table.addCell(new Cell().add(new Paragraph(stats.getGameMode())));
                table.addCell(new Cell().add(new Paragraph(stats.getLetter()))
                        .setTextAlignment(TextAlignment.CENTER));
                table.addCell(new Cell().add(new Paragraph(String.valueOf(stats.getWordsValidated())))
                        .setTextAlignment(TextAlignment.CENTER));
                table.addCell(new Cell().add(new Paragraph(String.valueOf(stats.getWordsRejected())))
                        .setTextAlignment(TextAlignment.CENTER));
                table.addCell(new Cell().add(new Paragraph(stats.getPlayedAt().format(DATE_FORMATTER))));
            }
            
            document.add(table);
            
            // Statistiques globales
            document.add(new Paragraph("\nStatistiques globales")
                    .setBold()
                    .setFontSize(14)
                    .setMarginTop(20));
            
            int totalGames = statistics.size();
            int totalScore = statistics.stream().mapToInt(GameStatistics::getScore).sum();
            double avgScore = statistics.stream().mapToInt(GameStatistics::getScore).average().orElse(0);
            
            document.add(new Paragraph("Nombre de parties: " + totalGames));
            document.add(new Paragraph("Score total cumulé: " + totalScore));
            document.add(new Paragraph(String.format("Score moyen: %.2f", avgScore)));
            
            logger.info("Export PDF créé: {}", filePath);
        }
    }
    
    /**
     * Exporter les statistiques en CSV
     */
    public void exportToCsv(List<GameStatistics> statistics, Path filePath) throws IOException {
        try (FileWriter writer = new FileWriter(filePath.toFile());
             CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT
                     .withHeader("Joueur", "Score", "Mode", "Lettre", "Mots validés", 
                                "Mots rejetés", "Durée", "Victoire", "Date"))) {
            
            for (GameStatistics stats : statistics) {
                printer.printRecord(
                    stats.getPlayerName(),
                    stats.getScore(),
                    stats.getGameMode(),
                    stats.getLetter(),
                    stats.getWordsValidated(),
                    stats.getWordsRejected(),
                    stats.getFormattedDuration(),
                    stats.isWon() ? "Oui" : "Non",
                    stats.getPlayedAt().format(DATE_FORMATTER)
                );
            }
            
            logger.info("Export CSV créé: {}", filePath);
        }
    }

        /**
         * Exporter les résultats multijoueur (écran Résultats) en PDF.
         * Exporte la lettre, le tableau "Mes réponses" (catégorie/mot/statut/points) et le tableau "Classement".
         */
        public void exportMultiplayerResultsToPdf(
                String letter,
                List<MultiplayerResultRow> myResults,
                List<MultiplayerRankingRow> ranking,
                Path filePath
        ) throws IOException {
                String safeLetter = letter != null ? letter.trim() : "";

                try (PdfWriter writer = new PdfWriter(filePath.toString());
                         PdfDocument pdf = new PdfDocument(writer);
                         Document document = new Document(pdf)) {

                        Paragraph title = new Paragraph("Baccalauréat+ - Résultats multijoueur")
                                .setFontSize(20)
                                .setBold()
                                .setTextAlignment(TextAlignment.CENTER)
                                .setMarginBottom(10);
                        document.add(title);

                        document.add(new Paragraph("Lettre: " + (!safeLetter.isEmpty() ? safeLetter : "?"))
                                .setFontSize(12)
                                .setTextAlignment(TextAlignment.CENTER)
                                .setMarginBottom(10));

                        document.add(new Paragraph("Exporté le: " + java.time.LocalDateTime.now().format(DATE_FORMATTER))
                                .setFontSize(10)
                                .setTextAlignment(TextAlignment.RIGHT)
                                .setMarginBottom(15));

                        // Mes réponses
                        document.add(new Paragraph("Mes réponses")
                                .setBold()
                                .setFontSize(14)
                                .setMarginBottom(10));

                        Table resultsTable = new Table(UnitValue.createPercentArray(new float[]{30, 35, 20, 15}))
                                .useAllAvailableWidth();

                        String[] resultHeaders = {"Catégorie", "Mot", "Statut", "Points"};
                        for (String header : resultHeaders) {
                                Cell cell = new Cell()
                                        .add(new Paragraph(header).setBold())
                                        .setBackgroundColor(ColorConstants.LIGHT_GRAY)
                                        .setTextAlignment(TextAlignment.CENTER);
                                resultsTable.addHeaderCell(cell);
                        }

                        if (myResults != null) {
                                for (MultiplayerResultRow row : myResults) {
                                        resultsTable.addCell(new Cell().add(new Paragraph(nullToEmpty(row.category()))));
                                        resultsTable.addCell(new Cell().add(new Paragraph(nullToEmpty(row.word()))));
                                        resultsTable.addCell(new Cell().add(new Paragraph(nullToEmpty(row.status()))));
                                        resultsTable.addCell(new Cell().add(new Paragraph(String.valueOf(row.points())))
                                                .setTextAlignment(TextAlignment.CENTER));
                                }
                        }
                        document.add(resultsTable);

                        // Classement
                        document.add(new Paragraph("\nClassement")
                                .setBold()
                                .setFontSize(14)
                                .setMarginTop(15)
                                .setMarginBottom(10));

                        Table rankingTable = new Table(UnitValue.createPercentArray(new float[]{15, 55, 30}))
                                .useAllAvailableWidth();

                        String[] rankingHeaders = {"Rang", "Joueur", "Score"};
                        for (String header : rankingHeaders) {
                                Cell cell = new Cell()
                                        .add(new Paragraph(header).setBold())
                                        .setBackgroundColor(ColorConstants.LIGHT_GRAY)
                                        .setTextAlignment(TextAlignment.CENTER);
                                rankingTable.addHeaderCell(cell);
                        }

                        if (ranking != null) {
                                for (MultiplayerRankingRow row : ranking) {
                                        rankingTable.addCell(new Cell().add(new Paragraph(String.valueOf(row.rank())))
                                                .setTextAlignment(TextAlignment.CENTER));
                                        rankingTable.addCell(new Cell().add(new Paragraph(nullToEmpty(row.player()))));
                                        rankingTable.addCell(new Cell().add(new Paragraph(String.valueOf(row.score())))
                                                .setTextAlignment(TextAlignment.CENTER));
                                }
                        }
                        document.add(rankingTable);

                        logger.info("Export PDF multijoueur créé: {}", filePath);
                }
        }

        /**
         * Exporter les résultats multijoueur (écran Résultats) en CSV.
         * Format: une section "Mes réponses" puis une section "Classement".
         */
        public void exportMultiplayerResultsToCsv(
                String letter,
                List<MultiplayerResultRow> myResults,
                List<MultiplayerRankingRow> ranking,
                Path filePath
        ) throws IOException {
                String safeLetter = letter != null ? letter.trim() : "";

                try (FileWriter writer = new FileWriter(filePath.toFile());
                         CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT)) {

                        printer.printRecord("Type", "Multijoueur");
                        printer.printRecord("Lettre", !safeLetter.isEmpty() ? safeLetter : "?");
                        printer.printRecord("Exporté le", java.time.LocalDateTime.now().format(DATE_FORMATTER));
                        printer.println();

                        printer.printRecord("Mes réponses");
                        printer.printRecord("Catégorie", "Mot", "Statut", "Points");
                        if (myResults != null) {
                                for (MultiplayerResultRow row : myResults) {
                                        printer.printRecord(
                                                nullToEmpty(row.category()),
                                                nullToEmpty(row.word()),
                                                nullToEmpty(row.status()),
                                                row.points()
                                        );
                                }
                        }

                        printer.println();

                        printer.printRecord("Classement");
                        printer.printRecord("Rang", "Joueur", "Score");
                        if (ranking != null) {
                                for (MultiplayerRankingRow row : ranking) {
                                        printer.printRecord(row.rank(), nullToEmpty(row.player()), row.score());
                                }
                        }

                        logger.info("Export CSV multijoueur créé: {}", filePath);
                }
        }

        private static String nullToEmpty(String s) {
                return s == null ? "" : s;
        }
    
    /**
     * Exporter le classement en PDF
     */
    public void exportLeaderboardToPdf(List<Player> players, Path filePath) throws IOException {
        try (PdfWriter writer = new PdfWriter(filePath.toString());
             PdfDocument pdf = new PdfDocument(writer);
             Document document = new Document(pdf)) {
            
            // Titre
            Paragraph title = new Paragraph("Baccalauréat+ - Classement des joueurs")
                    .setFontSize(20)
                    .setBold()
                    .setTextAlignment(TextAlignment.CENTER)
                    .setMarginBottom(20);
            document.add(title);
            
            // Tableau du classement
            Table table = new Table(UnitValue.createPercentArray(new float[]{10, 25, 15, 15, 15, 20}))
                    .useAllAvailableWidth();
            
            // En-têtes
            String[] headers = {"Rang", "Joueur", "Score total", "Parties", "Victoires", "Taux de victoire"};
            for (String header : headers) {
                Cell cell = new Cell()
                        .add(new Paragraph(header).setBold())
                        .setBackgroundColor(ColorConstants.LIGHT_GRAY)
                        .setTextAlignment(TextAlignment.CENTER);
                table.addHeaderCell(cell);
            }
            
            // Données
            int rank = 1;
            for (Player player : players) {
                Cell rankCell = new Cell().add(new Paragraph(String.valueOf(rank)));
                if (rank <= 3) {
                    rankCell.setBackgroundColor(rank == 1 ? ColorConstants.YELLOW : 
                                               rank == 2 ? ColorConstants.LIGHT_GRAY : 
                                               ColorConstants.ORANGE);
                }
                table.addCell(rankCell.setTextAlignment(TextAlignment.CENTER));
                
                table.addCell(new Cell().add(new Paragraph(player.getUsername())));
                table.addCell(new Cell().add(new Paragraph(String.valueOf(player.getTotalScore())))
                        .setTextAlignment(TextAlignment.CENTER));
                table.addCell(new Cell().add(new Paragraph(String.valueOf(player.getGamesPlayed())))
                        .setTextAlignment(TextAlignment.CENTER));
                table.addCell(new Cell().add(new Paragraph(String.valueOf(player.getGamesWon())))
                        .setTextAlignment(TextAlignment.CENTER));
                table.addCell(new Cell().add(new Paragraph(String.format("%.1f%%", player.getWinRate())))
                        .setTextAlignment(TextAlignment.CENTER));
                
                rank++;
            }
            
            document.add(table);
            
            logger.info("Export classement PDF créé: {}", filePath);
        }
    }
    
    /**
     * Exporter le classement en CSV
     */
    public void exportLeaderboardToCsv(List<Player> players, Path filePath) throws IOException {
        try (FileWriter writer = new FileWriter(filePath.toFile());
             CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT
                     .withHeader("Rang", "Joueur", "Score total", "Parties jouées", 
                                "Victoires", "Taux de victoire"))) {
            
            int rank = 1;
            for (Player player : players) {
                printer.printRecord(
                    rank,
                    player.getUsername(),
                    player.getTotalScore(),
                    player.getGamesPlayed(),
                    player.getGamesWon(),
                    String.format("%.1f%%", player.getWinRate())
                );
                rank++;
            }
            
            logger.info("Export classement CSV créé: {}", filePath);
        }
    }
}
