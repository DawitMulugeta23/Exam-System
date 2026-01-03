package com.elearning;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import java.sql.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

public class ResultsController {
    
    @FXML private Label lblExamName;
    @FXML private Label lblResultStatus;
    @FXML private Label lblScore;
    @FXML private Label lblTotalMarks;
    @FXML private Label lblPercentage;
    @FXML private Label lblTimeTaken;
    @FXML private Label lblCorrectAnswers;
    @FXML private Label lblWrongAnswers;
    @FXML private Label lblSkippedQuestions;
    @FXML private Label lblSubmissionTime;
    
    @FXML private TableView<Map<String, Object>> tblQuestionReview;
    @FXML private TableColumn<Map<String, Object>, Integer> colQuestionNo;
    @FXML private TableColumn<Map<String, Object>, String> colQuestionStatus;
    @FXML private TableColumn<Map<String, Object>, String> colYourAnswer;
    @FXML private TableColumn<Map<String, Object>, String> colCorrectAnswer;
    @FXML private TableColumn<Map<String, Object>, Integer> colMarks;
    
    @FXML private Button btnBackToDashboard;
    @FXML private Button btnViewDetailedReport;
    @FXML private Button btnPrintResult;
    
    private int resultId;
    private ObservableList<Map<String, Object>> questionReviewData = FXCollections.observableArrayList();
    
    public void setResultData(int resultId) {
        this.resultId = resultId;
        loadResultDetails();
        loadQuestionReview();
    }
    
