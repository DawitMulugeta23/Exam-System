package com.elearning;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;
import java.sql.*;
import java.util.*;
import java.util.stream.Collectors;
import java.net.URL;
import javafx.scene.layout.HBox;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;

public class ExamController implements Initializable {
    
	private boolean wasFullScreen = false;
    @FXML private Label lblExamTitle;
    @FXML private Label lblTimer;
    @FXML private Label lblQuestionCount;
    @FXML private ProgressBar progressBar;
    @FXML private VBox questionsContainer;
    @FXML private Button btnPrevious;
    @FXML private Button btnNext;
    @FXML private Button btnMarkForReview;
    @FXML private Button btnSubmitExam;
    private int tabSwitchCount = 0;
    private boolean warningShown = false;
    private int screenCaptureAttempts = 0;
    private boolean examCompleted = false;
    
    private Exam currentExam;
    private int currentResultId;
    private List<Question> questions = new ArrayList<>();
    private Map<Integer, Character> studentAnswers = new HashMap<>();
    private Set<Integer> markedForReview = new HashSet<>();
    private int currentQuestionIndex = 0;
    private Timeline timerTimeline;
    private long remainingSeconds;
    private long examStartTime;
    private Stage primaryStage;
    private Scene examScene;
    
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // Setup button styles
        setupButtonStyles();
        
