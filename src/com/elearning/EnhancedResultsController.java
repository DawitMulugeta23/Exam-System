package com.elearning;

import javafx.embed.swing.SwingFXUtils;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.geometry.Insets;
import javafx.geometry.Pos;

import java.awt.image.BufferedImage;
import java.io.File;
import java.sql.*;
import java.util.Map;

import javax.imageio.ImageIO;

public class EnhancedResultsController {
    
    @FXML private Button btnViewAnswers;
    @FXML private Button btnBackToDashboard;
    @FXML private Button btnDownloadCertificate;
    
    @FXML private Label lblExamTitle;
    @FXML private Label lblScore;
    @FXML private Label lblPercentage;
    @FXML private Label lblStatus;
    @FXML private Label lblRank;
    @FXML private Label lblTimeTaken;
    @FXML private Label lblTimePerQuestion;
    @FXML private Label lblCorrectAnswers;
    @FXML private Label lblWrongAnswers;
    @FXML private Label lblSkippedQuestions;
    
    private int resultId;
    
    public void setResultData(int resultId) {
        this.resultId = resultId;
        loadEnhancedResults();
    }
    
    private void loadEnhancedResults() {
        Map<String, Object> enhancedResults = (Map<String, Object>) 
            SessionManager.getInstance().getSessionData("enhancedResults");
        
        
        if (enhancedResults != null) {
            if (lblExamTitle != null) lblExamTitle.setText((String) enhancedResults.get("examTitle"));
            if (lblScore != null) lblScore.setText(String.format("%.1f", (Double) enhancedResults.get("score")));
            if (lblPercentage != null) lblPercentage.setText(String.format("%.1f%%", (Double) enhancedResults.get("percentage")));
            if (lblStatus != null) {
                lblStatus.setText((String) enhancedResults.get("status"));
                if ("Pass".equals(enhancedResults.get("status"))) {
                    lblStatus.setStyle("-fx-text-fill: #27ae60; -fx-font-weight: bold;");
                } else {
                    lblStatus.setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
                }
            }
            if (lblRank != null) lblRank.setText((Integer) enhancedResults.get("rank") + " / " + (Integer) enhancedResults.get("totalStudents"));
            if (lblTimeTaken != null) lblTimeTaken.setText((String) enhancedResults.get("timeTaken"));
            if (lblTimePerQuestion != null) lblTimePerQuestion.setText((String) enhancedResults.get("timePerQuestion"));
            if (lblCorrectAnswers != null) lblCorrectAnswers.setText(String.valueOf(enhancedResults.get("correct")));
            if (lblWrongAnswers != null) lblWrongAnswers.setText(String.valueOf(enhancedResults.get("wrong")));
            if (lblSkippedQuestions != null) lblSkippedQuestions.setText(String.valueOf(enhancedResults.get("skipped")));
        }
    }
    private boolean isEligibleForAllExamsCertificate() {
        try {
            int studentId = SessionManager.getInstance().getUserId();
            Connection conn = DatabaseConnection.getConnection();
            
            String totalExamsSql = """
                SELECT COUNT(*) as total_exams
                FROM exams e
                WHERE e.is_published = true 
                AND e.end_date >= NOW()
                AND e.academic_year = (SELECT academic_year FROM users WHERE user_id = ?)
                AND (e.department = (SELECT department FROM users WHERE user_id = ?) 
                     OR e.department = 'General'
                     OR e.exam_id IN (SELECT exam_id FROM exam_departments 
                                      WHERE department = (SELECT department FROM users WHERE user_id = ?)))
                """;
            
            PreparedStatement totalStmt = conn.prepareStatement(totalExamsSql);
            totalStmt.setInt(1, studentId);
            totalStmt.setInt(2, studentId);
            totalStmt.setInt(3, studentId);
            ResultSet totalRs = totalStmt.executeQuery();
            
            int totalExams = 0;
            if (totalRs.next()) {
                totalExams = totalRs.getInt("total_exams");
            }

            String takenExamsSql = """
                SELECT COUNT(DISTINCT r.exam_id) as taken_exams
                FROM results r
                JOIN exams e ON r.exam_id = e.exam_id
                WHERE r.student_id = ?
                AND r.status IN ('Pass', 'Fail')
                """;
            
            PreparedStatement takenStmt = conn.prepareStatement(takenExamsSql);
            takenStmt.setInt(1, studentId);
            ResultSet takenRs = takenStmt.executeQuery();
            
            int takenExams = 0;
            if (takenRs.next()) {
                takenExams = takenRs.getInt("taken_exams");
            }
            
            return takenExams >= totalExams;
            
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
    @FXML
    private void handleViewAnswers() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("AnswerReview.fxml"));
            Parent root = loader.load();
            
            AnswerReviewController controller = loader.getController();
            controller.setResultData(resultId);
            
            Stage reviewStage = new Stage();
            reviewStage.setTitle("Detailed Answer Review");
            reviewStage.setScene(new Scene(root, 900, 700));
            reviewStage.show();
            
        } catch (Exception e) {
            e.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Error");
            alert.setHeaderText("Cannot Load Answers");
            alert.setContentText("Failed to load detailed answer review: " + e.getMessage());
            alert.showAndWait();
        }
    }
    
    @FXML
    private void handleBackToDashboard() {
        try {
            Stage stage = (Stage) btnBackToDashboard.getScene().getWindow();
            Parent root = FXMLLoader.load(getClass().getResource("StudentDasboard.fxml"));
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle("Student Dashboard");
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @FXML
    private void handleDownloadCertificate() {
        if (!"Pass".equals(lblStatus.getText())) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Cannot Download Certificate");
            alert.setHeaderText("Passing Grade Required");
            alert.setContentText("You need a passing grade to download a certificate.\n" +
                               "Your current status: " + lblStatus.getText() + "\n\n" +
                               "Keep studying and try again!");
            alert.showAndWait();
            return;
        }
        
        Alert formatAlert = new Alert(Alert.AlertType.CONFIRMATION);
        formatAlert = new Alert(Alert.AlertType.CONFIRMATION);
        formatAlert.setTitle("Choose Certificate Format");
        formatAlert.setHeaderText("Select Certificate Format");
        formatAlert.setContentText("How would you like to save your certificate?");
        
        ButtonType btnPDF = new ButtonType("PDF (Recommended)");
        ButtonType btnImage = new ButtonType("Image (PNG)");
        ButtonType btnText = new ButtonType("Text Document");
        ButtonType btnCancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType btnComprehensive = new ButtonType("Comprehensive (All Exams)");
        
        formatAlert.getButtonTypes().setAll(btnPDF, btnImage, btnText, btnCancel);
        formatAlert.getButtonTypes().add(btnComprehensive);
        formatAlert.showAndWait().ifPresent(buttonType -> {
	        	
            if (buttonType == btnPDF) {
                downloadCertificateAsPDF();
            } else if (buttonType == btnImage) {
                downloadCertificateAsImage();
            } else if (buttonType == btnText) {
                downloadCertificateAsText();
            }
            
        });
    }
    private void downloadComprehensiveCertificate() {
        try {
            int studentId = SessionManager.getInstance().getUserId();
            Connection conn = DatabaseConnection.getConnection();
            
            String statsSql = """
                SELECT 
                    COUNT(*) as total_exams,
                    SUM(score) as total_score,
                    SUM(total_marks) as total_possible,
                    AVG(percentage) as average_percentage
                FROM results r
                WHERE r.student_id = ?
                AND r.status IN ('Pass', 'Fail')
                """;
            
            PreparedStatement statsStmt = conn.prepareStatement(statsSql);
            statsStmt.setInt(1, studentId);
            ResultSet statsRs = statsStmt.executeQuery();
            
            double totalScore = 0;
            double totalPossible = 0;
            double averagePercentage = 0;
            int totalExams = 0;
            
            if (statsRs.next()) {
                totalExams = statsRs.getInt("total_exams");
                totalScore = statsRs.getDouble("total_score");
                totalPossible = statsRs.getDouble("total_possible");
                averagePercentage = statsRs.getDouble("average_percentage");
            }
            
            String overallStatus = averagePercentage >= 50 ? "PASS" : "FAIL";
            
            
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    private void downloadCertificateAsPDF() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save PDF Certificate");
        fileChooser.setInitialFileName("Certificate_" + getSafeFileName(lblExamTitle.getText()) + ".pdf");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Files", "*.pdf"));
        
        configureFileChooser(fileChooser);
        
        Stage stage = (Stage) btnDownloadCertificate.getScene().getWindow();
        File file = fileChooser.showSaveDialog(stage);
        
        if (file != null) {
            boolean success = createPDFCertificate(file, 
                lblExamTitle.getText(),
                Double.parseDouble(lblScore.getText()),
                Double.parseDouble(lblPercentage.getText().replace("%", "")),
                SessionManager.getInstance().getCurrentUser().getFullName(),
                SessionManager.getInstance().getUserId()
            );
            
            showDownloadResult(success, file, "PDF");
        }
    }

    private void downloadCertificateAsImage() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Image Certificate");
        fileChooser.setInitialFileName("Certificate_" + getSafeFileName(lblExamTitle.getText()) + ".png");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG Images", "*.png"));
        
        configureFileChooser(fileChooser);
        
        Stage stage = (Stage) btnDownloadCertificate.getScene().getWindow();
        File file = fileChooser.showSaveDialog(stage);
        
        if (file != null) {
            boolean success = createSimpleCertificate(file,
                lblExamTitle.getText(),
                Double.parseDouble(lblScore.getText()),
                Double.parseDouble(lblPercentage.getText().replace("%", "")),
                SessionManager.getInstance().getCurrentUser().getFullName(),
                SessionManager.getInstance().getUserId()
            );
            
            showDownloadResult(success, file, "Image");
        }
    }

    private void downloadCertificateAsText() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Text Certificate");
        fileChooser.setInitialFileName("Certificate_" + getSafeFileName(lblExamTitle.getText()) + ".txt");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text Files", "*.txt"));
        
        configureFileChooser(fileChooser);
        
        Stage stage = (Stage) btnDownloadCertificate.getScene().getWindow();
        File file = fileChooser.showSaveDialog(stage);
        
        if (file != null) {
            try (java.io.PrintWriter writer = new java.io.PrintWriter(file)) {
                writer.println("═══════════════════════════════════════════════════");
                writer.println("           CERTIFICATE OF ACHIEVEMENT");
                writer.println("═══════════════════════════════════════════════════");
                writer.println();
                writer.println("This certifies that");
                writer.println();
                writer.println("    " + SessionManager.getInstance().getCurrentUser().getFullName().toUpperCase());
                writer.println();
                writer.println("has successfully completed");
                writer.println();
                writer.println("    \"" + lblExamTitle.getText() + "\"");
                writer.println();
                writer.println("With a score of: " + lblScore.getText() + " (" + lblPercentage.getText() + ")");
                writer.println();
                writer.println("Awarded on: " + java.time.LocalDate.now());
                writer.println();
                writer.println("Certificate ID: CERT-" + SessionManager.getInstance().getUserId() + 
                              "-" + System.currentTimeMillis());
                writer.println("═══════════════════════════════════════════════════");
                
                showDownloadResult(true, file, "Text");
                
            } catch (Exception e) {
                e.printStackTrace();
                showDownloadResult(false, file, "Text");
            }
        }
    }

    private void configureFileChooser(FileChooser fileChooser) {
        String userHome = System.getProperty("user.home");
        File documentsDir = new File(userHome, "Documents");
        
        if (documentsDir.exists() && documentsDir.isDirectory()) {
            fileChooser.setInitialDirectory(documentsDir);
        } else {
            File desktopDir = new File(userHome, "Desktop");
            if (desktopDir.exists() && desktopDir.isDirectory()) {
                fileChooser.setInitialDirectory(desktopDir);
            } else {
                fileChooser.setInitialDirectory(new File(userHome));
            }
        }
    }

    private void showDownloadResult(boolean success, File file, String format) {
        if (success) {
            Alert successAlert = new Alert(Alert.AlertType.INFORMATION);
            successAlert.setTitle("Download Successful");
            successAlert.setHeaderText("✅ Certificate Saved Successfully");
            successAlert.setContentText(format + " certificate has been saved to:\n\n" +
                                      file.getAbsolutePath() + "\n\n" +
                                      "File size: " + (file.length() / 1024) + " KB\n" +
                                      "Would you like to open it now?");
            
            ButtonType btnOpen = new ButtonType("Open");
            ButtonType btnClose = new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE);
            successAlert.getButtonTypes().setAll(btnOpen, btnClose);
            
            successAlert.showAndWait().ifPresent(buttonType -> {
                if (buttonType == btnOpen) {
                    try {
                        java.awt.Desktop.getDesktop().open(file);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            });
            
            logCertificateDownload();
            
        } else {
            Alert errorAlert = new Alert(Alert.AlertType.ERROR);
            errorAlert.setTitle("Download Failed");
            errorAlert.setHeaderText("❌ Certificate Generation Failed");
            errorAlert.setContentText("Unable to save the " + format.toLowerCase() + " certificate.\n" +
                                    "Please try again or choose a different format.");
            errorAlert.showAndWait();
        }
    }

    private String getSafeFileName(String fileName) {
        return fileName.replaceAll("[^a-zA-Z0-9.-]", "_");
    }

    private void logCertificateDownload() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "UPDATE certificates SET download_count = download_count + 1 " +
                        "WHERE result_id = ? ORDER BY certificate_id DESC LIMIT 1";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, resultId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Failed to log download: " + e.getMessage());
        }
    }
    
    private boolean createPDFCertificate(File file, String examTitle, double score, 
            double percentage, String studentName, int studentId) {
        try {
            return createSimpleCertificate(file, examTitle, score, percentage, studentName, studentId);
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
    
    private boolean createSimpleCertificate(File outputFile, String examTitle, double score, 
            double percentage, String studentName, int studentId) {
        try {
            VBox certificateLayout = new VBox(20);
            certificateLayout.setStyle("-fx-padding: 40; -fx-background-color: white; -fx-border-color: gold; -fx-border-width: 5;");
            certificateLayout.setAlignment(Pos.CENTER);

            Label title = new Label("CERTIFICATE OF ACHIEVEMENT FROM ETHIOPIA ONLINE SCHOOL");
            title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #1565c0;");

            Separator line = new Separator();
            line.setPrefWidth(400);

            Label presentedTo = new Label("This certifies that");
            presentedTo.setStyle("-fx-font-size: 14px;");

            Label name = new Label(studentName.toUpperCase());
            name.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: black;");

            Label hasCompleted = new Label("has successfully completed");
            hasCompleted.setStyle("-fx-font-size: 14px;");

            Label exam = new Label("\"" + examTitle + "\"");
            exam.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #1565c0;");

            Label scoreLabel = new Label("With a score of " + score + " (" + percentage + "%)");
            scoreLabel.setStyle("-fx-font-size: 14px;");

            Label date = new Label("Awarded on: " + java.time.LocalDate.now());
            date.setStyle("-fx-font-size: 12px; -fx-font-style: italic;");

            Label certId = new Label("Certificate ID: CERT-" + studentId + "-" + System.currentTimeMillis());
            certId.setStyle("-fx-font-size: 10px; -fx-text-fill: gray;");

            certificateLayout.getChildren().addAll(title, line, presentedTo, name, hasCompleted, exam, scoreLabel, date, certId);

            Scene scene = new Scene(certificateLayout, 600, 400);
            WritableImage image = scene.snapshot(null);

            BufferedImage bufferedImage = SwingFXUtils.fromFXImage(image, null);
            ImageIO.write(bufferedImage, "PNG", outputFile);

            return true;

        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}