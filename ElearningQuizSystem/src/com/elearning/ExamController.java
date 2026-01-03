package com.elearning;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import java.sql.*;
import java.util.*;

public class ExamController {
    
    @FXML private Label lblExamTitle;
    @FXML private Label lblTimer;
    @FXML private Label lblQuestionCount;
    @FXML private ProgressBar progressBar;
    @FXML private VBox questionsContainer;
    @FXML private Button btnPrevious;
    @FXML private Button btnNext;
    @FXML private Button btnMarkForReview;
    @FXML private Button btnSubmitExam;
    
    private Exam currentExam;
    private int currentResultId;
    private List<Question> questions = new ArrayList<>();
    private Map<Integer, Character> studentAnswers = new HashMap<>();
    private Set<Integer> markedForReview = new HashSet<>();
    private int currentQuestionIndex = 0;
    private Timeline timerTimeline;
    private long remainingSeconds;
    private long examStartTime;
    
    public void setExamData(Exam exam, int resultId) {
        this.currentExam = exam;
        this.currentResultId = resultId;
        this.examStartTime = System.currentTimeMillis();
        
        initializeExam();
    }
    
    private void initializeExam() {
        lblExamTitle.setText("Exam: " + currentExam.getExamTitle());
        remainingSeconds = currentExam.getDurationMinutes() * 60L;
        
        loadQuestions();
        displayCurrentQuestion();
        startTimer();
        updateProgress();
    }
    
    private void loadQuestions() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT * FROM questions WHERE exam_id = ? ORDER BY question_id";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, currentExam.getExamId());
            
            ResultSet rs = pstmt.executeQuery();
            questions.clear();
            
            while (rs.next()) {
                Question question = new Question();
                question.setQuestionId(rs.getInt("question_id"));
                question.setQuestionText(rs.getString("question_text"));
                question.setOptionA(rs.getString("option_a"));
                question.setOptionB(rs.getString("option_b"));
                question.setOptionC(rs.getString("option_c"));
                question.setOptionD(rs.getString("option_d"));
                question.setMarks(rs.getInt("marks"));
                
                questions.add(question);
            }
            
            lblQuestionCount.setText("Question " + (currentQuestionIndex + 1) + " of " + questions.size());
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void displayCurrentQuestion() {
        questionsContainer.getChildren().clear();
        
        if (currentQuestionIndex < questions.size()) {
            Question question = questions.get(currentQuestionIndex);
            
            VBox questionBox = new VBox(15);
            questionBox.setStyle("-fx-padding: 20; -fx-background-color: white; -fx-background-radius: 10;");
            
            Label lblQuestion = new Label("Q" + (currentQuestionIndex + 1) + ": " + question.getQuestionText());
            lblQuestion.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-wrap-text: true;");
            lblQuestion.setWrapText(true);
            
            ToggleGroup optionsGroup = new ToggleGroup();
            
            RadioButton rbOptionA = createRadioButton("A", question.getOptionA(), optionsGroup);
            RadioButton rbOptionB = createRadioButton("B", question.getOptionB(), optionsGroup);
            RadioButton rbOptionC = createRadioButton("C", question.getOptionC(), optionsGroup);
            RadioButton rbOptionD = createRadioButton("D", question.getOptionD(), optionsGroup);
            
            // Set previous answer if exists
            Character previousAnswer = studentAnswers.get(question.getQuestionId());
            if (previousAnswer != null) {
                switch (previousAnswer) {
                    case 'A': rbOptionA.setSelected(true); break;
                    case 'B': rbOptionB.setSelected(true); break;
                    case 'C': rbOptionC.setSelected(true); break;
                    case 'D': rbOptionD.setSelected(true); break;
                }
            }
            
            // Add change listener
            optionsGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
                if (newToggle != null) {
                    RadioButton selected = (RadioButton) newToggle;
                    char answer = selected.getText().charAt(0);
                    studentAnswers.put(question.getQuestionId(), answer);
                    updateProgress();
                }
            });
            