        // Setup button actions (optional - can also be set in FXML)
        btnPrevious.setOnAction(e -> handlePreviousQuestion());
        btnNext.setOnAction(e -> handleNextQuestion());
        btnMarkForReview.setOnAction(e -> handleMarkForReview());
        btnSubmitExam.setOnAction(e -> handleSubmitExam());
    }
    
    
    private void setupButtonStyles() {
        btnPrevious.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold;");
        btnNext.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold;");
        btnMarkForReview.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold;");
        btnSubmitExam.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-weight: bold;");
    }
    
    private void setupFullScreen(Stage stage) {
        wasFullScreen = stage.isFullScreen();
        stage.setFullScreen(true);
        stage.setFullScreenExitHint("⚠️ EXAM IN PROGRESS ⚠️\nDo not switch tabs or windows");
        stage.setFullScreenExitKeyCombination(KeyCombination.NO_MATCH);
       
        stage.fullScreenProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal && remainingSeconds > 0 && !examCompleted) {
                tabSwitchCount++;
                
                if (tabSwitchCount >= 3) {
                    Platform.runLater(() -> {
                        logExamActivity("Tab Switch Violation - Auto Submit");
                        Alert warningAlert = new Alert(Alert.AlertType.ERROR);
                        warningAlert.setTitle("Exam Terminated");
                        warningAlert.setHeaderText("⚠️ EXAM VIOLATION DETECTED");
                        warningAlert.setContentText("Multiple attempts to switch away from exam detected.\n\n" +
                                                  "For academic integrity:\n" +
                                                  "• Exam has been auto-submitted\n" +
                                                  "• Your attempt has been logged\n" +
                                                  "• Instructor has been notified");
                        warningAlert.showAndWait();
                        forceSubmitForViolation();
                    });
                } else if (tabSwitchCount == 1) {
                    Platform.runLater(() -> {
                        logExamActivity("First Tab Switch Warning");
                        Alert warningAlert = new Alert(Alert.AlertType.WARNING);
                        warningAlert.setTitle("Warning - Tab Switch Detected");
                        warningAlert.setHeaderText("⚠️ WARNING: Do Not Switch Tabs");
                        warningAlert.setContentText("Switching away from exam is prohibited.\n\n" +
                                                  "Violation Record: " + tabSwitchCount + "/3\n" +
                                                  "Next violation will auto-submit your exam.");
                        warningAlert.showAndWait();
                        stage.setFullScreen(true);
                    });
                } else if (tabSwitchCount == 2) {
                    Platform.runLater(() -> {
                        logExamActivity("Second Tab Switch Warning");
                        Alert warningAlert = new Alert(Alert.AlertType.WARNING);
                        warningAlert.setTitle("Final Warning");
                        warningAlert.setHeaderText("⚠️ FINAL WARNING");
                        warningAlert.setContentText("Second tab switch detected!\n\n" +
                                                  "Violation Record: " + tabSwitchCount + "/3\n" +
                                                  "Next switch will auto-submit your exam.");
                        warningAlert.showAndWait();
                        stage.setFullScreen(true);
                    });
                }
            }
        });
    }
    
    private void logExamActivity(String activity) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "INSERT INTO exam_logs (result_id, activity, timestamp) VALUES (?, ?, NOW())";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, currentResultId);
            pstmt.setString(2, activity);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Failed to log activity: " + e.getMessage());
        }
    }
    
    private void forceSubmitForViolation() {
        try {
            examCompleted = true;
            
            if (timerTimeline != null) {
                timerTimeline.stop();
            }
            
            if (primaryStage != null) {
                primaryStage.setFullScreen(false);
            }
            
            // Calculate time taken
            long timeTakenSeconds = (System.currentTimeMillis() - examStartTime) / 1000;
            
            // Update database with violation status
            Connection conn = DatabaseConnection.getConnection();
            String updateSql = "UPDATE results SET status = 'Violation', end_time = NOW(), " +
                             "time_taken_seconds = ?, notes = 'Auto-submitted due to tab switching' " +
                             "WHERE result_id = ?";
            PreparedStatement updateStmt = conn.prepareStatement(updateSql);
            updateStmt.setLong(1, timeTakenSeconds);
            updateStmt.setInt(2, currentResultId);
            updateStmt.executeUpdate();
            
            // Show violation screen
            showViolationScreen();
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to process violation: " + e.getMessage());
        }
    }

    private void showViolationScreen() {
        try {
            Stage violationStage = new Stage();
            violationStage.initModality(Modality.APPLICATION_MODAL);
            violationStage.setTitle("Exam Violation");
            violationStage.setResizable(false);
            
            VBox vbox = new VBox(20);
            vbox.setPadding(new Insets(30));
            vbox.setAlignment(Pos.CENTER);
            vbox.setStyle("-fx-background-color: #2c3e50;");
            
            Label title = new Label("⛔ EXAM VIOLATION DETECTED");
            title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #e74c3c;");
            
            Label message = new Label("Your exam has been terminated due to multiple tab switches.\n\n" +
                                     "Violation Details:\n" +
                                     "• Attempted tab switches: " + tabSwitchCount + "\n" +
                                     "• Time of violation: " + java.time.LocalTime.now() + "\n" +
                                     "• Exam: " + currentExam.getExamTitle() + "\n\n" +
                                     "⚠️ This incident has been logged and reported.");
            message.setStyle("-fx-font-size: 14px; -fx-text-fill: white;");
            message.setWrapText(true);
            message.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
            
            Button btnClose = new Button("Close");
            btnClose.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-weight: bold;");
            btnClose.setOnAction(e -> {
                violationStage.close();
                returnToDashboard();
            });
            
            vbox.getChildren().addAll(title, message, btnClose);
            
            Scene scene = new Scene(vbox, 600, 400);
            violationStage.setScene(scene);
            violationStage.showAndWait();
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void returnToDashboard() {
        try {
            if (primaryStage != null) {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("StudentDashboard.fxml"));
                Parent root = loader.load();
                Scene scene = new Scene(root);
                primaryStage.setScene(scene);
                primaryStage.setTitle("Student Dashboard");
                primaryStage.centerOnScreen();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void setupScreenCaptureDetection() {
        primaryStage.getScene().setOnKeyPressed(event -> {
            // Detect Print Screen key
            if (event.getCode() == KeyCode.PRINTSCREEN) {
                screenCaptureAttempts++;
                logExamActivity("Print Screen Attempt: " + screenCaptureAttempts);
                
                if (screenCaptureAttempts >= 2) {
                    Platform.runLater(() -> {
                        Alert alert = new Alert(Alert.AlertType.WARNING);
                        alert.setTitle("Screen Capture Detected");
                        alert.setHeaderText("⚠️ Security Alert");
                        alert.setContentText("Screen capture attempt detected!\n" +
                                           "This incident has been logged.\n" +
                                           "Multiple attempts may result in exam termination.");
                        alert.showAndWait();
                    });
                }
            }
            
            // Detect common screenshot shortcuts
            boolean ctrlPressed = event.isControlDown() || event.isMetaDown();
            if (ctrlPressed && (event.getCode() == KeyCode.S || event.getCode() == KeyCode.P)) {
                logExamActivity("Possible Screenshot Shortcut: " + event.getCode());
            }
        });
    }
    
    public void setExamData(Exam exam, int resultId, Stage stage) {
        this.currentExam = exam;
        this.currentResultId = resultId;
        this.examStartTime = System.currentTimeMillis();
        this.primaryStage = stage;
        this.examScene = stage.getScene();
        
        setupFullScreen(stage); // Pass stage directly
        setupScreenCaptureDetection();
        initializeExam();
    }
    
    private void initializeExam() {
        lblExamTitle.setText("Exam: " + currentExam.getExamTitle());
        remainingSeconds = currentExam.getDurationMinutes() * 60L;
        
       
        questions.clear();
        studentAnswers.clear();
        markedForReview.clear();
        currentQuestionIndex = 0;
        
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
                question.setExamId(rs.getInt("exam_id"));
                question.setQuestionText(rs.getString("question_text"));
                question.setOptionA(rs.getString("option_a"));
                question.setOptionB(rs.getString("option_b"));
                question.setOptionC(rs.getString("option_c"));
                question.setOptionD(rs.getString("option_d"));
                question.setCorrectAnswer(rs.getString("correct_answer").charAt(0));
                question.setMarks(rs.getInt("marks"));
                
                questions.add(question);
            }
            
            Platform.runLater(() -> {
                updateNavigationButtons();
                
                if (questions.isEmpty()) {
                    showAlert("No Questions", "No questions found for this exam.");
                }
            });
            
        } catch (SQLException e) {
            e.printStackTrace();
            Platform.runLater(() -> {
                showAlert("Error", "Failed to load questions: " + e.getMessage());
            });
        }
    }
    
    private void displayCurrentQuestion() {
        questionsContainer.getChildren().clear();
        
        if (currentQuestionIndex >= 0 && currentQuestionIndex < questions.size()) {
            Question question = questions.get(currentQuestionIndex);
            
            VBox questionBox = new VBox(15);
            questionBox.setStyle("-fx-padding: 20; -fx-background-color: white; -fx-border-color: #ddd; -fx-border-radius: 10; -fx-background-radius: 10;");
            
            // Question number and text
            Label lblQuestion = new Label("Q" + (currentQuestionIndex + 1) + ": " + question.getQuestionText());
            lblQuestion.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
            lblQuestion.setWrapText(true);
            
            // Create options with ToggleGroup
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
            
            questionBox.getChildren().addAll(lblQuestion, rbOptionA, rbOptionB, rbOptionC, rbOptionD);
            questionsContainer.getChildren().add(questionBox);
            
            // Update mark for review button
            updateMarkForReviewButton(question);
            
            updateNavigationButtons();
            
        } else {
            // Show message if no questions
            Label noQuestionsLabel = new Label("No questions available.");
            noQuestionsLabel.setStyle("-fx-font-size: 16px; -fx-text-fill: red;");
            questionsContainer.getChildren().add(noQuestionsLabel);
        }
    }
    
    @FXML
    private void handleBackToDashboard() {
        try {
            // Confirm exit if exam is in progress
            if (remainingSeconds > 0) {
                Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
                confirmAlert.setTitle("Exit Exam");
                confirmAlert.setHeaderText("Are you sure you want to leave the exam?");
                confirmAlert.setContentText("Time remaining: " + formatDuration(remainingSeconds) + 
                                          "\n\n⚠️ Your progress will be lost!" +
                                          "\n\nIf you exit now, you'll need to restart the exam.");
                
                confirmAlert.showAndWait().ifPresent(response -> {
                    if (response == ButtonType.OK) {
                    	logExamActivity("Exam Abandoned by Student");
                        exitToDashboard();
                    }
                });
            } else {
                exitToDashboard();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void exitToDashboard() {
        try {
            
            if (timerTimeline != null) {
                timerTimeline.stop();
            }
            
            if (primaryStage != null) {
                primaryStage.setFullScreen(false);
            }
            
            markExamAsAbandoned();
            
            FXMLLoader loader = new FXMLLoader(getClass().getResource("StudentDashboard.fxml"));
            Parent root = loader.load();
            
            Scene scene = new Scene(root);
            primaryStage.setScene(scene);
            primaryStage.setTitle("Student Dashboard");
            primaryStage.centerOnScreen();
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to return to dashboard: " + e.getMessage());
        }
    }

    private void markExamAsAbandoned() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "UPDATE results SET status = 'Abandoned', end_time = NOW(), " +
                        "time_taken_seconds = ? WHERE result_id = ?";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            long timeTaken = (System.currentTimeMillis() - examStartTime) / 1000;
            pstmt.setLong(1, timeTaken);
            pstmt.setInt(2, currentResultId);
            pstmt.executeUpdate();
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    @FXML
    private void handleDownloadCertificate() {
        if (questions != null && !questions.isEmpty()) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Download Certificate");
            alert.setHeaderText("Exam Still in Progress");
            alert.setContentText("Certificate download is available after exam submission.\n" +
                               "Complete the exam first to generate your certificate.");
            alert.showAndWait();
        } else {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("No Questions");
            alert.setHeaderText("Exam Not Started");
            alert.setContentText("Please start an exam to access certificate download.");
            alert.showAndWait();
        }
    }
    
    private RadioButton createRadioButton(String option, String text, ToggleGroup group) {
        RadioButton rb = new RadioButton(option + ". " + (text != null ? text : ""));
        rb.setToggleGroup(group);
        rb.setStyle("-fx-font-size: 14px; -fx-padding: 8 5;");
        rb.setWrapText(true);
        return rb;
    }
    
    private void updateMarkForReviewButton(Question question) {
        if (markedForReview.contains(question.getQuestionId())) {
            btnMarkForReview.setText("✓ Marked");
            btnMarkForReview.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white; -fx-font-weight: bold;");
        } else {
            btnMarkForReview.setText("Mark for Review");
            btnMarkForReview.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold;");
        }
    }
    
    private void updateNavigationButtons() {
        btnPrevious.setDisable(currentQuestionIndex == 0);
        btnNext.setDisable(currentQuestionIndex >= questions.size() - 1);
        
        if (questions.size() > 0) {
            lblQuestionCount.setText("Question " + (currentQuestionIndex + 1) + " of " + questions.size());
        } else {
            lblQuestionCount.setText("No questions");
        }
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
                lblTimer.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 20px; -fx-font-weight: bold;");
            } else if (remainingSeconds <= 600) { // 10 minutes
                lblTimer.setStyle("-fx-text-fill: #f39c12; -fx-font-size: 20px; -fx-font-weight: bold;");
            } else {
                lblTimer.setStyle("-fx-text-fill: #2c3e50; -fx-font-size: 20px; -fx-font-weight: bold;");
            }
            
        } else {
            // Time's up - auto submit
            timerTimeline.stop();
            autoSubmitExam();
        }
    }
    
    private void saveCurrentAnswer() {
        if (currentQuestionIndex < questions.size()) {
            Question question = questions.get(currentQuestionIndex);
            
            if (!questionsContainer.getChildren().isEmpty()) {
                VBox questionBox = (VBox) questionsContainer.getChildren().get(0);
                for (javafx.scene.Node node : questionBox.getChildren()) {
                    if (node instanceof RadioButton) {
                        RadioButton radioButton = (RadioButton) node;
                        if (radioButton.isSelected()) {
                            char answer = radioButton.getText().charAt(0);
                            studentAnswers.put(question.getQuestionId(), answer);
                            break;
                        }
                    }
                }
            }
        }
    }
    
    private void updateProgress() {
        int answered = (int) studentAnswers.values().stream()
            .filter(answer -> answer != null && answer != ' ')
            .count();
        
        double progress = questions.size() > 0 ? (double) answered / questions.size() : 0;
        progressBar.setProgress(progress);
       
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
        saveCurrentAnswer();
        
        if (currentQuestionIndex > 0) {
            currentQuestionIndex--;
            displayCurrentQuestion();
        }
    }
    
    @FXML
    private void handleNextQuestion() {
        saveCurrentAnswer();
        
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
            } else {
                markedForReview.add(question.getQuestionId());
            }
            
            updateMarkForReviewButton(question);
        }
    }
    
    @FXML
    private void handleSubmitExam() {
        saveCurrentAnswer();
        
        Stage dialogStage = new Stage();
        dialogStage.initModality(Modality.WINDOW_MODAL);
        dialogStage.initOwner(primaryStage);
        dialogStage.setTitle("Submit Exam");
        dialogStage.setResizable(false);
        
        VBox vbox = new VBox(15);
        vbox.setPadding(new Insets(20));
        vbox.setAlignment(Pos.CENTER);
        
        Label message = new Label("Are you sure you want to submit the exam?\nYou cannot change answers after submission.");
        message.setStyle("-fx-font-size: 14px; -fx-text-alignment: center;");
        message.setWrapText(true);
        
        HBox buttonBox = new HBox(15);
        buttonBox.setAlignment(Pos.CENTER);
        
        Button btnYes = new Button("Submit Exam");
        btnYes.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
        btnYes.setPrefWidth(120);
        
        Button btnNo = new Button("Continue Exam");
        btnNo.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-weight: bold;");
        btnNo.setPrefWidth(120);
        
        buttonBox.getChildren().addAll(btnYes, btnNo);
        
        btnYes.setOnAction(e -> {
            dialogStage.close();
            submitExam();
        });
        
        btnNo.setOnAction(e -> {
            dialogStage.close();
          });
        
        vbox.getChildren().addAll(message, buttonBox);
        
        Scene dialogScene = new Scene(vbox, 400, 150);
        dialogStage.setScene(dialogScene);
        
        dialogStage.setX(primaryStage.getX() + primaryStage.getWidth()/2 - 200);
        dialogStage.setY(primaryStage.getY() + primaryStage.getHeight()/2 - 75);
        
        dialogStage.show();
    }
    
    private void autoSubmitExam() {
        Platform.runLater(() -> {
        	logExamActivity("Time Up -Auto Submitted");
            Stage timeUpStage = new Stage();
            timeUpStage.initModality(Modality.WINDOW_MODAL);
            timeUpStage.initOwner(primaryStage);
            timeUpStage.setTitle("Time's Up!");
            timeUpStage.setResizable(false);
            
            VBox vbox = new VBox(15);
            vbox.setPadding(new Insets(20));
            vbox.setAlignment(Pos.CENTER);
            
            Label message = new Label("Exam Time Completed\nYour exam has been automatically submitted.");
            message.setStyle("-fx-font-size: 14px; -fx-text-alignment: center; -fx-font-weight: bold;");
            message.setWrapText(true);
            
            Button btnOk = new Button("OK");
            btnOk.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold;");
            btnOk.setPrefWidth(100);
            btnOk.setOnAction(e -> {
                timeUpStage.close();
                submitExam();
            });
            
            vbox.getChildren().addAll(message, btnOk);
            
            Scene scene = new Scene(vbox, 350, 150);
            timeUpStage.setScene(scene);
            
            
            timeUpStage.setX(primaryStage.getX() + primaryStage.getWidth()/2 - 175);
            timeUpStage.setY(primaryStage.getY() + primaryStage.getHeight()/2 - 75);
            
            timeUpStage.show();
        });
    }
    
    private void submitExam() {
        try {  
        	  examCompleted=true;
        	  logExamActivity("Exam Submitted Normally");
        	  if (primaryStage != null) {
                  primaryStage.setFullScreen(false);
              }
            if (timerTimeline != null) {
                timerTimeline.stop();
            }
            
            long timeTakenSeconds = (System.currentTimeMillis() - examStartTime) / 1000;
            
            int answered = (int) studentAnswers.values().stream()
                .filter(answer -> answer != null && answer != ' ')
                .count();
            
            if (answered < questions.size()) {
                
                Stage confirmStage = new Stage();
                confirmStage.initModality(Modality.WINDOW_MODAL);
                confirmStage.initOwner(primaryStage);
                confirmStage.setTitle("Unanswered Questions");
                confirmStage.setResizable(false);
                
                VBox confirmVBox = new VBox(15);
                confirmVBox.setPadding(new Insets(20));
                confirmVBox.setAlignment(Pos.CENTER);
                
                Label confirmMessage = new Label("You have " + (questions.size() - answered) + 
                                               " unanswered questions.\nDo you want to submit anyway?");
                confirmMessage.setStyle("-fx-font-size: 14px; -fx-text-alignment: center;");
                confirmMessage.setWrapText(true);
                
                HBox confirmButtons = new HBox(15);
                confirmButtons.setAlignment(Pos.CENTER);
                
                Button btnConfirmYes = new Button("Submit Anyway");
                btnConfirmYes.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
                btnConfirmYes.setPrefWidth(120);
                
                Button btnConfirmNo = new Button("Continue Exam");
                btnConfirmNo.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-weight: bold;");
                btnConfirmNo.setPrefWidth(120);
                
                confirmButtons.getChildren().addAll(btnConfirmYes, btnConfirmNo);
                
                confirmVBox.getChildren().addAll(confirmMessage, confirmButtons);
                
                Scene confirmScene = new Scene(confirmVBox, 400, 150);
                confirmStage.setScene(confirmScene);
                
                // Position dialog
                confirmStage.setX(primaryStage.getX() + primaryStage.getWidth()/2 - 200);
                confirmStage.setY(primaryStage.getY() + primaryStage.getHeight()/2 - 75);
                
                // Handle button actions
                final boolean[] shouldSubmit = {false};
                
                btnConfirmYes.setOnAction(e -> {
                    shouldSubmit[0] = true;
                    confirmStage.close();
                });
                
                btnConfirmNo.setOnAction(e -> {
                    shouldSubmit[0] = false;
                    confirmStage.close();
                });
                confirmStage.showAndWait();
                
                if (!shouldSubmit[0]) {
                     startTimer();
                    return;
                }
            }
            ExamEvaluationResult evaluationResult = evaluateExamWithTransaction(timeTakenSeconds);
            
          showEnhancedResults(evaluationResult);
            
        } catch (Exception e) {
        	logExamActivity("Error during submission: "+e.getMessage());
            e.printStackTrace();
            showAlert("Submission Error", "Failed to submit exam: " + e.getMessage());
        }
    }
    
    private ExamEvaluationResult evaluateExamWithTransaction(long timeTakenSeconds) throws SQLException {
        Connection conn = null;
        ExamEvaluationResult evaluationResult = new ExamEvaluationResult();
        
        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false);
            
            double totalScore = 0;
            int correctAnswers = 0;
            int wrongAnswers = 0;
            int skippedQuestions = 0;
            
            for (Question question : questions) {
                String questionSql = "SELECT correct_answer, marks FROM questions WHERE question_id = ?";
                PreparedStatement pstmt = conn.prepareStatement(questionSql);
                pstmt.setInt(1, question.getQuestionId());
                ResultSet rs = pstmt.executeQuery();
                
                if (rs.next()) {
                    char correctAnswer = rs.getString("correct_answer").charAt(0);
                    int marks = rs.getInt("marks");
                    
                    Character studentAnswer = studentAnswers.get(question.getQuestionId());
                    boolean isCorrect = false;
                    
                    if (studentAnswer == null) {
                        skippedQuestions++;
                    } else if (studentAnswer == correctAnswer) {
                        totalScore += marks;
                        correctAnswers++;
                        isCorrect = true;
                    } else {
                       wrongAnswers++;
                    }
                    
                    storeStudentAnswerInTransaction(conn, question.getQuestionId(), studentAnswer, isCorrect);
                }
            }
            
            // Calculate percentage
            double percentage = (totalScore / currentExam.getTotalMarks()) * 100;
            
            // Determine status
            String status = percentage >= ((double) currentExam.getPassingMarks() / currentExam.getTotalMarks() * 100) 
                          ? "Pass" : "Fail";
            
            // Set evaluation result
            evaluationResult.setScore(totalScore);
            evaluationResult.setPercentage(percentage);
            evaluationResult.setStatus(status);
            evaluationResult.setTimeTakenSeconds(timeTakenSeconds);
            evaluationResult.setCorrectAnswers(correctAnswers);
            evaluationResult.setWrongAnswers(wrongAnswers);
            evaluationResult.setSkippedQuestions(skippedQuestions);
            
            // Update main result record
            updateResultRecord(conn, totalScore, percentage, status, timeTakenSeconds);
            
            // Commit transaction
            conn.commit();
            
            return evaluationResult;
            
        } catch (SQLException e) {
            if (conn != null) {
                conn.rollback();
            }
            throw e;
        } finally {
            if (conn != null) {
                conn.setAutoCommit(true);
                conn.close();
            }
        }
        
        
    }
    
    private boolean saveExam(Exam existingExam, String title, String durationStr, 
            String totalMarksStr, String passingMarksStr,
            java.time.LocalDate startDate, java.time.LocalDate endDate,
            boolean published, List<String> departments) {

        
        if (title.isEmpty() || durationStr.isEmpty() || totalMarksStr.isEmpty() || 
            passingMarksStr.isEmpty() || startDate == null || endDate == null) {
            showAlert("Error", "Please fill all fields!");
            return false;
        }
        
        try {
            int duration = Integer.parseInt(durationStr);
            int totalMarks = Integer.parseInt(totalMarksStr);
            int passingMarks = Integer.parseInt(passingMarksStr);
            
            if (duration <= 0 || totalMarks <= 0 || passingMarks <= 0) {
                showAlert("Error", "Values must be positive numbers!");
                return false;
            }
            
            if (passingMarks > totalMarks) {
                showAlert("Error", "Passing marks cannot exceed total marks!");
                return false;
            }

            if (endDate.isBefore(startDate)) {
                showAlert("Error", "End date must be after start date!");
                return false;
            }
            
            Connection conn = DatabaseConnection.getConnection();
            String sql;
            PreparedStatement pstmt;
            String primaryDepartment = "General";
            if (departments != null && !departments.isEmpty()) {
                List<String> validDepts = departments.stream()
                    .filter(dept -> dept != null && !dept.trim().isEmpty())
                    .collect(Collectors.toList());
                
                if (!validDepts.isEmpty()) {
                    primaryDepartment = validDepts.get(0);
                }
            }
            
            if (existingExam == null) {
                sql = "INSERT INTO exams (exam_title, instructor_id, duration_minutes, " +
                      "total_marks, passing_marks, start_date, end_date, is_published, department, created_at) " +
                      "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())";
                pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                pstmt.setString(1, title);
                pstmt.setInt(2, SessionManager.getInstance().getUserId());
                pstmt.setInt(3, duration);
                pstmt.setInt(4, totalMarks);
                pstmt.setInt(5, passingMarks);
                pstmt.setTimestamp(6, Timestamp.valueOf(startDate.atStartOfDay()));
                pstmt.setTimestamp(7, Timestamp.valueOf(endDate.atStartOfDay()));
                pstmt.setBoolean(8, published);
                pstmt.setString(9, primaryDepartment);
            } else {
                sql = "UPDATE exams SET exam_title = ?, duration_minutes = ?, " +
                      "total_marks = ?, passing_marks = ?, start_date = ?, " +
                      "end_date = ?, is_published = ?, department = ? WHERE exam_id = ?";
                pstmt = conn.prepareStatement(sql);
                pstmt.setString(1, title);
                pstmt.setInt(2, duration);
                pstmt.setInt(3, totalMarks);
                pstmt.setInt(4, passingMarks);
                pstmt.setTimestamp(5, Timestamp.valueOf(startDate.atStartOfDay()));
                pstmt.setTimestamp(6, Timestamp.valueOf(endDate.atStartOfDay()));
                pstmt.setBoolean(7, published);
                pstmt.setString(8, primaryDepartment);
                pstmt.setInt(9, existingExam.getExamId());
            }
            
            int rowsAffected = pstmt.executeUpdate();
            
            if (rowsAffected > 0) {
                int examId;
                if (existingExam == null) {
                    ResultSet generatedKeys = pstmt.getGeneratedKeys();
                    if (generatedKeys.next()) {
                        examId = generatedKeys.getInt(1);
                    } else {
                        Statement stmt = conn.createStatement();
                        ResultSet rs = stmt.executeQuery("SELECT LAST_INSERT_ID()");
                        examId = rs.next() ? rs.getInt(1) : -1;
                    }
                } else {
                    examId = existingExam.getExamId();
                }
                if (examId > 0) {
                    String deleteSql = "DELETE FROM exam_departments WHERE exam_id = ?";
                    try (PreparedStatement deleteStmt = conn.prepareStatement(deleteSql)) {
                        deleteStmt.setInt(1, examId);
                        deleteStmt.executeUpdate();
                    }
                    if (departments != null && !departments.isEmpty()) {
                        String deptSql = "INSERT INTO exam_departments (exam_id, department) VALUES (?, ?)";
                        try (PreparedStatement deptStmt = conn.prepareStatement(deptSql)) {
                            for (String dept : departments) {
                                if (dept != null && !dept.trim().isEmpty()) {
                                    deptStmt.setInt(1, examId);
                                    deptStmt.setString(2, dept);
                                    deptStmt.addBatch();
                                }
                            }
                            deptStmt.executeBatch();
                        }
                    }
                }
                
                showAlert("Success", existingExam == null ? 
                    "Exam created successfully!" : "Exam updated successfully!");
                
                return true;
            }
            
        } catch (NumberFormatException e) {
            showAlert("Error", "Please enter valid numbers!");
            e.printStackTrace();
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Database Error", "Failed to save exam: " + e.getMessage());
        }
        
        return false;
    }
    
    private class ExamEvaluationResult {
        private double score;
        private double percentage;
        private String status;
        private int correctAnswers;
        private int wrongAnswers;
        private int skippedQuestions;
        private long timeTakenSeconds;
        
        public double getScore() { return score; }
        public void setScore(double score) { this.score = score; }
        
        public double getPercentage() { return percentage; }
        public void setPercentage(double percentage) { this.percentage = percentage; }
        
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        
        public int getCorrectAnswers() { return correctAnswers; }
        public void setCorrectAnswers(int correctAnswers) { this.correctAnswers = correctAnswers; }
        
        public int getWrongAnswers() { return wrongAnswers; }
        public void setWrongAnswers(int wrongAnswers) { this.wrongAnswers = wrongAnswers; }
        
        public int getSkippedQuestions() { return skippedQuestions; }
        public void setSkippedQuestions(int skippedQuestions) { this.skippedQuestions = skippedQuestions; }
        
        public long getTimeTakenSeconds() { return timeTakenSeconds; }
        public void setTimeTakenSeconds(long timeTakenSeconds) { this.timeTakenSeconds = timeTakenSeconds; }
    }
    
    private void storeStudentAnswerInTransaction(Connection conn, int questionId, Character studentAnswer, boolean isCorrect) throws SQLException {
        String sql = "INSERT INTO student_answers (result_id, question_id, selected_answer, is_correct) " +
                    "VALUES (?, ?, ?, ?)";
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, currentResultId);
        pstmt.setInt(2, questionId);
        pstmt.setString(3, studentAnswer == null ? null : String.valueOf(studentAnswer));
        pstmt.setBoolean(4, isCorrect);
        pstmt.executeUpdate();
        pstmt.close();
    }
    
    private void updateResultRecord(Connection conn, double score, double percentage, String status, long timeTakenSeconds) throws SQLException {
        String updateSql = "UPDATE results SET score = ?, percentage = ?, status = ?, " +
                         "end_time = NOW(), time_taken_seconds = ? WHERE result_id = ?";
        
        PreparedStatement updateStmt = conn.prepareStatement(updateSql);
        updateStmt.setDouble(1, score);
        updateStmt.setDouble(2, percentage);
        updateStmt.setString(3, status);
        updateStmt.setLong(4, timeTakenSeconds);
        updateStmt.setInt(5, currentResultId);
        updateStmt.executeUpdate();
        updateStmt.close();
    }
    
    private void showEnhancedResults(ExamEvaluationResult evaluationResult) {
        try {
        	 Map<String, Object> enhancedResults = new HashMap<>();
            enhancedResults.put("examTitle", currentExam.getExamTitle());
            enhancedResults.put("score", evaluationResult.getScore());
            enhancedResults.put("percentage", evaluationResult.getPercentage());
            enhancedResults.put("status", evaluationResult.getStatus());
            enhancedResults.put("correct", evaluationResult.getCorrectAnswers());
            enhancedResults.put("wrong", evaluationResult.getWrongAnswers());
            enhancedResults.put("skipped", evaluationResult.getSkippedQuestions());
            enhancedResults.put("timeTaken", formatDuration(evaluationResult.getTimeTakenSeconds()));
            enhancedResults.put("timePerQuestion", String.format("%.1f sec", 
                questions.size() > 0 ? (double) evaluationResult.getTimeTakenSeconds() / questions.size() : 0));
            
             String aiInsights = generateAIInsights(
                evaluationResult.getPercentage(), 
                evaluationResult.getCorrectAnswers(),
                evaluationResult.getWrongAnswers(),
                evaluationResult.getSkippedQuestions(),
                questions.size() > 0 ? (double) evaluationResult.getTimeTakenSeconds() / questions.size() : 0,
                evaluationResult.getStatus(),
                questions.size()
            );
             int studentId = SessionManager.getInstance().getUserId();
             boolean allExamsPassed = checkAllExamsPassed(SessionManager.getInstance().getUserId());
             boolean overallPassed = checkOverallAverage(studentId);
             boolean allRequirementsMet = checkAllExamsPassed(studentId);
             
             if (allRequirementsMet) {
                 checkAndProcessGraduation(studentId);
             }
             if (allExamsPassed || overallPassed) {
                 updateStudentAcademicYearInDashboard(studentId);
                 enhancedResults.put("promoted", true);
                 
                 try {
                     Connection conn = DatabaseConnection.getConnection();
                     String yearSql = "SELECT academic_year FROM users WHERE user_id = ?";
                     PreparedStatement yearStmt = conn.prepareStatement(yearSql);
                     yearStmt.setInt(1, studentId);
                     ResultSet yearRs = yearStmt.executeQuery();
                     
                     if (yearRs.next()) {
                         enhancedResults.put("currentYear", yearRs.getInt("academic_year"));
                         enhancedResults.put("nextYear", yearRs.getInt("academic_year") + 1);
                     }
                     conn.close();
                 } catch (SQLException e) {
                    
                 }
             } else {
                 enhancedResults.put("promoted", false);
             }
             SessionManager.getInstance().setSessionData("enhancedResults", enhancedResults);
             
             if (allExamsPassed) {
                 updateStudentAcademicYearInDashboard(SessionManager.getInstance().getUserId());
             }
            enhancedResults.put("aiInsights", aiInsights);
            
            try {
                Connection conn = DatabaseConnection.getConnection();
                String rankSql = """
                    SELECT 
                        COUNT(*) + 1 as rank,
                        COUNT(*) as total_students
                    FROM results r2
                    WHERE r2.exam_id = ?
                    AND r2.percentage > ?
                    AND r2.status IN ('Pass', 'Fail')
                    """;
                
                PreparedStatement rankStmt = conn.prepareStatement(rankSql);
                rankStmt.setInt(1, currentExam.getExamId());
                rankStmt.setDouble(2, evaluationResult.getPercentage());
                ResultSet rankRs = rankStmt.executeQuery();
                
                if (rankRs.next()) {
                    enhancedResults.put("rank", rankRs.getInt("rank"));
                    enhancedResults.put("totalStudents", rankRs.getInt("total_students"));
                }
                rankStmt.close();
                conn.close();
            } catch (SQLException e) {
                enhancedResults.put("rank", 1);
                enhancedResults.put("totalStudents", 1);
            }
            
            SessionManager.getInstance().setSessionData("enhancedResults", enhancedResults);
            FXMLLoader loader = new FXMLLoader(getClass().getResource("EnhancedResults.fxml"));
            Parent root = loader.load();
            
            EnhancedResultsController controller = loader.getController();
            controller.setResultData(currentResultId);
            
            Scene resultsScene = new Scene(root, 1000, 800);
            primaryStage.setScene(resultsScene);
            primaryStage.setTitle("Exam Results - " + currentExam.getExamTitle());
            primaryStage.centerOnScreen();
            
        } catch (Exception e) {
            e.printStackTrace();
            showResults();
        }
    }
    
    private String generateAIInsights(double percentage, int correct, int wrong, 
                                     int skipped, double timePerQuestion, String status, int totalQuestions) {
        StringBuilder insights = new StringBuilder();
        insights.append("📊 **AI Performance Analysis:**\n\n");
        
        if (percentage >= 90) {
            insights.append("🎉 **Outstanding Performance!** You're in the top 10% of students.\n");
        } else if (percentage >= 75) {
            insights.append("👍 **Great Work!** You have a strong understanding of the material.\n");
        } else if (percentage >= 50) {
            insights.append("📚 **Good Effort!** Consider reviewing weaker areas.\n");
        } else {
            insights.append("🎯 **Room for Improvement.** Focus on fundamental concepts.\n");
        }
        
        if (timePerQuestion < 30) {
            insights.append("⚡ **Excellent Time Management!** You worked efficiently.\n");
        } else if (timePerQuestion < 60) {
            insights.append("⏱️ **Good Pace.** Balanced speed and accuracy.\n");
        } else {
            insights.append("🐌 **Slow Pace Detected.** Practice time-bound questions.\n");
        }
        
        int totalAnswered = correct + wrong;
        double accuracy = totalAnswered > 0 ? (double) correct / totalAnswered * 100 : 0;
        
        if (accuracy >= 80) {
            insights.append("🎯 **High Accuracy!** Your answers were well-reasoned.\n");
        } else if (accuracy >= 60) {
            insights.append("✅ **Moderate Accuracy.** Review incorrect answers.\n");
        } else if (totalAnswered > 0) {
            insights.append("⚠️ **Low Accuracy.** Focus on understanding concepts.\n");
        }
        
        if (skipped > 0) {
            insights.append("⏭️ **Skipped " + skipped + " questions.** Practice time management.\n");
        }
        
        if ("Pass".equals(status)) {
            insights.append("✅ **Congratulations!** You passed the exam.\n");
        } else {
            insights.append("🔄 **Try Again.** Review the material and retake.\n");
        }
        
        insights.append("\n📋 **Recommendations:**\n");
        insights.append("1. Review all incorrect answers\n");
        insights.append("2. Practice similar question types\n");
        insights.append("3. Take timed practice tests\n");
        insights.append("4. Focus on weak areas identified\n");
        
        return insights.toString();
    }
    
    private String formatDuration(long seconds) {
        if (seconds < 60) {
            return seconds + " seconds";
        } else if (seconds < 3600) {
            long minutes = seconds / 60;
            long remainingSeconds = seconds % 60;
            return minutes + " min " + remainingSeconds + " sec";
        } else {
            long hours = seconds / 3600;
            long minutes = (seconds % 3600) / 60;
            return hours + " hr " + minutes + " min";
        }
    }
    
    
    private void showResults() {
        try {
            SessionManager.getInstance().setSessionData("currentResultId", currentResultId);
            
            FXMLLoader loader = new FXMLLoader(getClass().getResource("EnhancedResults.fxml"));
            Parent root = loader.load();
            
            EnhancedResultsController controller = loader.getController();  // Line 970 - CHANGE THIS LINE
            controller.setResultData(currentResultId);
            
            Scene scene = new Scene(root);
            primaryStage.setScene(scene);
            primaryStage.setTitle("Exam Results");
            primaryStage.centerOnScreen();
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load results: " + e.getMessage());
        }
    }
    
    private void showAlert(String title, String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.showAndWait();
        });
    }

    private boolean checkAllExamsPassed(int studentId) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            String requiredExamsSql = """
                SELECT COUNT(*) as total_required
                FROM exams e
                WHERE e.is_published = true
                AND e.department = (
                    SELECT department FROM users WHERE user_id = ?
                )
                AND e.academic_year = (
                    SELECT academic_year FROM users WHERE user_id = ?
                )
                AND e.is_active = true
                """;
            
            PreparedStatement requiredStmt = conn.prepareStatement(requiredExamsSql);
            requiredStmt.setInt(1, studentId);
            requiredStmt.setInt(2, studentId);
            ResultSet requiredRs = requiredStmt.executeQuery();
            
            int totalRequired = 0;
            if (requiredRs.next()) {
                totalRequired = requiredRs.getInt("total_required");
            }
            
            if (totalRequired == 0) {
                return false; 
                }
            
              String passedExamsSql = """
                SELECT COUNT(DISTINCT r.exam_id) as passed_count
                FROM results r
                JOIN exams e ON r.exam_id = e.exam_id
                WHERE r.student_id = ?
                AND r.status = 'Pass'
                AND e.department = (
                    SELECT department FROM users WHERE user_id = ?
                )
                AND e.academic_year = (
                    SELECT academic_year FROM users WHERE user_id = ?
                )
                """;
            
            PreparedStatement passedStmt = conn.prepareStatement(passedExamsSql);
            passedStmt.setInt(1, studentId);
            passedStmt.setInt(2, studentId);
            passedStmt.setInt(3, studentId);
            ResultSet passedRs = passedStmt.executeQuery();
            
            int passedCount = 0;
            if (passedRs.next()) {
                passedCount = passedRs.getInt("passed_count");
            }
            
            conn.close();
           return passedCount >= totalRequired;
            
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

   
   private void updateStudentAcademicYearInDashboard(int studentId) {
    try {
        Connection conn = DatabaseConnection.getConnection();
        boolean hasAcademicYearColumn = checkIfColumnExists(conn, "users", "academic_year");
        
        if (!hasAcademicYearColumn) {
            System.err.println("[ERROR] academic_year column does not exist in users table");
            showColumnMissingAlert();
            return;
        }
        
        String getYearSql = "SELECT academic_year FROM users WHERE user_id = ?";
        PreparedStatement getStmt = conn.prepareStatement(getYearSql);
        getStmt.setInt(1, studentId);
        ResultSet rs = getStmt.executeQuery();
        
        int currentYear = 1;
        if (rs.next()) {
            Integer year = rs.getObject("academic_year", Integer.class);
            if (!rs.wasNull() && year != null) {
                currentYear = year;
            }
        }
        
        int nextYear = currentYear + 1;
        int maxAcademicYear = 4; 
        
        if (nextYear > maxAcademicYear) {
            System.out.println("[INFO] Student " + studentId + " is already at max academic year (" + maxAcademicYear + ")");
            
            Platform.runLater(() -> {
                Alert maxYearAlert = new Alert(Alert.AlertType.INFORMATION);
                maxYearAlert.setTitle("Maximum Year Reached");
                maxYearAlert.setHeaderText("🎓 Graduation Level");
                maxYearAlert.setContentText(
                    "You have reached the maximum academic year (" + maxAcademicYear + ").\n" +
                    "No further promotions are possible.\n\n" +
                    "Next step: Complete your final year requirements!"
                );
                maxYearAlert.showAndWait();
            });
            return;
        }
        String updateSql = "UPDATE users SET academic_year = ? WHERE user_id = ?";
        PreparedStatement updateStmt = conn.prepareStatement(updateSql);
        updateStmt.setInt(1, nextYear);
        updateStmt.setInt(2, studentId);
        
        int rowsUpdated = updateStmt.executeUpdate();
        
        if (rowsUpdated > 0) {
            System.out.println("[SUCCESS] Promoted student " + studentId + 
                             " from Year " + currentYear + " to Year " + nextYear);
            
           
            logAcademicPromotion(studentId, currentYear, nextYear);
            
            showPromotionAlert(currentYear, nextYear);
            
            updateSessionAcademicYear(nextYear);
            
        } else {
            System.err.println("[ERROR] Failed to update academic year for student " + studentId);
        }
        
        conn.close();
        
    } catch (SQLException e) {
        handleAcademicYearUpdateError(e, studentId);
    }
   }

	private boolean checkIfColumnExists(Connection conn, String tableName, String columnName) {
	    try {
	        DatabaseMetaData metaData = conn.getMetaData();
	        ResultSet columns = metaData.getColumns(null, null, tableName, columnName);
	        boolean exists = columns.next();
	        columns.close();
	        return exists;
	    } catch (SQLException e) {
	        return false;
	    }
	}

	private void logAcademicPromotion(int studentId, int oldYear, int newYear) {
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        
	        DatabaseMetaData metaData = conn.getMetaData();
	        ResultSet tables = metaData.getTables(null, null, "academic_promotions", null);
	        boolean tableExists = tables.next();
	        tables.close();
	        
	        if (!tableExists) {
	            String createTableSql = """
	                CREATE TABLE IF NOT EXISTS academic_promotions (
	                    promotion_id INT AUTO_INCREMENT PRIMARY KEY,
	                    student_id INT NOT NULL,
	                    old_year INT NOT NULL,
	                    new_year INT NOT NULL,
	                    promotion_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
	                    FOREIGN KEY (student_id) REFERENCES users(user_id)
	                )
	                """;
	            Statement createStmt = conn.createStatement();
	            createStmt.execute(createTableSql);
	            System.out.println("[INFO] Created academic_promotions table");
	        }
	        
	        String insertSql = "INSERT INTO academic_promotions (student_id, old_year, new_year) " +
	                          "VALUES (?, ?, ?)";
	        PreparedStatement pstmt = conn.prepareStatement(insertSql);
	        pstmt.setInt(1, studentId);
	        pstmt.setInt(2, oldYear);
	        pstmt.setInt(3, newYear);
	        pstmt.executeUpdate();
	        
	        conn.close();
	        
	    } catch (SQLException e) {
	        System.err.println("[WARN] Could not log academic promotion: " + e.getMessage());
	    }
	}


	private void showPromotionAlert(int currentYear, int nextYear) {
	    Platform.runLater(() -> {
	        Alert promotionAlert = new Alert(Alert.AlertType.INFORMATION);
	        promotionAlert.setTitle("🎉 Academic Promotion");
	        promotionAlert.setHeaderText("CONGRATULATIONS!");
	        promotionAlert.setContentText(
	            "You have successfully completed all requirements!\n\n" +
	            "Academic Year: Year " + currentYear + " → Year " + nextYear + "\n" +
	            "Status: ✅ PROMOTED\n\n" +
	            "Your academic year has been automatically updated."
	        );
	        promotionAlert.getDialogPane().setStyle(
	            "-fx-background-color: linear-gradient(to bottom, #f8f9fa, #e3f2fd);"
	        );
	        
	        promotionAlert.showAndWait();
	    });
	}

	
	private void updateSessionAcademicYear(int newYear) {
	    try {
	        User currentUser = SessionManager.getInstance().getCurrentUser();
	        if (currentUser != null) {
	             currentUser.setAcademicYear(newYear);
	            
	            SessionManager.getInstance().setSessionData("academicYear", newYear);
	        }
	    } catch (Exception e) {
	        System.err.println("[WARN] Could not update session academic year: " + e.getMessage());
	    }
	}


	private void handleAcademicYearUpdateError(SQLException e, int studentId) {
	    System.err.println("[ERROR] Failed to update academic year for student " + studentId);
	    System.err.println("SQL State: " + e.getSQLState());
	    System.err.println("Error Code: " + e.getErrorCode());
	    System.err.println("Message: " + e.getMessage());
	    e.printStackTrace();
	    Platform.runLater(() -> {
	        Alert errorAlert = new Alert(Alert.AlertType.ERROR);
	        errorAlert.setTitle("Update Error");
	        errorAlert.setHeaderText("Cannot Update Academic Year");
	        errorAlert.setContentText(
	            "There was an error updating your academic year.\n" +
	            "Please contact the administrator.\n\n" +
	            "Error: " + e.getMessage()
	        );
	        errorAlert.showAndWait();
	    });
	}


	private void showColumnMissingAlert() {
	    Platform.runLater(() -> {
	        Alert alert = new Alert(Alert.AlertType.WARNING);
	        alert.setTitle("Database Configuration Issue");
	        alert.setHeaderText("Missing Academic Year Column");
	        alert.setContentText(
	            "The 'academic_year' column does not exist in the users table.\n\n" +
	            "To fix this, run this SQL command:\n\n" +
	            "ALTER TABLE users ADD COLUMN academic_year INT DEFAULT 1;\n\n" +
	            "Then restart the application."
	        );
	        alert.getDialogPane().setContent(new Label(alert.getContentText()));
	        
	        alert.showAndWait();
	    });
	}

    private boolean checkOverallAverage(int studentId) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = """
                SELECT 
                    AVG(r.percentage) as overall_avg,
                    COUNT(*) as exam_count
                FROM results r
                WHERE r.student_id = ?
                AND r.status IN ('Pass', 'Fail')
                """;
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                double overallAvg = rs.getDouble("overall_avg");
                int examCount = rs.getInt("exam_count");
                return examCount > 0 && overallAvg >= 50.0;
            }
            
            conn.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

   private void checkAndProcessGraduation(int studentId) {
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        
	        String sql = "SELECT department, academic_year, first_name, last_name " +
	                    "FROM users WHERE user_id = ?";
	        PreparedStatement pstmt = conn.prepareStatement(sql);
	        pstmt.setInt(1, studentId);
	        ResultSet rs = pstmt.executeQuery();
	        
	        if (rs.next()) {
	            
	            String department = rs.getString("department");
	            String finalDepartment;
	            
	            if (department == null) {
	                finalDepartment = "CS"; 
	            } else {
	                finalDepartment = department;
	            }
	            
	            int academicYear = 1; 
	            try {
	                academicYear = rs.getInt("academic_year");
	                if (rs.wasNull()) {
	                    academicYear = 1; 
	                }
	            } catch (SQLException e) {
	                academicYear = 1; 
	            }
	            
	            final int finalAcademicYear = academicYear; // Create final copy
	            
	            String fullName = rs.getString("first_name") + " " + rs.getString("last_name");
	            final String finalFullName = fullName; // Create final copy
	            
	            int maxYear = getMaxAcademicYearForDepartment(finalDepartment);
	            
	            if (finalAcademicYear >= maxYear) {
	                Platform.runLater(() -> {
	                    showGraduationEligibilityAlert(finalDepartment, finalFullName, finalAcademicYear);
	                });
	            }
	        }
	        
	        conn.close();
	        
	    } catch (SQLException e) {
	        System.err.println("[ERROR] in checkAndProcessGraduation: " + e.getMessage());
	        e.printStackTrace();
	    }
	}
	 
	private void showGraduationEligibilityAlert(String department, String fullName, int academicYear) {
	    Alert gradAlert = new Alert(Alert.AlertType.INFORMATION);
	    gradAlert.setTitle("🎓 Graduation Eligibility");
	    gradAlert.setHeaderText("Congratulations " + fullName + "!");
	    
	    int maxYear = getMaxAcademicYearForDepartment(department);
	    String deptName = getDepartmentFullName(department);
	    
	    String message;
	    if (maxYear == 5) {
	        message = String.format(
	            "You have successfully completed your %s program!\n\n" +
	            "Department: %s\n" +
	            "Program Duration: 5 Years\n" +
	            "Current Year: Year %d\n" +
	            "Status: ✅ ELIGIBLE FOR GRADUATION\n\n" +
	            "You have completed the 5-year %s program.\n" +
	            "Please contact your department for graduation procedures.",
	            deptName, deptName, academicYear, deptName
	        );
	    } else {
	        message = String.format(
	            "You have successfully completed your %s program!\n\n" +
	            "Department: %s\n" +
	            "Program Duration: 4 Years\n" +
	            "Current Year: Year %d\n" +
	            "Status: ✅ ELIGIBLE FOR GRADUATION\n\n" +
	            "You have completed the 4-year %s program.\n" +
	            "Please contact your department for graduation procedures.",
	            deptName, deptName, academicYear, deptName
	        );
	    }
    
	    gradAlert.setContentText(message);
	    gradAlert.showAndWait();
	}

     private String getDepartmentFullName(String departmentCode) {
        if (departmentCode == null || departmentCode.trim().isEmpty()) {
            return "Computer Science";
        }
        
        String dept = departmentCode.toUpperCase().trim();
        
        if (dept.contains("CS")) {
            return "Computer Science";
        } else if (dept.contains("IS")) {
            return "Information Systems";
        } else if (dept.contains("DS")) {
            return "Data Science";
        } else if (dept.contains("IT")) {
            return "Information Technology";
        } else if (dept.contains("SE")) {
            return "Software Engineering";
        } else if (dept.contains("CE")) {
            return "Computer Engineering";
        } else {
            return departmentCode; 
        }
    }

	   
	private int getMaxAcademicYearForDepartment(String department) {
	    if (department == null) return 4;
	    
	    String dept = department.toUpperCase().trim();
	    
	    if (dept.contains("SE") || dept.contains("SOFTWARE")) {
	        return 5;
	    }
	    
	    return 4;
	}
      
}