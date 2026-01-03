package com.elearning;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;
import javafx.util.Callback;
import java.sql.*;
import java.time.LocalDateTime;

public class StudentDashboardController {
    
    @FXML private Label lblWelcome;
    @FXML private TableView<Exam> tblAvailableExams;
    @FXML private TableColumn<Exam, String> colExamTitle;
    @FXML private TableColumn<Exam, Integer> colDuration;
    @FXML private TableColumn<Exam, Integer> colTotalMarks;
    @FXML private TableColumn<Exam, String> colStartDate;
    @FXML private TableColumn<Exam, String> colAction;
    
    @FXML private TableView<Result> tblResults;
    @FXML private TableColumn<Result, String> colResultExam;
    @FXML private TableColumn<Result, Double> colScore;
    @FXML private TableColumn<Result, Double> colPercentage;
    @FXML private TableColumn<Result, String> colStatus;
    
    @FXML private Button btnLogout;
    
    private ObservableList<Exam> availableExams = FXCollections.observableArrayList();
    private ObservableList<Result> studentResults = FXCollections.observableArrayList();
    
    @FXML
    public void initialize() {
        // Set welcome message
        SessionManager session = SessionManager.getInstance();
        lblWelcome.setText("Welcome, " + session.getCurrentUser().getFirstName() + "!");
        
        // Setup available exams table
        setupExamTable();
        loadAvailableExams();
        
        // Setup results table
        setupResultsTable();
        loadStudentResults();
    }
    
    private void setupExamTable() {
        colExamTitle.setCellValueFactory(new PropertyValueFactory<>("examTitle"));
        colDuration.setCellValueFactory(new PropertyValueFactory<>("durationMinutes"));
        colTotalMarks.setCellValueFactory(new PropertyValueFactory<>("totalMarks"));
        colStartDate.setCellValueFactory(cellData -> {
            Exam exam = cellData.getValue();
            return new javafx.beans.property.SimpleStringProperty(
                exam.getStartDate().toString()
            );
        });
        
        // Add action button column
        colAction.setCellFactory(new Callback<>() {
            @Override
            public TableCell<Exam, String> call(TableColumn<Exam, String> param) {
                return new TableCell<>() {
                    final Button btnStart = new Button("Start Exam");
                    
                    {
                        btnStart.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            startExam(exam);
                        });
                        
                        btnStart.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white;");
                    }
                    
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty) {
                            setGraphic(null);
                        } else {
                            Exam exam = getTableView().getItems().get(getIndex());
                            
                            // Check if exam is available
                            if (isExamAvailable(exam)) {
                                btnStart.setDisable(false);
                                btnStart.setText("Start Exam");
                            } else {
                                btnStart.setDisable(true);
                                btnStart.setText("Not Available");
                            }
                            
                            setGraphic(btnStart);
                        }
                    }
                };
            }
        });
        
        tblAvailableExams.setItems(availableExams);
    }
    
    private boolean isExamAvailable(Exam exam) {
        LocalDateTime now = LocalDateTime.now();
        return now.isAfter(exam.getStartDate()) && 
               now.isBefore(exam.getEndDate()) && 
               exam.isPublished();
    }
    
    private void loadAvailableExams() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT e.* FROM exams e " +
                        "WHERE e.is_published = true " +
                        "AND e.end_date > NOW() " +
                        "AND NOT EXISTS (SELECT 1 FROM results r WHERE r.exam_id = e.exam_id AND r.student_id = ?)";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, SessionManager.getInstance().getUserId());
            
            ResultSet rs = pstmt.executeQuery();
            availableExams.clear();
            
            while (rs.next()) {
                Exam exam = new Exam();
                exam.setExamId(rs.getInt("exam_id"));
                exam.setExamTitle(rs.getString("exam_title"));
                exam.setDurationMinutes(rs.getInt("duration_minutes"));
                exam.setTotalMarks(rs.getInt("total_marks"));
                exam.setStartDate(rs.getTimestamp("start_date").toLocalDateTime());
                exam.setEndDate(rs.getTimestamp("end_date").toLocalDateTime());
                exam.setPublished(rs.getBoolean("is_published"));
                
                availableExams.add(exam);
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void startExam(Exam exam) {
        try {
            // Check if already attempted
            Connection conn = DatabaseConnection.getConnection();
            String checkSql = "SELECT COUNT(*) FROM results WHERE student_id = ? AND exam_id = ?";
            PreparedStatement checkStmt = conn.prepareStatement(checkSql);
            checkStmt.setInt(1, SessionManager.getInstance().getUserId());
            checkStmt.setInt(2, exam.getExamId());
            
            ResultSet rs = checkStmt.executeQuery();
            if (rs.next() && rs.getInt(1) > 0) {
                showAlert("You have already attempted this exam!");
                return;
            }
            
            // Create result entry
            String resultSql = "INSERT INTO results (student_id, exam_id, score, total_marks, percentage, status) " +
                              "VALUES (?, ?, 0, ?, 0, 'In Progress')";
            PreparedStatement resultStmt = conn.prepareStatement(resultSql, Statement.RETURN_GENERATED_KEYS);
            resultStmt.setInt(1, SessionManager.getInstance().getUserId());
            resultStmt.setInt(2, exam.getExamId());
            resultStmt.setInt(3, exam.getTotalMarks());
            resultStmt.executeUpdate();
            
            ResultSet keys = resultStmt.getGeneratedKeys();
            int resultId = -1;
            if (keys.next()) {
                resultId = keys.getInt(1);
            }
            
            // Store result ID in session
            SessionManager.getInstance().setSessionData("currentExamId", exam.getExamId());
            SessionManager.getInstance().setSessionData("currentResultId", resultId);
            SessionManager.getInstance().setSessionData("examStartTime", System.currentTimeMillis());
            
            // Load exam screen
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/Exam.fxml"));
            Parent root = loader.load();
            
            ExamController controller = loader.getController();
            controller.setExamData(exam, resultId);
            
            Stage stage = (Stage) tblAvailableExams.getScene().getWindow();
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle("Exam: " + exam.getExamTitle());
            
            // Lock browser/window
            BrowserLock.lockExamWindow(stage);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void setupResultsTable() {
        colResultExam.setCellValueFactory(new PropertyValueFactory<>("examTitle"));
        colScore.setCellValueFactory(new PropertyValueFactory<>("score"));
        colPercentage.setCellValueFactory(new PropertyValueFactory<>("percentage"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        
        tblResults.setItems(studentResults);
    }
    
    private void loadStudentResults() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT r.*, e.exam_title FROM results r " +
                        "JOIN exams e ON r.exam_id = e.exam_id " +
                        "WHERE r.student_id = ? AND r.status IN ('Pass', 'Fail') " +
                        "ORDER BY r.end_time DESC";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, SessionManager.getInstance().getUserId());
            
            ResultSet rs = pstmt.executeQuery();
            studentResults.clear();
            
            while (rs.next()) {
                Result result = new Result();
                result.setResultId(rs.getInt("result_id"));
                result.setExamTitle(rs.getString("exam_title"));
                result.setScore(rs.getDouble("score"));
                result.setTotalMarks(rs.getInt("total_marks"));
                result.setPercentage(rs.getDouble("percentage"));
                result.setStatus(rs.getString("status"));
                
                studentResults.add(result);
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    @FXML
    private void handleLogout() {
        try {
            // End session
            SessionManager.getInstance().endSession();
            
            // Return to login
            Stage stage = (Stage) btnLogout.getScene().getWindow();
            Parent root = FXMLLoader.load(getClass().getResource("Login.fxml"));
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle("Login");
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void showAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Information");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}