            questionBox.getChildren().addAll(
                lblQuestion, rbOptionA, rbOptionB, rbOptionC, rbOptionD
            );
            
            questionsContainer.getChildren().add(questionBox);
            
            // Update button states
            btnPrevious.setDisable(currentQuestionIndex == 0);
            btnNext.setDisable(currentQuestionIndex == questions.size() - 1);
            
            // Update mark for review button
            btnMarkForReview.setText(markedForReview.contains(question.getQuestionId()) ? 
                "Unmark Review" : "Mark for Review");
            
            btnMarkForReview.setStyle(markedForReview.contains(question.getQuestionId()) ? 
                "-fx-background-color: #f39c12; -fx-text-fill: white;" :
                "-fx-background-color: #3498db; -fx-text-fill: white;");
        }
    }
    
    private RadioButton createRadioButton(String option, String text, ToggleGroup group) {
        RadioButton rb = new RadioButton(option + ". " + text);
        rb.setToggleGroup(group);
        rb.setStyle("-fx-font-size: 14px; -fx-padding: 5 0;");
        rb.setWrapText(true);
        return rb;
    }
    
    private void startTimer() {
        timerTimeline = new Timeline(
            new KeyFrame(Duration.seconds(1), event -> updateTimer())
        );
        timerTimeline.setCycleCount(Timeline.INDEFINITE);
        timerTimeline.play();
    }
    
    private void updateTimer() {
        if (remainingSeconds > 0) {
            remainingSeconds--;
            
            long hours = remainingSeconds / 3600;
            long minutes = (remainingSeconds % 3600) / 60;
            long seconds = remainingSeconds % 60;
            
            lblTimer.setText(String.format("%02d:%02d:%02d", hours, minutes, seconds));
            
            // Change color based on remaining time
            if (remainingSeconds <= 300) { // 5 minutes
                lblTimer.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 24px; -fx-font-weight: bold;");
            } else if (remainingSeconds <= 600) { // 10 minutes
                lblTimer.setStyle("-fx-text-fill: #f39c12; -fx-font-size: 24px; -fx-font-weight: bold;");
            }
            
        } else {
            // Time's up - auto submit
            timerTimeline.stop();
            autoSubmitExam();
        }
    }
    
    private void updateProgress() {
        int answered = (int) studentAnswers.values().stream()
            .filter(answer -> answer != null && answer != ' ')
            .count();
        
        double progress = (double) answered / questions.size();
        progressBar.setProgress(progress);
        
        // Update progress bar color
        if (progress < 0.3) {
            progressBar.setStyle("-fx-accent: #e74c3c;");
        } else if (progress < 0.7) {
            progressBar.setStyle("-fx-accent: #f39c12;");
        } else {
            progressBar.setStyle("-fx-accent: #2ecc71;");
        }
    }
    
    @FXML
    private void handlePreviousQuestion() {
        if (currentQuestionIndex > 0) {
            currentQuestionIndex--;
            displayCurrentQuestion();
        }
    }
    
    @FXML
    private void handleNextQuestion() {
        if (currentQuestionIndex < questions.size() - 1) {
            currentQuestionIndex++;
            displayCurrentQuestion();
        }
    }
    
    @FXML
    private void handleMarkForReview() {
        if (currentQuestionIndex < questions.size()) {
            Question question = questions.get(currentQuestionIndex);
            
            if (markedForReview.contains(question.getQuestionId())) {
                markedForReview.remove(question.getQuestionId());
                btnMarkForReview.setText("Mark for Review");
                btnMarkForReview.setStyle("-fx-background-color: #3498db; -fx-text-fill: white;");
            } else {
                markedForReview.add(question.getQuestionId());
                btnMarkForReview.setText("Unmark Review");
                btnMarkForReview.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white;");
            }
        }
    }
    
    @FXML
    private void handleSubmitExam() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Submit Exam");
        alert.setHeaderText("Confirm Submission");
        alert.setContentText("Are you sure you want to submit the exam?\nYou cannot change answers after submission.");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            submitExam();
        }
    }
    
    private void autoSubmitExam() {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Time's Up!");
        alert.setHeaderText("Exam Time Completed");
        alert.setContentText("Your exam has been automatically submitted.");
        alert.showAndWait();
        
        submitExam();
    }
    
    private void submitExam() {
        if (timerTimeline != null) {
            timerTimeline.stop();
        }
        
        // Calculate time taken
        long timeTakenSeconds = (System.currentTimeMillis() - examStartTime) / 1000;
        
        // Evaluate exam
        evaluateExam(timeTakenSeconds);
        
        // Unlock window
        Stage stage = (Stage) btnSubmitExam.getScene().getWindow();
        BrowserLock.unlockExamWindow(stage);
        
        // Show results
        showResults();
    }
    
    private void evaluateExam(long timeTakenSeconds) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            double totalScore = 0;
            int correctAnswers = 0;
            int wrongAnswers = 0;
            int skippedQuestions = 0;
            
            // Get correct answers and evaluate
            for (Question question : questions) {
                String questionSql = "SELECT correct_answer, marks FROM questions WHERE question_id = ?";
                PreparedStatement pstmt = conn.prepareStatement(questionSql);
                pstmt.setInt(1, question.getQuestionId());
                ResultSet rs = pstmt.executeQuery();
                
                if (rs.next()) {
                    char correctAnswer = rs.getString("correct_answer").charAt(0);
                    int marks = rs.getInt("marks");
                    
                    Character studentAnswer = studentAnswers.get(question.getQuestionId());
                    
                    if (studentAnswer == null) {
                        // Skipped question
                        storeStudentAnswer(question.getQuestionId(), ' ', false);
                        skippedQuestions++;
                    } else if (studentAnswer == correctAnswer) {
                        // Correct answer
                        totalScore += marks;
                        storeStudentAnswer(question.getQuestionId(), studentAnswer, true);
                        correctAnswers++;
                    } else {
                        // Wrong answer
                        storeStudentAnswer(question.getQuestionId(), studentAnswer, false);
                        wrongAnswers++;
                    }
                }
            }
            
            // Calculate percentage
            double percentage = (totalScore / currentExam.getTotalMarks()) * 100;
            String status = percentage >= ((double) currentExam.getPassingMarks() / currentExam.getTotalMarks() * 100) ? 
                           "Pass" : "Fail";
            
            // Update result
            String updateSql = "UPDATE results SET score = ?, percentage = ?, status = ?, " +
                             "end_time = NOW(), time_taken_seconds = ? WHERE result_id = ?";
            
            PreparedStatement updateStmt = conn.prepareStatement(updateSql);
            updateStmt.setDouble(1, totalScore);
            updateStmt.setDouble(2, percentage);
            updateStmt.setString(3, status);
            updateStmt.setLong(4, timeTakenSeconds);
            updateStmt.setInt(5, currentResultId);
            
            updateStmt.executeUpdate();
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void storeStudentAnswer(int questionId, char answer, boolean isCorrect) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "INSERT INTO student_answers (result_id, question_id, selected_answer, is_correct) " +
                        "VALUES (?, ?, ?, ?)";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, currentResultId);
            pstmt.setInt(2, questionId);
            pstmt.setString(3, answer == ' ' ? null : String.valueOf(answer));
            pstmt.setBoolean(4, isCorrect);
            
            pstmt.executeUpdate();
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void showResults() {
        try {
            // Pass result ID to results controller
            SessionManager.getInstance().setSessionData("currentResultId", currentResultId);
            
            // Load results screen
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/Results.fxml"));
            Parent root = loader.load();
            
            ResultsController controller = loader.getController();
            controller.setResultData(currentResultId);
            
            Stage stage = (Stage) btnSubmitExam.getScene().getWindow();
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle("Exam Results");
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}