    private void loadResultDetails() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT r.*, e.exam_title, e.total_marks, e.passing_marks " +
                        "FROM results r " +
                        "JOIN exams e ON r.exam_id = e.exam_id " +
                        "WHERE r.result_id = ?";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, resultId);
            
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                // Set exam name
                lblExamName.setText("Exam: " + rs.getString("exam_title"));
                
                // Set score and marks
                double score = rs.getDouble("score");
                int totalMarks = rs.getInt("total_marks");
                double percentage = rs.getDouble("percentage");
                String status = rs.getString("status");
                
                lblScore.setText(String.format("%.1f", score));
                lblTotalMarks.setText("out of " + totalMarks);
                lblPercentage.setText(String.format("%.1f", percentage));
                lblResultStatus.setText(status);
                
                // Set status color
                if ("Pass".equals(status)) {
                    lblResultStatus.setStyle("-fx-text-fill: #27ae60;");
                } else {
                    lblResultStatus.setStyle("-fx-text-fill: #e74c3c;");
                }
                
                // Calculate and set time taken
                LocalDateTime startTime = rs.getTimestamp("start_time").toLocalDateTime();
                LocalDateTime endTime = rs.getTimestamp("end_time").toLocalDateTime();
                Duration duration = Duration.between(startTime, endTime);
                
                long hours = duration.toHours();
                long minutes = duration.toMinutesPart();
                long seconds = duration.toSecondsPart();
                
                lblTimeTaken.setText(String.format("%02d:%02d:%02d", hours, minutes, seconds));
                
                // Set submission time
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                lblSubmissionTime.setText(endTime.format(formatter));
                
                // Calculate correct/wrong/skipped answers
                calculateAnswerStatistics();
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void calculateAnswerStatistics() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            // Count correct answers
            String correctSql = "SELECT COUNT(*) FROM student_answers WHERE result_id = ? AND is_correct = true";
            PreparedStatement correctStmt = conn.prepareStatement(correctSql);
            correctStmt.setInt(1, resultId);
            ResultSet rs = correctStmt.executeQuery();
            int correctCount = rs.next() ? rs.getInt(1) : 0;
            
            // Count wrong answers
            String wrongSql = "SELECT COUNT(*) FROM student_answers WHERE result_id = ? AND is_correct = false";
            PreparedStatement wrongStmt = conn.prepareStatement(wrongSql);
            wrongStmt.setInt(1, resultId);
            rs = wrongStmt.executeQuery();
            int wrongCount = rs.next() ? rs.getInt(1) : 0;
            
            // Count total questions
            String totalSql = "SELECT COUNT(*) FROM student_answers WHERE result_id = ?";
            PreparedStatement totalStmt = conn.prepareStatement(totalSql);
            totalStmt.setInt(1, resultId);
            rs = totalStmt.executeQuery();
            int totalCount = rs.next() ? rs.getInt(1) : 0;
            
            int skippedCount = totalCount - correctCount - wrongCount;
            
            lblCorrectAnswers.setText(String.valueOf(correctCount));
            lblWrongAnswers.setText(String.valueOf(wrongCount));
            lblSkippedQuestions.setText(String.valueOf(skippedCount));
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void loadQuestionReview() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT sa.*, q.question_text, q.correct_answer, q.marks " +
                        "FROM student_answers sa " +
                        "JOIN questions q ON sa.question_id = q.question_id " +
                        "WHERE sa.result_id = ? " +
                        "ORDER BY sa.question_id";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, resultId);
            
            ResultSet rs = pstmt.executeQuery();
            questionReviewData.clear();
            int questionNo = 1;
            
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("questionNo", questionNo++);
                row.put("questionText", rs.getString("question_text"));
                
                String selectedAnswer = rs.getString("selected_answer");
                String correctAnswer = rs.getString("correct_answer");
                boolean isCorrect = rs.getBoolean("is_correct");
                
                // Determine question status
                String status;
                if (selectedAnswer == null) {
                    status = "Skipped";
                } else if (isCorrect) {
                    status = "Correct";
                } else {
                    status = "Wrong";
                }
                
                row.put("status", status);
                row.put("yourAnswer", selectedAnswer != null ? selectedAnswer : "-");
                row.put("correctAnswer", correctAnswer);
                row.put("marks", rs.getInt("marks"));
                row.put("earned", isCorrect ? rs.getInt("marks") : 0);
                
                questionReviewData.add(row);
            }
            
            setupQuestionReviewTable();
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void setupQuestionReviewTable() {
        colQuestionNo.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleIntegerProperty(
                (Integer) data.getValue().get("questionNo")
            ).asObject()
        );
        
        colQuestionStatus.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                data.getValue().get("status").toString()
            )
        );
        
        colYourAnswer.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                data.getValue().get("yourAnswer").toString()
            )
        );
        
        colCorrectAnswer.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                data.getValue().get("correctAnswer").toString()
            )
        );
        
        colMarks.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleIntegerProperty(
                (Integer) data.getValue().get("earned")
            ).asObject()
        );
        
        // Add cell factory for status column to set colors
        colQuestionStatus.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(status);
                    switch (status) {
                        case "Correct":
                            setStyle("-fx-text-fill: #27ae60; -fx-font-weight: bold;");
                            break;
                        case "Wrong":
                            setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
                            break;
                        case "Skipped":
                            setStyle("-fx-text-fill: #f39c12; -fx-font-weight: bold;");
                            break;
                    }
                }
            }
        });
        
        tblQuestionReview.setItems(questionReviewData);
    }
    
    @FXML
    private void handleBackToDashboard() {
        try {
            String userType = SessionManager.getInstance().getUserType();
            String fxmlFile = "";
            
            switch (userType) {
                case "student":
                    fxmlFile = "/fxml/StudentDashboard.fxml";
                    break;
                case "instructor":
                    fxmlFile = "/fxml/InstructorDashboard.fxml";
                    break;
                case "admin":
                    fxmlFile = "/fxml/AdminDashboard.fxml";
                    break;
            }
            
            Stage stage = (Stage) btnBackToDashboard.getScene().getWindow();
            Parent root = FXMLLoader.load(getClass().getResource(fxmlFile));
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle(userType.substring(0, 1).toUpperCase() + userType.substring(1) + " Dashboard");
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @FXML
    private void handleViewDetailedReport() {
        try {
            // Create detailed report dialog
            Stage reportStage = new Stage();
            reportStage.setTitle("Detailed Exam Report");
            
            VBox root = new VBox(20);
            root.setStyle("-fx-padding: 30; -fx-background-color: white;");
            
            ScrollPane scrollPane = new ScrollPane();
            VBox content = new VBox(15);
            
            // Add detailed questions
            for (Map<String, Object> question : questionReviewData) {
                VBox questionBox = new VBox(10);
                questionBox.setStyle("-fx-padding: 15; -fx-background-color: #f8f9fa; -fx-border-radius: 5;");
                
                Label lblQuestion = new Label("Q" + question.get("questionNo") + ": " + question.get("questionText"));
                lblQuestion.setStyle("-fx-font-weight: bold; -fx-wrap-text: true;");
                lblQuestion.setWrapText(true);
                
                Label lblStatus = new Label("Status: " + question.get("status"));
                lblStatus.setStyle("-fx-font-weight: bold;");
                
                Label lblYourAnswer = new Label("Your Answer: " + question.get("yourAnswer"));
                Label lblCorrectAnswer = new Label("Correct Answer: " + question.get("correctAnswer"));
                Label lblMarks = new Label("Marks: " + question.get("earned") + "/" + question.get("marks"));
                
                questionBox.getChildren().addAll(lblQuestion, lblStatus, lblYourAnswer, lblCorrectAnswer, lblMarks);
                content.getChildren().add(questionBox);
            }
            
            scrollPane.setContent(content);
            scrollPane.setFitToWidth(true);
            
            Button btnClose = new Button("Close");
            btnClose.setOnAction(e -> reportStage.close());
            btnClose.setStyle("-fx-background-color: #3498db; -fx-text-fill: white;");
            
            root.getChildren().addAll(
                new Label("Detailed Question Review"),
                scrollPane,
                btnClose
            );
            
            Scene scene = new Scene(root, 800, 600);
            reportStage.setScene(scene);
            reportStage.show();
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @FXML
    private void handlePrintResult() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Print Result");
        alert.setHeaderText(null);
        alert.setContentText("Print feature will be implemented soon!\nYour result has been saved to the database.");
        alert.showAndWait();
    }
}