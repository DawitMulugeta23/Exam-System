package com.elearning;

import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.net.URL;
import java.util.ResourceBundle;

public class AnswerReviewController implements Initializable {
    
    @FXML private Label lblExamTitle;
    @FXML private Label lblTotalScore;
    @FXML private Label lblPercentage;
    @FXML private Label lblStatus;
    @FXML private VBox questionsContainer;
    @FXML private Button btnClose;
    
    private int resultId;
    private List<QuestionReview> questionReviews = new ArrayList<>();
    
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        btnClose.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-weight: bold;");
    }
    
    public void setResultData(int resultId) {
        this.resultId = resultId;
        loadAnswerReview();
    }
    
    private void loadAnswerReview() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            String resultSql = """
                SELECT 
                    r.score, r.percentage, r.status, r.exam_id, e.exam_title,
                    e.total_marks, e.passing_marks
                FROM results r
                JOIN exams e ON r.exam_id = e.exam_id
                WHERE r.result_id = ?
                """;
            
            PreparedStatement pstmt = conn.prepareStatement(resultSql);
            pstmt.setInt(1, resultId);
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                String examTitle = rs.getString("exam_title");
                double score = rs.getDouble("score");
                double percentage = rs.getDouble("percentage");
                String status = rs.getString("status");
                int totalMarks = rs.getInt("total_marks");
                int examId = rs.getInt("exam_id");
                
                // Update UI
                lblExamTitle.setText("Answer Review: " + examTitle);
                lblTotalScore.setText(String.format("%.1f / %d", score, totalMarks));
                lblPercentage.setText(String.format("%.1f%%", percentage));
                lblStatus.setText(status);
                
                if ("Pass".equals(status)) {
                    lblStatus.setTextFill(Color.GREEN);
                } else {
                    lblStatus.setTextFill(Color.RED);
                }
                
                // Load question-by-question review
                loadQuestionReviews(conn, examId);
                
                // Display questions
                displayQuestionReviews();
            }
            
            conn.close();
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load answer review: " + e.getMessage());
        }
    }
    
    private void loadQuestionReviews(Connection conn, int examId) throws SQLException {
        questionReviews.clear();
        
        String sql = """
            SELECT 
                q.question_id, q.question_text, q.option_a, q.option_b, 
                q.option_c, q.option_d, q.correct_answer, q.marks,
                sa.selected_answer, sa.is_correct
            FROM questions q
            LEFT JOIN student_answers sa ON q.question_id = sa.question_id 
                AND sa.result_id = ?
            WHERE q.exam_id = ?
            ORDER BY q.question_id
            """;
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, resultId);
        pstmt.setInt(2, examId);
        ResultSet rs = pstmt.executeQuery();
        
        while (rs.next()) {
            QuestionReview review = new QuestionReview();
            review.setQuestionId(rs.getInt("question_id"));
            review.setQuestionText(rs.getString("question_text"));
            review.setOptionA(rs.getString("option_a"));
            review.setOptionB(rs.getString("option_b"));
            review.setOptionC(rs.getString("option_c"));
            review.setOptionD(rs.getString("option_d"));
            review.setCorrectAnswer(rs.getString("correct_answer").charAt(0));
            review.setMarks(rs.getInt("marks"));
            
            String selectedAnswer = rs.getString("selected_answer");
            if (selectedAnswer != null && !selectedAnswer.isEmpty()) {
                review.setSelectedAnswer(selectedAnswer.charAt(0));
            }
            
            review.setCorrect(rs.getBoolean("is_correct"));
            
            questionReviews.add(review);
        }
        
        pstmt.close();
    }
    
    private void displayQuestionReviews() {
        questionsContainer.getChildren().clear();
        
        for (int i = 0; i < questionReviews.size(); i++) {
            QuestionReview review = questionReviews.get(i);
            
            VBox questionBox = new VBox(10);
            questionBox.setStyle("-fx-padding: 15; -fx-background-color: white; " +
                               "-fx-border-color: #ddd; -fx-border-radius: 8; " +
                               "-fx-background-radius: 8; -fx-margin: 10 0;");
            questionBox.setPrefWidth(800);
            
            HBox headerBox = new HBox(10);
            headerBox.setAlignment(Pos.CENTER_LEFT);
            
            Label lblNumber = new Label("Q" + (i + 1) + ":");
            lblNumber.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-min-width: 50;");
            
            Label lblMarks = new Label("(" + review.getMarks() + " marks)");
            lblMarks.setStyle("-fx-font-size: 12px; -fx-text-fill: #666;");
            
            Label lblStatus = new Label();
            if (review.getSelectedAnswer() == null || review.getSelectedAnswer() == ' ') {
                lblStatus.setText("Skipped");
                lblStatus.setStyle("-fx-text-fill: #f39c12; -fx-font-weight: bold; -fx-padding: 2 8; " +
                                 "-fx-background-color: #fff8e1; -fx-background-radius: 4;");
            } else if (review.isCorrect()) {
                lblStatus.setText("Correct ✓");
                lblStatus.setStyle("-fx-text-fill: #27ae60; -fx-font-weight: bold; -fx-padding: 2 8; " +
                                 "-fx-background-color: #e8f5e9; -fx-background-radius: 4;");
            } else {
                lblStatus.setText("Incorrect ✗");
                lblStatus.setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold; -fx-padding: 2 8; " +
                                 "-fx-background-color: #ffebee; -fx-background-radius: 4;");
            }
            
            headerBox.getChildren().addAll(lblNumber, lblMarks, lblStatus);
            
            // Question text
            Label lblQuestion = new Label(review.getQuestionText());
            lblQuestion.setStyle("-fx-font-size: 14px; -fx-wrap-text: true;");
            lblQuestion.setPrefWidth(750);
            
            VBox optionsBox = new VBox(5);
            optionsBox.setPadding(new Insets(10, 0, 0, 20));
            
            createOptionLabel(optionsBox, "A", review.getOptionA(), review, 'A');
            createOptionLabel(optionsBox, "B", review.getOptionB(), review, 'B');
            createOptionLabel(optionsBox, "C", review.getOptionC(), review, 'C');
            createOptionLabel(optionsBox, "D", review.getOptionD(), review, 'D');
            
            HBox explanationBox = new HBox(10);
            explanationBox.setPadding(new Insets(10, 0, 0, 0));
            
            Label lblExplanationTitle = new Label("Explanation:");
            lblExplanationTitle.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            Label lblExplanation = new Label();
            if (review.getSelectedAnswer() == null || review.getSelectedAnswer() == ' ') {
                lblExplanation.setText("You skipped this question. Correct answer: " + 
                                    review.getCorrectAnswer());
                lblExplanation.setStyle("-fx-text-fill: #f39c12;");
            } else if (review.isCorrect()) {
                lblExplanation.setText("Correct! You selected the right answer.");
                lblExplanation.setStyle("-fx-text-fill: #27ae60;");
            } else {
                lblExplanation.setText("Your answer: " + review.getSelectedAnswer() + 
                                    " | Correct answer: " + review.getCorrectAnswer());
                lblExplanation.setStyle("-fx-text-fill: #e74c3c;");
            }
            
            explanationBox.getChildren().addAll(lblExplanationTitle, lblExplanation);
            
            questionBox.getChildren().addAll(headerBox, lblQuestion, optionsBox, explanationBox);
            
            questionsContainer.getChildren().add(questionBox);
        }
        
        addSummarySection();
    }
    
    private void createOptionLabel(VBox container, String optionLetter, String optionText, 
                                  QuestionReview review, char optionChar) {
        HBox optionBox = new HBox(10);
        optionBox.setAlignment(Pos.CENTER_LEFT);
        
        Label lblOptionLetter = new Label(optionLetter + ".");
        lblOptionLetter.setStyle("-fx-font-weight: bold; -fx-min-width: 20;");
        
        Label lblOptionText = new Label(optionText);
        lblOptionText.setStyle("-fx-font-size: 13px; -fx-wrap-text: true;");
        lblOptionText.setPrefWidth(700);
        
        if (optionChar == review.getCorrectAnswer()) {
            optionBox.setStyle("-fx-background-color: #e8f5e9; -fx-padding: 5; -fx-background-radius: 4;");
            lblOptionText.setStyle("-fx-font-weight: bold; -fx-text-fill: #27ae60; -fx-wrap-text: true;");
        } else if (review.getSelectedAnswer() != null && optionChar == review.getSelectedAnswer() && !review.isCorrect()) {
            
            optionBox.setStyle("-fx-background-color: #ffebee; -fx-padding: 5; -fx-background-radius: 4;");
            lblOptionText.setStyle("-fx-font-weight: bold; -fx-text-fill: #e74c3c; -fx-wrap-text: true;");
        }
        
        optionBox.getChildren().addAll(lblOptionLetter, lblOptionText);
        container.getChildren().add(optionBox);
    }
    
    private void addSummarySection() {
        VBox summaryBox = new VBox(15);
        summaryBox.setStyle("-fx-padding: 20; -fx-background-color: #f8f9fa; " +
                          "-fx-border-color: #3498db; -fx-border-width: 2; " +
                          "-fx-border-radius: 8; -fx-background-radius: 8;");
        
        Label lblSummaryTitle = new Label("📊 Performance Summary");
        lblSummaryTitle.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        
        int total = questionReviews.size();
        int correct = 0;
        int wrong = 0;
        int skipped = 0;
        
        for (QuestionReview review : questionReviews) {
            if (review.getSelectedAnswer() == null || review.getSelectedAnswer() == ' ') {
                skipped++;
            } else if (review.isCorrect()) {
                correct++;
            } else {
                wrong++;
            }
        }
        
        double accuracy = (correct + wrong) > 0 ? (double) correct / (correct + wrong) * 100 : 0;
        
        GridPane statsGrid = new GridPane();
        statsGrid.setHgap(20);
        statsGrid.setVgap(10);
        
        statsGrid.add(createStatLabel("Total Questions:"), 0, 0);
        statsGrid.add(createStatValue(String.valueOf(total)), 1, 0);
        
        statsGrid.add(createStatLabel("Correct Answers:"), 0, 1);
        statsGrid.add(createStatValue(String.valueOf(correct), "#27ae60"), 1, 1);
        
        statsGrid.add(createStatLabel("Wrong Answers:"), 0, 2);
        statsGrid.add(createStatValue(String.valueOf(wrong), "#e74c3c"), 1, 2);
        
        statsGrid.add(createStatLabel("Skipped:"), 0, 3);
        statsGrid.add(createStatValue(String.valueOf(skipped), "#f39c12"), 1, 3);
        
        statsGrid.add(createStatLabel("Accuracy:"), 0, 4);
        statsGrid.add(createStatValue(String.format("%.1f%%", accuracy)), 1, 4);
        
        Label lblRecommendations = new Label();
        lblRecommendations.setStyle("-fx-font-size: 13px; -fx-wrap-text: true;");
        
        if (accuracy >= 80) {
            lblRecommendations.setText("🎯 Excellent performance! Keep up the good work.");
        } else if (accuracy >= 60) {
            lblRecommendations.setText("📚 Good effort! Review your incorrect answers to improve.");
        } else {
            lblRecommendations.setText("📖 Focus on understanding concepts. Review all questions carefully.");
        }
        
        summaryBox.getChildren().addAll(lblSummaryTitle, statsGrid, lblRecommendations);
        questionsContainer.getChildren().add(summaryBox);
    }
    
    private Label createStatLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        return label;
    }
    
    private Label createStatValue(String text) {
        return createStatValue(text, "#2c3e50");
    }
    
    private Label createStatValue(String text, String color) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold; -fx-text-fill: " + color + ";");
        return label;
    }
    
    
    @FXML
    private void handleClose() {
        Stage stage = (Stage) btnClose.getScene().getWindow();
        stage.close();
    }
    
    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    
    private class QuestionReview {
        private int questionId;
        private String questionText;
        private String optionA;
        private String optionB;
        private String optionC;
        private String optionD;
        private char correctAnswer;
        private Character selectedAnswer;
        private boolean isCorrect;
        private int marks;
        
        public int getQuestionId() { return questionId; }
        public void setQuestionId(int questionId) { this.questionId = questionId; }
        
        public String getQuestionText() { return questionText; }
        public void setQuestionText(String questionText) { this.questionText = questionText; }
        
        public String getOptionA() { return optionA; }
        public void setOptionA(String optionA) { this.optionA = optionA; }
        
        public String getOptionB() { return optionB; }
        public void setOptionB(String optionB) { this.optionB = optionB; }
        
        public String getOptionC() { return optionC; }
        public void setOptionC(String optionC) { this.optionC = optionC; }
        
        public String getOptionD() { return optionD; }
        public void setOptionD(String optionD) { this.optionD = optionD; }
        
        public char getCorrectAnswer() { return correctAnswer; }
        public void setCorrectAnswer(char correctAnswer) { this.correctAnswer = correctAnswer; }
        
        public Character getSelectedAnswer() { return selectedAnswer; }
        public void setSelectedAnswer(Character selectedAnswer) { this.selectedAnswer = selectedAnswer; }
        
        public boolean isCorrect() { return isCorrect; }
        public void setCorrect(boolean correct) { isCorrect = correct; }
        
        public int getMarks() { return marks; }
        public void setMarks(int marks) { this.marks = marks; }
    }
}