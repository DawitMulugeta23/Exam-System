package com.elearning;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.embed.swing.SwingFXUtils;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Callback;
import javafx.util.Pair;

import java.awt.image.BufferedImage;
import java.io.File;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.imageio.ImageIO;

public class StudentDashboardController {
    
    @FXML private Label lblWelcome;
    @FXML private TableView<Exam> tblAvailableExams;
    @FXML private TableColumn<Exam, String> colExamTitle;
    @FXML private TableColumn<Exam, Integer> colDuration;
    @FXML private TableColumn<Exam, Integer> colTotalMarks;
    @FXML private TableColumn<Exam, String> colStartDate;
    @FXML private TableColumn<Exam, String> colAction;
    @FXML private Button btnDownloadAllCertificates; 
    
    @FXML private TableView<Result> tblResults;
    @FXML private TableColumn<Result, String> colResultExam;
    @FXML private TableColumn<Result, Double> colScore;
    @FXML private TableColumn<Result, Double> colPercentage;
    @FXML private TableColumn<Result, Double> colTotalMarksResult;
    @FXML private TableColumn<Result, String> colStatus;
    
    @FXML private Button btnLogout;
    @FXML private Button btnRefreshExams;
    
    private ObservableList<Exam> availableExams = FXCollections.observableArrayList();
    private ObservableList<Result> studentResults = FXCollections.observableArrayList();
    
    
    
   private class ExamResultSummary {
        int examId;
        String examTitle;
        double score;
        int totalMarks;
        double percentage;
        String status;
        java.time.LocalDate examDate;
        long timeTakenSeconds;
    }

   private class CertificateStatistics {
	    int totalExams;
	    int passedExams;
	    double averageScore;
	    double highestScore;
	    double passRate;
	    double totalTimeHours;
	    double totalScore;
	    int totalPossibleMarks;
	    double overallPercentage;
	    boolean passedOverall;
	    int currentAcademicYear;
	    int nextAcademicYear;
	    String department;
	    String fullName;
	    int completedExamsThisYear;
	    int requiredExamsThisYear; 
	    boolean meetsExamCountRequirement;
	    boolean eligibleForPromotion;
	    int completedCourses; 
	    boolean meetsCourseRequirement; 
	}
    
   	@FXML
	public void initialize() {
	    SessionManager session = SessionManager.getInstance();
	    if (session.getCurrentUser() != null) {
	        lblWelcome.setText("Welcome, " + session.getCurrentUser().getFirstName() + "!");
	        
	        int studentId = session.getUserId();
	        boolean isEligible = checkCertificateEligibility(studentId);
	        
	       if (isEligible) {
				    Platform.runLater(() -> {
				        Tooltip eligibilityTooltip = new Tooltip(
				            "✅ Eligible for certificate download\n" +
				            "You have attempted 6 or more exams"
				        );
				        btnDownloadAllCertificates.setTooltip(eligibilityTooltip);
				        btnDownloadAllCertificates.setStyle(
				            "-fx-background-color: #27ae60; -fx-text-fill: white;"
				        );
				    });
				} else {
				    Platform.runLater(() -> {
				        String progress = getCertificateProgress(studentId);
				        Tooltip eligibilityTooltip = new Tooltip(
				            "⏳ Certificate requirements not met\n\n" +
				            progress + "\n\n" +
				            "Attempt 6 exams to unlock certificate download"
				        );
				        btnDownloadAllCertificates.setTooltip(eligibilityTooltip);
				    });
			}
	    } else {
	        lblWelcome.setText("Welcome, Student!");
	    }
	    
	    System.out.println("[DEBUG] Student ID: " + session.getUserId());
	    
	    setupExamTable();
	    loadAvailableExams();  
	    setupResultsTable();
	    loadStudentResults();
	    
	    System.out.println("[DEBUG] Current server time: " + LocalDateTime.now());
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
        
        colAction.setCellFactory(new Callback<>() {
            @Override
            public TableCell<Exam, String> call(TableColumn<Exam, String> param) {
                return new TableCell<>() {
                    final Button btnStart = new Button("Start Exam");
                    final Label lblYear = new Label();
                    
                    {
                        btnStart.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            startExam(exam);
                        });
                        
                        btnStart.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white;");
                        lblYear.setStyle("-fx-font-weight: bold; -fx-text-fill: #3498db; -fx-padding: 0 5 0 5;");
                    }
                    
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty) {
                            setGraphic(null);
                        } else {
                            Exam exam = getTableView().getItems().get(getIndex());
                            
                            lblYear.setText(exam.getAcademicYear() + " Year");
                            
                            if (isExamAvailable(exam)) {
                                btnStart.setDisable(false);
                                btnStart.setText("Start Exam");
                                btnStart.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white;");
                            } else {
                                btnStart.setDisable(true);
                                btnStart.setText("Not Available");
                                btnStart.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
                                
                                int studentYear = getStudentAcademicYear();
                                if (exam.getAcademicYear() != studentYear && !exam.getDepartment().equals("General")) {
                                    btnStart.setTooltip(new Tooltip(
                                        "This exam is for " + exam.getAcademicYear() + " year students only\n" +
                                        "You are in " + studentYear + " year"
                                    ));
                                }
                            }
                            
                            HBox container = new HBox(10, lblYear, btnStart);
                            container.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                            setGraphic(container);
                        }
                    }
                };
            }
        });
        
        tblAvailableExams.setItems(availableExams);
    }
    
    private boolean isExamAvailable(Exam exam) {
        if (exam == null) return false;
        
        LocalDateTime now = LocalDateTime.now();
        boolean isPublished = exam.isPublished();
        boolean isActive = exam.isActive();
        boolean isWithinTime = now.isAfter(exam.getStartDate()) && now.isBefore(exam.getEndDate());
        
        int studentAcademicYear = getStudentAcademicYear();
        
        boolean academicYearMatches = exam.getDepartment().equals("General") || 
                                       exam.getAcademicYear() == studentAcademicYear;
        
        
        return isPublished && isActive && isWithinTime && academicYearMatches;
    }
   private void loadAvailableExams() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            int studentId = SessionManager.getInstance().getUserId();
            
            String studentInfoSql = "SELECT department, academic_year FROM users WHERE user_id = ?";
            PreparedStatement studentInfoStmt = conn.prepareStatement(studentInfoSql);
            studentInfoStmt.setInt(1, studentId);
            ResultSet studentInfoRs = studentInfoStmt.executeQuery();
            
            String studentDepartment = "CS";  
            int studentAcademicYear = 1;     
            
            if (studentInfoRs.next()) {
                String dept = studentInfoRs.getString("department");
                studentDepartment = (dept != null && !dept.trim().isEmpty()) ? dept : "CS";
                
                Integer year = studentInfoRs.getInt("academic_year");
                studentAcademicYear = (year != null && year > 0) ? year : 1;
            }
            
            System.out.println("[DEBUG] Student Info - Department: " + studentDepartment + 
                              ", Academic Year: " + studentAcademicYear);
            
            boolean hasDeletedColumn = false;
            try {
                Statement checkStmt = conn.createStatement();
                ResultSet checkRs = checkStmt.executeQuery("SHOW COLUMNS FROM exams LIKE 'is_deleted'");
                hasDeletedColumn = checkRs.next();
                checkStmt.close();
            } catch (SQLException e) {
                hasDeletedColumn = false;
            }
            
            StringBuilder sqlBuilder = new StringBuilder();
            sqlBuilder.append("""
                SELECT e.* 
                FROM exams e
                WHERE e.is_published = true 
                AND e.start_date <= NOW() 
                AND e.end_date >= NOW()
                AND e.is_active = true
                """);
                
            if (hasDeletedColumn) {
                sqlBuilder.append(" AND e.is_deleted = false ");
            }
            
            sqlBuilder.append("""
                AND (
                    (e.department = ? AND e.academic_year = ?)  -- Same department and year
                    OR e.department = 'General'                  -- General exams
                    OR e.department IS NULL
                    OR EXISTS (
                        SELECT 1 FROM exam_departments ed 
                        WHERE ed.exam_id = e.exam_id 
                        AND ed.department = ?
                    )
                )
                AND NOT EXISTS (
                    SELECT 1 FROM results r 
                    WHERE r.exam_id = e.exam_id 
                    AND r.student_id = ? 
                    AND r.status IN ('Pass', 'Fail', 'In Progress')
                )
                ORDER BY e.start_date ASC
                """);
            
            String sql = sqlBuilder.toString();
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, studentDepartment);
            pstmt.setInt(2, studentAcademicYear);  
            pstmt.setString(3, studentDepartment);
            pstmt.setInt(4, studentId);
            
            ResultSet rs = pstmt.executeQuery();
            availableExams.clear();
            
            int examCount = 0;
            while (rs.next()) {
                Exam exam = new Exam();
                exam.setExamId(rs.getInt("exam_id"));
                exam.setExamTitle(rs.getString("exam_title"));
                exam.setDurationMinutes(rs.getInt("duration_minutes"));
                exam.setTotalMarks(rs.getInt("total_marks"));
                exam.setPassingMarks(rs.getInt("passing_marks"));
                exam.setStartDate(rs.getTimestamp("start_date").toLocalDateTime());
                exam.setEndDate(rs.getTimestamp("end_date").toLocalDateTime());
                exam.setPublished(rs.getBoolean("is_published"));
                exam.setActive(rs.getBoolean("is_active"));
                
                // Set department
                try {
                    exam.setDepartment(rs.getString("department"));
                } catch (SQLException e) {
                    exam.setDepartment("General");
                }
                
                try {
                    exam.setAcademicYear(rs.getInt("academic_year"));
                } catch (SQLException e) {
                    exam.setAcademicYear(1); 
                }
                
                availableExams.add(exam);
                examCount++;
            }
            
            System.out.println("[DEBUG] Loaded " + examCount + " available exams for student.");
            System.out.println("[DEBUG] Student: Department=" + studentDepartment + 
                              ", Academic Year=" + studentAcademicYear);
            
            if (examCount == 0) {
                System.out.println("[INFO] No exams available at the moment.");
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            System.err.println("[ERROR] Failed to load exams: " + e.getMessage());
            showAlert("Error", "Failed to load exams: " + e.getMessage());
        }
    }

   private boolean hasDepartmentAccess(Exam exam, int studentId) {
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        
	        String studentSql = "SELECT department, academic_year FROM users WHERE user_id = ?";
	        PreparedStatement studentStmt = conn.prepareStatement(studentSql);
	        studentStmt.setInt(1, studentId);
	        ResultSet studentRs = studentStmt.executeQuery();
	        
	        if (studentRs.next()) {
	            String studentDepartment = studentRs.getString("department");
	            int studentAcademicYear = studentRs.getInt("academic_year");
	            
	            if (exam.getDepartment().equals("General")) {
	                return true;
	            }
	            
	            return exam.getDepartment().equals(studentDepartment) && 
	                   exam.getAcademicYear() == studentAcademicYear;
	        }
	        
	    } catch (SQLException e) {
	        e.printStackTrace();
	    }
	    return false;
	}
    
    private void startExam(Exam exam) {
        try {
	        	if (!hasDepartmentAccess(exam, SessionManager.getInstance().getUserId())) {
	                showAlert("Access Denied", 
	                    "This exam is restricted to " + exam.getDepartment() + " department students only.");
	                return;
	            }
            
	        	if (!isExamAvailable(exam)) {
	                int studentYear = getStudentAcademicYear();
	                String errorMsg = "This exam is not available for you.\n";
	                
	                if (exam.getAcademicYear() != studentYear && !exam.getDepartment().equals("General")) {
	                    errorMsg += "• This exam is for " + exam.getAcademicYear() + " year students\n";
	                    errorMsg += "• You are in " + studentYear + " year";
	                } else {
	                    errorMsg += "• Check the start and end dates\n";
	                    errorMsg += "• Exam might be inactive or unpublished";
	                }
	                
	                showAlert("Exam Not Available", errorMsg);
	                return;
	            }
            
	        	  Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
	              confirmAlert.setTitle("Start Exam");
	              confirmAlert.setHeaderText("Exam: " + exam.getExamTitle());
	              confirmAlert.setContentText(
	                  "Academic Year: " + exam.getAcademicYear() + " Year\n" +
	                  "Department: " + exam.getDepartment() + "\n" +
	                  "Duration: " + exam.getDurationMinutes() + " minutes\n" +
	                  "Total Marks: " + exam.getTotalMarks() + "\n" +
	                  "Passing Marks: " + exam.getPassingMarks() + "\n\n" +
	                  "Important Rules:\n" +
	                  "1. Do not switch windows/tabs during the exam\n" +
	                  "2. Timer cannot be paused\n" +
	                  "3. Exam auto-submits when time expires\n" +
	                  "4. You cannot retake the same exam\n\n" +
	                  "Click OK to start the exam."
	              );
            
	              Optional<ButtonType> result = confirmAlert.showAndWait();
	              if (!result.isPresent() || result.get() != ButtonType.OK) {
	                  return; 
	              }
            
            Connection conn = DatabaseConnection.getConnection();
            
            String checkSql = "SELECT COUNT(*) as attempt_count FROM results " +
                             "WHERE student_id = ? AND exam_id = ? AND status IN ('Pass', 'Fail')";
            PreparedStatement checkStmt = conn.prepareStatement(checkSql);
            checkStmt.setInt(1, SessionManager.getInstance().getUserId());
            checkStmt.setInt(2, exam.getExamId());
            
            ResultSet rs = checkStmt.executeQuery();
            if (rs.next() && rs.getInt("attempt_count") > 0) {
                showAlert("Already Attempted", 
                         "You have already attempted this exam and cannot retake it.");
                return;
            }
            
            String resultSql = "INSERT INTO results (student_id, exam_id, score, total_marks, " +
                              "percentage, status, start_time, time_taken_seconds) " +
                              "VALUES (?, ?, 0, ?, 0, 'In Progress', NOW(), 0)";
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
            
            if (resultId == -1) {
                showAlert("Error", "Failed to start exam. Please try again.");
                return;
            }
            
            SessionManager.getInstance().setSessionData("currentExamId", exam.getExamId());
            SessionManager.getInstance().setSessionData("currentResultId", resultId);
            SessionManager.getInstance().setSessionData("examStartTime", System.currentTimeMillis());
            SessionManager.getInstance().setSessionData("examInProgress", true);
            
            FXMLLoader loader = new FXMLLoader(getClass().getResource("Exam.fxml"));
            Parent root = loader.load();
            
            ExamController controller = loader.getController();
            
            Stage currentStage = (Stage) tblAvailableExams.getScene().getWindow();
            
            controller.setExamData(exam, resultId, currentStage);
            
            Scene scene = new Scene(root, 1000, 700);
            currentStage.setScene(scene);
            currentStage.setTitle("Exam: " + exam.getExamTitle());
            currentStage.setMaximized(true);
            
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to start exam: " + e.getMessage());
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
            
            SessionManager.getInstance().endSession();
            
            Stage stage = (Stage) btnLogout.getScene().getWindow();
            Parent root = FXMLLoader.load(getClass().getResource("Login.fxml"));
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle("Login");
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to logout: " + e.getMessage());
        }
    }
    
    @FXML
    private void handleRefreshExams() {
        System.out.println("[DEBUG] Manually refreshing exams...");
        loadAvailableExams();
        loadStudentResults();
        
        showAlert("Refresh Complete", "Exams list refreshed!");
    }
    
    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    
    private void downloadComprehensiveImageCertificate(int studentId, String studentName) {
        
    	
        if (!checkCertificateEligibility(studentId)) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Certificate Not Available");
            alert.setHeaderText("Requirements Not Met");
            alert.setContentText(
                "You must complete at least 6 courses to download certificates.\n\n" +
                getCertificateProgress(studentId) + "\n\n" +
                "Please complete more courses and try again."
            );
            alert.showAndWait();
            return;
        }
    	    FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Comprehensive Certificate");
        fileChooser.setInitialFileName("All_Exams_Certificate_" + 
            studentName.replaceAll("[^a-zA-Z0-9]", "_") + ".png");
        fileChooser.getExtensionFilters().add(
            new FileChooser.ExtensionFilter("PNG Images", "*.png")
        );
        
        String userHome = System.getProperty("user.home");
        File certificatesDir = new File(userHome, "Documents/ExamCertificates");
        if (!certificatesDir.exists()) {
            certificatesDir.mkdirs();
        }
        fileChooser.setInitialDirectory(certificatesDir);
        
        Stage stage = (Stage) btnDownloadAllCertificates.getScene().getWindow();
        File file = fileChooser.showSaveDialog(stage);
        
        if (file != null) {
            try {
                Alert progressAlert = new Alert(Alert.AlertType.INFORMATION);
                progressAlert.setTitle("Generating Certificate");
                progressAlert.setHeaderText("Please wait...");
                progressAlert.setContentText("Collecting your exam data...");
                progressAlert.show();
                
                List<ExamResultSummary> examResults = getAllExamResults(studentId);
                
                if (examResults.isEmpty()) {
                    progressAlert.close();
                    showAlert("No Results", "You haven't taken any exams yet.");
                    return;
                }
                
                CertificateStatistics stats = calculateCertificateStatistics(examResults, studentId, studentName);
                
                progressAlert.setContentText("Creating certificate image...");
                
                boolean success = createComprehensiveImageCertificate(
                    file, studentId, studentName, examResults, stats
                );
                
                progressAlert.close();
                
                if (success) {
                    showCertificateSuccess(file);
                    logCertificateDownload(studentId, file.getName());
                
                    if (stats.passedOverall) {
                        Platform.runLater(() -> {
                            Alert promotionAlert = new Alert(Alert.AlertType.INFORMATION);
                            promotionAlert.setTitle("Congratulations!");
                            promotionAlert.setHeaderText("🎉 Academic Promotion");
                            promotionAlert.setContentText(
                                "Congratulations! You have passed all requirements.\n" +
                                "You have been promoted to Year " + stats.nextAcademicYear + "!\n\n" +
                                "Your academic year has been updated in the system."
                            );
                            
                            promotionAlert.showAndWait();
                        });
                        processGraduationForStudent(studentId, stats.department, 
                                stats.currentAcademicYear, studentName);
                    }
                } else {
                    showAlert("Error", "Failed to generate certificate image.");
                }
                
            } catch (Exception e) {
                e.printStackTrace();
                showAlert("Error", "Failed to generate certificate: " + e.getMessage());
            }
        }
    }

    
    private void addProgressRow(GridPane grid, int row, String label, String value) {
        Label labelControl = new Label(label);
        labelControl.setStyle("-fx-font-weight: bold; -fx-min-width: 200;");
        
        Label valueControl = new Label(value);
        valueControl.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        
        grid.add(labelControl, 0, row);
        grid.add(valueControl, 1, row);
    }
    
    private void addProgressRowWithColor(GridPane grid, int row, String label, String value, String color) {
        Label labelControl = new Label(label);
        labelControl.setStyle("-fx-font-weight: bold; -fx-min-width: 200;");
        
        Label valueControl = new Label(value);
        valueControl.setStyle("-fx-font-weight: bold; -fx-text-fill: " + color + ";");
        
        grid.add(labelControl, 0, row);
        grid.add(valueControl, 1, row);
    }
    
    @FXML
    private void showExamProgressDialog() {
        try {
            int studentId = SessionManager.getInstance().getUserId();
            String studentName = SessionManager.getInstance().getCurrentUser().getFullName();
            
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT department, academic_year FROM users WHERE user_id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                String department = rs.getString("department");
                int currentYear = rs.getInt("academic_year");
                int requiredExams = getRequiredExamCountForYear(currentYear, department);
                int completedExams = getExamsCompletedInCurrentYear(studentId, currentYear);
                
                // Get performance
                List<ExamResultSummary> results = getAllExamResults(studentId);
                CertificateStatistics stats = calculateCertificateStatistics(results, studentId, studentName);
                
                Dialog<Void> dialog = new Dialog<>();
                dialog.setTitle("Academic Progress Tracker");
                
                VBox content = new VBox(15);
                content.setPadding(new Insets(20));
                
                Label title = new Label("📚 Academic Progress - Year " + currentYear);
                title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
                
                ProgressBar progressBar = new ProgressBar((double) completedExams / requiredExams);
                progressBar.setPrefWidth(300);
                
                Label progressText = new Label(
                    String.format("Exams: %d/%d (%.0f%%)", 
                        completedExams, requiredExams, 
                        ((double) completedExams / requiredExams) * 100)
                );
                
                Label performanceText = new Label(
                    String.format("Overall Performance: %.1f%% / 50%%", stats.overallPercentage)
                );
                
                String statusText = stats.eligibleForPromotion ? 
                    "✅ Ready for Promotion!" : 
                    "⏳ More requirements needed";
                Label statusLabel = new Label(statusText);
                statusLabel.setStyle(stats.eligibleForPromotion ? 
                    "-fx-text-fill: #27ae60; -fx-font-weight: bold;" :
                    "-fx-text-fill: #f39c12; -fx-font-weight: bold;");
                
                content.getChildren().addAll(title, progressBar, progressText, performanceText, statusLabel);
                
                dialog.getDialogPane().setContent(content);
                dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
                dialog.showAndWait();
            }
            
            conn.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private boolean createComprehensiveImageCertificate(File outputFile, int studentId, 
        String studentName, List<ExamResultSummary> examResults, CertificateStatistics stats) {
		    
		    try {
		        ImageView universityLogo = null;
		        try {
		            File imageFile = new File("image.png");
		            if (imageFile.exists()) {
		                Image image = new Image(imageFile.toURI().toString());
		                universityLogo = new ImageView(image);
		                universityLogo.setFitWidth(200);
		                universityLogo.setFitHeight(100);
		                universityLogo.setPreserveRatio(true);
		            }
		            int programYears = getProgramDuration(stats.department);
		            String programType = (programYears == 5) ? "5-Year" : "4-Year";
		            
		            Label programInfo = new Label(programType + " Undergraduate Program");
		            programInfo.setStyle("-fx-font-size: 14px; -fx-text-fill: #7f8c8d;");
		        } catch (Exception e) {
		            System.err.println("Logo image not found: " + e.getMessage());
		        }
		        
		        VBox certificateLayout = new VBox(15);
		        certificateLayout.setStyle("-fx-padding: 30; -fx-background-color: white; " +
		                                 "-fx-border-color: #9b59b6; -fx-border-width: 5;");
		        certificateLayout.setPrefWidth(800);
		        
		        HBox headerBox = new HBox(20);
		        headerBox.setAlignment(javafx.geometry.Pos.CENTER);
		        
		        if (universityLogo != null) {
		            headerBox.getChildren().add(universityLogo);
		        }
		        
		        
		        VBox progressBox = new VBox(10);
		        progressBox.setStyle("-fx-padding: 15; -fx-background-color: white; " +
		                            "-fx-border-color: #ddd; -fx-border-width: 1; -fx-border-radius: 5;");
		        
		        Label progressTitle = new Label("ACADEMIC PROGRESS TRACKING");
		        progressTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
		        
		        GridPane progressGrid = new GridPane();
		        progressGrid.setHgap(20);
		        progressGrid.setVgap(8);
		        progressGrid.setPadding(new javafx.geometry.Insets(10, 20, 10, 20));
		        
		        addProgressRow(progressGrid, 0, "Current Academic Year:", "Year " + stats.currentAcademicYear);
		        addProgressRow(progressGrid, 1, "Department Requirements:", 
		            stats.requiredExamsThisYear + " exams needed for promotion");
		        addProgressRow(progressGrid, 2, "Exams Completed:", 
		            stats.completedExamsThisYear + " / " + stats.requiredExamsThisYear);
		        
		        double progressPercentage = (double) stats.completedExamsThisYear / stats.requiredExamsThisYear * 100;
		        addProgressRow(progressGrid, 3, "Exam Completion:", 
		            String.format("%.0f%%", Math.min(100, progressPercentage)));
		        
		        addProgressRow(progressGrid, 4, "Performance Requirement:", 
		            String.format("%.1f%% / 50%%", stats.overallPercentage));
		        
		        String promotionStatus = stats.eligibleForPromotion ? 
		            "✅ ELIGIBLE FOR PROMOTION" : "⏳ REQUIREMENTS PENDING";
		        addProgressRowWithColor(progressGrid, 5, "Promotion Status:", 
		            promotionStatus, stats.eligibleForPromotion ? "#27ae60" : "#f39c12");
		        
		        progressBox.getChildren().addAll(progressTitle, progressGrid);
		        certificateLayout.getChildren().add(progressBox);
		        
		        
		        VBox headerText = new VBox(5);
		        headerText.setAlignment(javafx.geometry.Pos.CENTER);
		        
		        Label universityName = new Label("DEBRE BERHAN UNIVERSITY");
		        universityName.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; " +
		                              "-fx-text-fill: #2c3e50;");
		        
		        Label certificateTitle = new Label("COMPREHENSIVE EXAM RESULTS CERTIFICATE");
		        certificateTitle.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; " +
		                                "-fx-text-fill: #2c3e50;");
		        
		        headerText.getChildren().addAll(universityName, certificateTitle);
		        headerBox.getChildren().add(headerText);
		        
		        certificateLayout.getChildren().add(headerBox);
		        
		        Separator titleSeparator = new Separator();
		        titleSeparator.setPrefWidth(600);
		        titleSeparator.setStyle("-fx-background-color: #9b59b6; -fx-padding: 2 0 2 0;");
		        certificateLayout.getChildren().add(titleSeparator);
		        
		        VBox studentInfoBox = new VBox(10);
		        studentInfoBox.setStyle("-fx-padding: 15; -fx-background-color: white; " +
		                              "-fx-border-color: #ddd; -fx-border-width: 1; -fx-border-radius: 5;");
		        
		        Label infoTitle = new Label("STUDENT INFORMATION");
		        infoTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
		        
		     // Add this in the certificate layout section (after student info box)
		        VBox courseCompletionBox = new VBox(10);
		        courseCompletionBox.setStyle("-fx-padding: 15; -fx-background-color: white; " +
		                                    "-fx-border-color: #ddd; -fx-border-width: 1; -fx-border-radius: 5;");

		        Label courseTitle = new Label("COURSE COMPLETION STATUS");
		        courseTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

		        // Get course completion data
		        List<CourseCompletion> completedCourses = getCompletedCourses(studentId);
		        GridPane courseGrid = new GridPane();
		        courseGrid.setHgap(20);
		        courseGrid.setVgap(8);
		        courseGrid.setPadding(new Insets(10, 20, 10, 20));

		        int row = 0;
		        for (CourseCompletion course : completedCourses) {
		            addInfoRow(courseGrid, row, course.courseName, 
		                       String.format("Completed: %s | Score: %.1f%%", 
		                                     course.completionDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
		                                     course.percentage));
		            row++;
		        }

		        // Add requirement status
		        addInfoRow(courseGrid, row, "Requirement Status:", 
		                   completedCourses.size() + "/6 courses completed " +
		                   (completedCourses.size() >= 6 ? "✓" : "✗"));

		        courseCompletionBox.getChildren().addAll(courseTitle, courseGrid);
		        certificateLayout.getChildren().add(courseCompletionBox);
		        
		        GridPane infoGrid = new GridPane();
		        infoGrid.setHgap(20);
		        infoGrid.setVgap(8);
		        infoGrid.setPadding(new javafx.geometry.Insets(10, 20, 10, 20));
		        
		        addInfoRow(infoGrid, 0, "Full Name:", stats.fullName.toUpperCase());
		        addInfoRow(infoGrid, 1, "Student ID:", "DBU/" + studentId + "/15");
		        addInfoRow(infoGrid, 2, "Department:", stats.department);
		        addInfoRow(infoGrid, 3, "Current Academic Year:", "Year " + stats.currentAcademicYear);
		        addInfoRow(infoGrid, 4, "Overall Result:", stats.passedOverall ? "PASS" : "FAIL");
		        addInfoRow(infoGrid, 5, "Next Academic Year:", 
		                   stats.passedOverall ? "Year " + stats.nextAcademicYear : "Remain in Year " + stats.currentAcademicYear);
		        
		        studentInfoBox.getChildren().addAll(infoTitle, infoGrid);
		        certificateLayout.getChildren().add(studentInfoBox);
		        
		        VBox statsBox = new VBox(10);
		        statsBox.setStyle("-fx-padding: 15; -fx-background-color: white; " +
		                        "-fx-border-color: #ddd; -fx-border-width: 1; -fx-border-radius: 5;");
		        
		        Label statsTitle = new Label("OVERALL PERFORMANCE SUMMARY");
		        statsTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
		        
		        GridPane statsGrid = new GridPane();
		        statsGrid.setHgap(20);
		        statsGrid.setVgap(8);
		        statsGrid.setPadding(new javafx.geometry.Insets(10, 20, 10, 20));
		        
		        addStatRow(statsGrid, 0, "Total Exams Taken:", String.valueOf(stats.totalExams));
		        addStatRow(statsGrid, 1, "Total Score:", 
		            String.format("%.1f/%.0f", stats.totalScore, (double)stats.totalPossibleMarks));
		        addStatRow(statsGrid, 2, "Overall Average Score:", 
		            String.format("%.1f%%", stats.overallPercentage));
		        addStatRow(statsGrid, 3, "Average Score (by exam):", 
		            String.format("%.1f%%", stats.averageScore));
		        addStatRow(statsGrid, 4, "Highest Score:", 
		            String.format("%.1f%%", stats.highestScore));
		        addStatRow(statsGrid, 5, "Exams Passed:", 
		            stats.passedExams + " / " + stats.totalExams + 
		            " (" + String.format("%.1f", stats.passRate) + "%)");
		        addStatRow(statsGrid, 6, "Total Learning Time:", 
		            String.format("%.1f hours", stats.totalTimeHours));
		        addStatRow(statsGrid, 7, "Overall Status:", 
		            (stats.passedOverall ? "✅ PASS" : "❌ FAIL") + 
		            (stats.passedOverall ? " - Promoted to Year " + stats.nextAcademicYear : 
		                                   " - Must repeat Year " + stats.currentAcademicYear));
		        if (stats.passedOverall) {
		            addStatRowWithColor(statsGrid, 7, "Overall Status:", 
		                "✅ PASS - Promoted to Year " + stats.nextAcademicYear, "#27ae60");
		        } else {
		            addStatRowWithColor(statsGrid, 7, "Overall Status:", 
		                "❌ FAIL - Must repeat Year " + stats.currentAcademicYear, "#e74c3c");
		        }
		        
		        statsBox.getChildren().addAll(statsTitle, statsGrid);
		        certificateLayout.getChildren().add(statsBox);
		        
		        VBox resultsBox = new VBox(10);
		        resultsBox.setStyle("-fx-padding: 15; -fx-background-color: white; " +
		                          "-fx-border-color: #ddd; -fx-border-width: 1; -fx-border-radius: 5;");
		        
		        Label resultsTitle = new Label("DETAILED EXAM RESULTS");
		        resultsTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
		        
		        VBox tableBox = new VBox(5);
		        tableBox.setPadding(new javafx.geometry.Insets(10));
		        
		        HBox headerRow = new HBox();
		        headerRow.setStyle("-fx-background-color: #3498db; -fx-padding: 10; -fx-border-radius: 5 5 0 0;");
		        
		        Label examHeader = new Label("Exam");
		        examHeader.setStyle("-fx-font-weight: bold; -fx-text-fill: white; -fx-pref-width: 250;");
		        
		        Label dateHeader = new Label("Date");
		        dateHeader.setStyle("-fx-font-weight: bold; -fx-text-fill: white; -fx-pref-width: 80;");
		        
		        Label scoreHeader = new Label("Score");
		        scoreHeader.setStyle("-fx-font-weight: bold; -fx-text-fill: white; -fx-pref-width: 80;");
		        
		        Label percentHeader = new Label("%");
		        percentHeader.setStyle("-fx-font-weight: bold; -fx-text-fill: white; -fx-pref-width: 60;");
		        
		        Label statusHeader = new Label("Status");
		        statusHeader.setStyle("-fx-font-weight: bold; -fx-text-fill: white; -fx-pref-width: 80;");
		        
		        Label timeHeader = new Label("Time");
		        timeHeader.setStyle("-fx-font-weight: bold; -fx-text-fill: white; -fx-pref-width: 100;");
		        
		        headerRow.getChildren().addAll(examHeader, dateHeader, scoreHeader, 
		                                     percentHeader, statusHeader, timeHeader);
		        tableBox.getChildren().add(headerRow);
		        
		        int rowNumber = 0;
		        for (ExamResultSummary result : examResults) {
		            HBox row1 = new HBox();
		            row1.setStyle(rowNumber % 2 == 0 ? 
		                "-fx-background-color: #f8f9fa; -fx-padding: 8; -fx-border-color: #eee; -fx-border-width: 0 0 1 0;" :
		                "-fx-background-color: white; -fx-padding: 8; -fx-border-color: #eee; -fx-border-width: 0 0 1 0;");
		            
		            String examTitle = result.examTitle;
		            if (examTitle.length() > 30) {
		                examTitle = examTitle.substring(0, 27) + "...";
		            }
		            Label examLabel = new Label(examTitle);
		            examLabel.setPrefWidth(250);
		            
		            Label dateLabel2 = new Label(result.examDate.toString());
		            dateLabel2.setPrefWidth(80);
		            
		            String scoreText = String.format("%.1f/%d", result.score, result.totalMarks);
		            Label scoreLabel = new Label(scoreText);
		            scoreLabel.setPrefWidth(80);
		            
		            Label percentLabel = new Label(String.format("%.1f%%", result.percentage));
		            percentLabel.setPrefWidth(60);
		            if (result.percentage >= 80) {
		                percentLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #27ae60;");
		            } else if (result.percentage >= 60) {
		                percentLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #f39c12;");
		            } else {
		                percentLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #e74c3c;");
		            }
		            
		            Label statusLabel = new Label(result.status);
		            statusLabel.setPrefWidth(80);
		            if ("Pass".equals(result.status)) {
		                statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #27ae60;");
		            } else {
		                statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #e74c3c;");
		            }
		            
		            String timeText = formatTime(result.timeTakenSeconds);
		            Label timeLabel = new Label(timeText);
		            timeLabel.setPrefWidth(100);
		            
		            row1.getChildren().addAll(examLabel, dateLabel2, scoreLabel, 
		                                   percentLabel, statusLabel, timeLabel);
		            tableBox.getChildren().add(row1);
		            rowNumber++;
		        }
		        
		        resultsBox.getChildren().addAll(resultsTitle, tableBox);
		        certificateLayout.getChildren().add(resultsBox);
		        
		        
		        VBox footerBox = new VBox(10);
		        footerBox.setStyle("-fx-padding: 20; -fx-background-color: #2c3e50; -fx-border-radius: 0 0 5 5;");
		        footerBox.setAlignment(javafx.geometry.Pos.CENTER);
		        
		        Label footerText = new Label("E-LEARNING QUIZ SYSTEM - DEBRE BERHAN UNIVERSITY");
		        footerText.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: white;");
		        
		        Label evaluationNote = new Label("Evaluation: " + 
		            (stats.passedOverall ? 
		                "Student has successfully completed all requirements and is promoted." :
		                "Student must repeat the academic year to improve performance."));
		        evaluationNote.setStyle("-fx-font-size: 12px; -fx-text-fill: #bdc3c7; -fx-font-style: italic;");
		        evaluationNote.setWrapText(true);
		        evaluationNote.setMaxWidth(700);
		        evaluationNote.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
		        
		        Label certId = new Label("Certificate ID: DBU-CERT-" + studentId + "-" + 
		            System.currentTimeMillis());
		        certId.setStyle("-fx-font-size: 12px; -fx-text-fill: #bdc3c7;");
		        
		        Label generatedDate = new Label("Generated on: " + 
		            java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
		        generatedDate.setStyle("-fx-font-size: 12px; -fx-text-fill: #bdc3c7;");
		        
		        footerBox.getChildren().addAll(footerText, evaluationNote, certId, generatedDate);
		        certificateLayout.getChildren().add(footerBox);
		        
		        javafx.scene.Scene scene = new javafx.scene.Scene(certificateLayout);
		        certificateLayout.applyCss();
		        certificateLayout.layout();
		        
		        WritableImage image = certificateLayout.snapshot(null, null);
		        
		        BufferedImage bufferedImage = SwingFXUtils.fromFXImage(image, null);
		        ImageIO.write(bufferedImage, "PNG", outputFile);
		        
		        return true;
		        
		    } catch (Exception e) {
		        e.printStackTrace();
		        return false;
		    }
	}

    private class CourseCompletion {
        String courseName;
        LocalDate completionDate;
        double percentage;
        
        CourseCompletion(String courseName, LocalDate completionDate, double percentage) {
            this.courseName = courseName;
            this.completionDate = completionDate;
            this.percentage = percentage;
        }
    }

    private List<CourseCompletion> getCompletedCourses(int studentId) {
        List<CourseCompletion> courses = new ArrayList<>();
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = """
                SELECT c.course_name, cc.completion_date, cc.percentage
                FROM course_completion cc
                JOIN courses c ON cc.course_id = c.course_id
                WHERE cc.student_id = ? 
                AND cc.status = 'completed'
                AND cc.certificate_eligible = TRUE
                ORDER BY cc.completion_date DESC
                """;
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                CourseCompletion course = new CourseCompletion(
                    rs.getString("course_name"),
                    rs.getDate("completion_date").toLocalDate(),
                    rs.getDouble("percentage")
                );
                courses.add(course);
            }
            
            conn.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        
        return courses;
    }
    
    private int getProgramDuration(String department) {
        if (department == null) return 4;
        String dept = department.toUpperCase().trim();
        return (dept.contains("SE") || dept.contains("SOFTWARE")) ? 5 : 4;
    }
	 private void addInfoRow(GridPane grid, int row, String label, String value) {
	    Label labelControl = new Label(label);
	    labelControl.setStyle("-fx-font-weight: bold; -fx-min-width: 150;");
	    
	    Label valueControl = new Label(value);
	    valueControl.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50;");
	    
	    grid.add(labelControl, 0, row);
	    grid.add(valueControl, 1, row);
	}

	private void addStatRowWithColor(GridPane grid, int row, String label, String value, String color) {
	    Label labelControl = new Label(label);
	    labelControl.setStyle("-fx-font-weight: bold; -fx-min-width: 180;");
	    
	    Label valueControl = new Label(value);
	    valueControl.setStyle("-fx-font-weight: bold; -fx-text-fill: " + color + ";");
	    
	    grid.add(labelControl, 0, row);
	    grid.add(valueControl, 1, row);
	}

    private void addStatRow(GridPane grid, int row, String label, String value) {
        Label labelControl = new Label(label);
        labelControl.setStyle("-fx-font-weight: bold; -fx-min-width: 150;");
        
        Label valueControl = new Label(value);
        valueControl.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        
        grid.add(labelControl, 0, row);
        grid.add(valueControl, 1, row);
    }

    private List<ExamResultSummary> getAllExamResults(int studentId) {
        List<ExamResultSummary> results = new ArrayList<>();
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = """
                SELECT 
                    r.exam_id, e.exam_title, r.score, e.total_marks,
                    r.percentage, r.status, r.end_time, r.time_taken_seconds
                FROM results r
                JOIN exams e ON r.exam_id = e.exam_id
                WHERE r.student_id = ?
                AND r.status IN ('Pass', 'Fail')
                AND r.end_time IS NOT NULL
                ORDER BY r.end_time DESC
                """;
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                ExamResultSummary result = new ExamResultSummary();
                result.examId = rs.getInt("exam_id");
                result.examTitle = rs.getString("exam_title");
                result.score = rs.getDouble("score");
                result.totalMarks = rs.getInt("total_marks");
                result.percentage = rs.getDouble("percentage");
                result.status = rs.getString("status");
                result.examDate = rs.getTimestamp("end_time").toLocalDateTime().toLocalDate();
                result.timeTakenSeconds = rs.getLong("time_taken_seconds");
                
                results.add(result);
            }
            
            conn.close();
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
        
        return results;
    }

    private CertificateStatistics calculateCertificateStatistics(List<ExamResultSummary> results, 
        int studentId, String studentName) {
		    CertificateStatistics stats = new CertificateStatistics();
		    stats.totalExams = results.size();
		    
		    double totalPercentage = 0;
		    double totalScore = 0;
		    int totalPossibleMarks = 0;
		    double highestPercentage = 0;
		    long totalTimeSeconds = 0;
		    
		    for (ExamResultSummary result : results) {
		        totalPercentage += result.percentage;
		        totalScore += result.score;
		        totalPossibleMarks += result.totalMarks;
		        highestPercentage = Math.max(highestPercentage, result.percentage);
		        totalTimeSeconds += result.timeTakenSeconds;
		        
		        if ("Pass".equals(result.status)) {
		            stats.passedExams++;
		        }
		    }
		    stats.completedCourses = getCompletedCoursesCount(studentId);
		    stats.meetsCourseRequirement = stats.completedCourses >= 6;
		    
		    boolean meetsPerformanceRequirement = stats.overallPercentage >= 50;
		    
		    stats.eligibleForPromotion = meetsPerformanceRequirement && 
		                                 stats.meetsExamCountRequirement && 
		                                 stats.meetsCourseRequirement;
		    
		    stats.totalScore = totalScore;
		    stats.totalPossibleMarks = totalPossibleMarks;
		    stats.averageScore = results.isEmpty() ? 0 : totalPercentage / results.size();
		    stats.overallPercentage = totalPossibleMarks > 0 ? (totalScore / totalPossibleMarks) * 100 : 0;
		    
//		    boolean meetsPerformanceRequirement = stats.overallPercentage >= 50;
		    
		    stats.highestScore = highestPercentage;
		    stats.passRate = results.isEmpty() ? 0 : (double) stats.passedExams / results.size() * 100;
		    stats.totalTimeHours = totalTimeSeconds / 3600.0;
		    
		    try {
		        Connection conn = DatabaseConnection.getConnection();
		        String sql = "SELECT department, academic_year, first_name, last_name FROM users WHERE user_id = ?";
		        PreparedStatement pstmt = conn.prepareStatement(sql);
		        pstmt.setInt(1, studentId);
		        ResultSet rs = pstmt.executeQuery();
		        
		        if (rs.next()) {
		            stats.department = rs.getString("department");
		            stats.currentAcademicYear = rs.getInt("academic_year");
		            stats.nextAcademicYear = stats.currentAcademicYear + 1;
		            stats.fullName = rs.getString("first_name") + " " + rs.getString("last_name");
		            
		            // Get number of exams completed in current academic year
		            stats.completedExamsThisYear = getExamsCompletedInCurrentYear(studentId, stats.currentAcademicYear);
		            
		            // Get required exam count for current year
		            stats.requiredExamsThisYear = getRequiredExamCountForYear(
		                stats.currentAcademicYear, 
		                stats.department
		            );
		            
		            // Check if student meets exam count requirement
		            stats.meetsExamCountRequirement = stats.completedExamsThisYear >= stats.requiredExamsThisYear;
		            
		            // Eligible for promotion if both criteria are met
		            stats.eligibleForPromotion = meetsPerformanceRequirement && stats.meetsExamCountRequirement;
		            
		            System.out.println("[DEBUG] Academic Progress Check:");
		            System.out.println("  Student: " + stats.fullName);
		            System.out.println("  Current Year: " + stats.currentAcademicYear);
		            System.out.println("  Department: " + stats.department);
		            System.out.println("  Completed Exams: " + stats.completedExamsThisYear + "/" + stats.requiredExamsThisYear);
		            System.out.println("  Performance: " + stats.overallPercentage + "% (Required: 50%)");
		            System.out.println("  Meets Exam Count: " + stats.meetsExamCountRequirement);
		            System.out.println("  Meets Performance: " + meetsPerformanceRequirement);
		            System.out.println("  Eligible for Promotion: " + stats.eligibleForPromotion);
		        }
		        conn.close();
		    } catch (SQLException e) {
		        stats.department = "Not Specified";
		        stats.currentAcademicYear = 1;
		        stats.nextAcademicYear = 2;
		        stats.fullName = studentName;
		        stats.completedExamsThisYear = 0;
		        stats.requiredExamsThisYear = 6; // Default
		        stats.meetsExamCountRequirement = false;
		        stats.eligibleForPromotion = false;
		    }
		    
		    stats.passedOverall = meetsPerformanceRequirement;
		    
		    return stats;
		}

    private String formatTime(long seconds) {
        if (seconds < 60) {
            return seconds + " sec";
        } else if (seconds < 3600) {
            long minutes = seconds / 60;
            long secs = seconds % 60;
            return minutes + " min " + secs + " sec";
        } else {
            long hours = seconds / 3600;
            long minutes = (seconds % 3600) / 60;
            return hours + " hr " + minutes + " min";
        }
    }

    private void showCertificateSuccess(File file) {
        Alert successAlert = new Alert(Alert.AlertType.INFORMATION);
        successAlert.setTitle("Certificate Generated");
        successAlert.setHeaderText("✅ Comprehensive Certificate Saved");
        successAlert.setContentText("Certificate image has been saved to:\n\n" +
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
    }

    private void logCertificateDownload(int studentId, String fileName) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "INSERT INTO certificate_logs (student_id, certificate_type, file_name, download_date) " +
                        "VALUES (?, 'COMPREHENSIVE', ?, NOW())";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            pstmt.setString(2, fileName);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            
        }
    }

    
    
    @FXML
    private void handleDownloadAllCertificates() {
        try {
            int studentId = SessionManager.getInstance().getUserId();
            String studentName = SessionManager.getInstance().getCurrentUser().getFullName();
            
            // Check if student has completed at least 6 courses
            if (!checkCertificateEligibility(studentId)) {
                String progressInfo = getCertificateProgress(studentId);
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("Certificate Not Available");
                alert.setHeaderText("Requirements Not Met");
                alert.setContentText(
                    "You must complete at least 6 courses to download certificates.\n\n" +
                    progressInfo + "\n\n" +
                    "Please complete more courses and try again."
                );
                alert.showAndWait();
                return;
            }
            
            Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
            confirmAlert.setTitle("Generate Comprehensive Certificate");
            confirmAlert.setHeaderText("Download Certificate with All Exam Results");
            confirmAlert.setContentText("This will create a PNG image certificate containing:\n" +
                    "• All your exam results (both passed and failed)\n" +
                    "• Overall statistics\n" +
                    "• Performance analysis\n\n" +
                    "You have attempted the required 6 exams.\n" +
                    "Generate certificate now?");
            
            confirmAlert.showAndWait().ifPresent(response -> {
                if (response == ButtonType.OK) {
                    downloadComprehensiveImageCertificate(studentId, studentName);
                }
            });
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to generate certificate: " + e.getMessage());
        }
    }
  
    private boolean checkCertificateEligibility(int studentId) {
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        
	        // Count all exams taken (both passed and failed)
	        String sql = """
	            SELECT COUNT(DISTINCT r.exam_id) as attempted_exams
	            FROM results r
	            WHERE r.student_id = ? 
	            AND r.status IN ('Pass', 'Fail')
	            AND r.end_time IS NOT NULL
	            """;
	        
	        PreparedStatement pstmt = conn.prepareStatement(sql);
	        pstmt.setInt(1, studentId);
	        ResultSet rs = pstmt.executeQuery();
	        
	        if (rs.next()) {
	            int attemptedExams = rs.getInt("attempted_exams");
	            return attemptedExams >= 6; // Allow download after 6 exam attempts
	        }
	        
	        conn.close();
	    } catch (SQLException e) {
	        e.printStackTrace();
	    }
	    return false;
	}

    private String getCertificateProgress(int studentId) {
		    StringBuilder progress = new StringBuilder();
		    
		    try {
		        Connection conn = DatabaseConnection.getConnection();
		        
		        // Get attempted exams count (both passed and failed)
		        String sql = """
		            SELECT 
		                COUNT(DISTINCT r.exam_id) as attempted_exams,
		                GROUP_CONCAT(DISTINCT e.exam_title SEPARATOR ', ') as exam_titles
		            FROM results r
		            JOIN exams e ON r.exam_id = e.exam_id
		            WHERE r.student_id = ? 
		            AND r.status IN ('Pass', 'Fail')
		            AND r.end_time IS NOT NULL
		            """;
		        
		        PreparedStatement pstmt = conn.prepareStatement(sql);
		        pstmt.setInt(1, studentId);
		        ResultSet rs = pstmt.executeQuery();
		        
		        if (rs.next()) {
		            int attempted = rs.getInt("attempted_exams");
		            String examTitles = rs.getString("exam_titles");
		            
		            progress.append("Exams Attempted: ").append(attempted).append("/6\n");
		            
		            if (attempted < 6) {
		                progress.append("Exams Needed: ").append(6 - attempted).append(" more\n");
		            }
		            
		            if (examTitles != null && !examTitles.isEmpty()) {
		                progress.append("Exams Taken: ").append(examTitles);
		            }
		        }
		        
		        conn.close();
		    } catch (SQLException e) {
		        progress.append("Unable to retrieve progress information");
		        e.printStackTrace();
		    }
		    
		    return progress.toString();
		}

	   @FXML
	private void showCertificateEligibilityDialog() {
	    int studentId = SessionManager.getInstance().getUserId();
	    String studentName = SessionManager.getInstance().getCurrentUser().getFullName();
	    
	    boolean isEligible = checkCertificateEligibility(studentId);
	    String progressInfo = getCertificateProgress(studentId);
	    
	    Alert alert = new Alert(Alert.AlertType.INFORMATION);
	    alert.setTitle("Certificate Eligibility Status");
	    alert.setHeaderText(isEligible ? "✅ Eligible for Certificates" : "⏳ Requirements Pending");
	    
	    VBox content = new VBox(10);
	    content.setPadding(new Insets(15));
	    
	    Label statusLabel = new Label(isEligible ? 
	        "You have completed the required 6+ courses!" : 
	        "You need to complete more courses.");
	    statusLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
	    
	    TextArea progressArea = new TextArea(progressInfo);
	    progressArea.setEditable(false);
	    progressArea.setPrefRowCount(4);
	    progressArea.setStyle("-fx-font-family: monospace; -fx-background-color: #f8f9fa;");
	    
	    Label requirementsLabel = new Label("Requirements:");
	    requirementsLabel.setStyle("-fx-font-weight: bold;");
	    
	    Label req1 = new Label("• Complete at least 6 courses");
	    Label req2 = new Label("• Pass all courses (≥60%)");
	    
	    content.getChildren().addAll(statusLabel, progressArea, requirementsLabel, req1, req2);
	    
	    alert.getDialogPane().setContent(content);
	    alert.showAndWait();
	}
    
    @FXML
    private void handleChangePassword() {
        Dialog<Pair<String, String>> dialog = new Dialog<>();
        dialog.setTitle("Change Password and Username");
        
        ButtonType changeButton = new ButtonType("Change", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(changeButton, ButtonType.CANCEL);
        
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20, 150, 10, 10));
        
        PasswordField currentPassword = new PasswordField();
        currentPassword.setPromptText("Current Password");
        TextField newUsername = new TextField();
        newUsername.setPromptText("New Username (4-8 chars)");
        PasswordField newPassword = new PasswordField();
        newPassword.setPromptText("New Password (4-8 chars)");
        PasswordField confirmPassword = new PasswordField();
        confirmPassword.setPromptText("Confirm New Password");
        
        grid.add(new Label("Current Password:"), 0, 0);
        grid.add(currentPassword, 1, 0);
        grid.add(new Label("New Username:"), 0, 1);
        grid.add(newUsername, 1, 1);
        grid.add(new Label("New Password:"), 0, 2);
        grid.add(newPassword, 1, 2);
        grid.add(new Label("Confirm:"), 0, 3);
        grid.add(confirmPassword, 1, 3);
        
        dialog.getDialogPane().setContent(grid);
        
        // Validate and save
        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == changeButton) {
                try {
                    Connection conn = DatabaseConnection.getConnection();
                    int userId = SessionManager.getInstance().getUserId();
                    
                    // Verify current password
                    String verifySql = "SELECT password, username FROM users WHERE user_id = ?";
                    PreparedStatement verifyStmt = conn.prepareStatement(verifySql);
                    verifyStmt.setInt(1, userId);
                    ResultSet rs = verifyStmt.executeQuery();
                    
                    if (rs.next()) {
                        String storedPassword = rs.getString("password");
                        String currentUsername = rs.getString("username");
                        
                        if (!storedPassword.equals(currentPassword.getText())) {
                            showAlert("Error", "Current password is incorrect!");
                            return null;
                        }
                        
                        // Validate new username if provided
                        if (!newUsername.getText().isEmpty()) {
                            if (!Validation.isValidUsername(newUsername.getText())) {
                                showAlert("Error", "Username must be 4-8 characters!");
                                return null;
                            }
                            
                            // Check if username already exists
                            String checkSql = "SELECT COUNT(*) FROM users WHERE username = ? AND user_id != ?";
                            PreparedStatement checkStmt = conn.prepareStatement(checkSql);
                            checkStmt.setString(1, newUsername.getText());
                            checkStmt.setInt(2, userId);
                            ResultSet checkRs = checkStmt.executeQuery();
                            if (checkRs.next() && checkRs.getInt(1) > 0) {
                                showAlert("Error", "Username already exists!");
                                return null;
                            }
                        }
                        
                        // Validate new password if provided
                        if (!newPassword.getText().isEmpty()) {
                            if (!Validation.isValidPassword(newPassword.getText())) {
                                showAlert("Error", "Password must be 4-8 characters (letters/numbers only)!");
                                return null;
                            }
                            
                            if (!newPassword.getText().equals(confirmPassword.getText())) {
                                showAlert("Error", "Passwords don't match!");
                                return null;
                            }
                        }
                        
                        // Update database
                        StringBuilder updateSql = new StringBuilder("UPDATE users SET ");
                        List<Object> params = new ArrayList<>();
                        
                        if (!newUsername.getText().isEmpty()) {
                            updateSql.append("username = ?, ");
                            params.add(newUsername.getText());
                        }
                        
                        if (!newPassword.getText().isEmpty()) {
                            updateSql.append("password = ?, ");
                            params.add(newPassword.getText());
                        }
                        
                        // Remove trailing comma and space
                        updateSql.setLength(updateSql.length() - 2);
                        updateSql.append(" WHERE user_id = ?");
                        params.add(userId);
                        
                        PreparedStatement updateStmt = conn.prepareStatement(updateSql.toString());
                        for (int i = 0; i < params.size(); i++) {
                            updateStmt.setObject(i + 1, params.get(i));
                        }
                        
                        int rowsUpdated = updateStmt.executeUpdate();
                        if (rowsUpdated > 0) {
                            // Update session if username changed
                            if (!newUsername.getText().isEmpty()) {
                                SessionManager.getInstance().getCurrentUser().setUsername(newUsername.getText());
                            }
                            return new Pair<>("Success", "Profile updated successfully!");
                        }
                    }
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
            return null;
        });
        
        Optional<Pair<String, String>> result = dialog.showAndWait();
        result.ifPresent(pair -> showAlert(pair.getKey(), pair.getValue()));
    
    }
    private int getStudentAcademicYear() {
            try {
                Connection conn = DatabaseConnection.getConnection();
                String sql = "SELECT academic_year FROM users WHERE user_id = ?";
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, SessionManager.getInstance().getUserId());
                ResultSet rs = pstmt.executeQuery();
                
                if (rs.next()) {
                    int year = rs.getInt("academic_year");
                    return (year > 0) ? year : 1; // Default to 1 if not set
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
            return 1;
        }
    private void updateStudentAcademicYear(int studentId, boolean passedOverall) {
    if (!passedOverall) {
        return; 
        }
    
    try {
        Connection conn = DatabaseConnection.getConnection();
        
        String getYearSql = "SELECT academic_year FROM users WHERE user_id = ?";
        PreparedStatement getStmt = conn.prepareStatement(getYearSql);
        getStmt.setInt(1, studentId);
        ResultSet rs = getStmt.executeQuery();
        
        int currentYear = 1;
        if (rs.next()) {
            currentYear = rs.getInt("academic_year");
        }
        
        String updateSql = "UPDATE users SET academic_year = ? WHERE user_id = ?";
        PreparedStatement updateStmt = conn.prepareStatement(updateSql);
        updateStmt.setInt(1, currentYear + 1);
        updateStmt.setInt(2, studentId);
        
        int rowsUpdated = updateStmt.executeUpdate();
        
        if (rowsUpdated > 0) {
            System.out.println("[DEBUG] Updated academic year for student " + studentId + 
                             " from " + currentYear + " to " + (currentYear + 1));
            
            String logSql = "INSERT INTO academic_promotions (student_id, old_year, new_year, promotion_date) " +
                           "VALUES (?, ?, ?, NOW())";
            PreparedStatement logStmt = conn.prepareStatement(logSql);
            logStmt.setInt(1, studentId);
            logStmt.setInt(2, currentYear);
            logStmt.setInt(3, currentYear + 1);
            logStmt.executeUpdate();
            
        }
        
        conn.close();
        
    } catch (SQLException e) {
        System.err.println("[ERROR] Failed to update academic year: " + e.getMessage());
        e.printStackTrace();
    }
   }

	private void processGraduationForStudent(int studentId, String department, 
                                        int academicYear, String studentName) {
		    try {
		        int currentYear = academicYear;
		        int maxYear = getMaxAcademicYearForDepartment(department);
		        int nextYear = Math.min(currentYear + 1, maxYear);
		        
		        boolean hasCompleted6Courses = checkCertificateEligibility(studentId);
		        
		        List<ExamResultSummary> results = getAllExamResults(studentId);
		        CertificateStatistics stats = calculateCertificateStatistics(results, studentId, studentName);
		        
		        System.out.println("[INFO] Processing academic progression for: " + studentName);
		        System.out.println("  Department: " + department);
		        System.out.println("  Current Year: " + currentYear);
		        System.out.println("  Completed Exams: " + stats.completedExamsThisYear + "/" + stats.requiredExamsThisYear);
		        System.out.println("  Completed Courses (for certificate): " + (hasCompleted6Courses ? "6+" : "Less than 6"));
		        System.out.println("  Overall Performance: " + stats.overallPercentage + "%");
		        System.out.println("  Eligible for Promotion: " + stats.eligibleForPromotion);
		        
		        boolean canUpdateAcademicYear = stats.eligibleForPromotion && hasCompleted6Courses;
		        
		        Platform.runLater(() -> {
		            if (currentYear >= maxYear && stats.eligibleForPromotion && hasCompleted6Courses) {
		               Alert alert = new Alert(Alert.AlertType.INFORMATION);
		                alert.setTitle("🎓 Graduation Eligible");
		                alert.setHeaderText("Congratulations " + studentName + "!");
		                alert.setContentText(
		                    "Based on your exam results and course completion:\n\n" +
		                    "• Department: " + getDepartmentFullName(department) + "\n" +
		                    "• Academic Year: " + currentYear + "\n" +
		                    "• Exams Completed: " + stats.completedExamsThisYear + "/" + stats.requiredExamsThisYear + "\n" +
		                    "• Courses Completed: 6+ (Required for promotion)\n" +
		                    "• Overall Performance: " + String.format("%.1f", stats.overallPercentage) + "%\n" +
		                    "• Status: ✅ ELIGIBLE FOR GRADUATION\n\n" +
		                    "You have completed all requirements for graduation.\n" +
		                    "Please contact your department for graduation procedures."
		                );
		                alert.showAndWait();
		                
		                // Update academic year to indicate graduation
		                updateStudentAcademicYear(studentId, true);
		                
		            } else if (canUpdateAcademicYear) {
		                // Student is eligible for promotion to next year
		                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		                alert.setTitle("📚 Academic Promotion");
		                alert.setHeaderText("Promotion Available!");
		                alert.setContentText(
		                    "You have met all requirements for promotion:\n\n" +
		                    "✓ Completed " + stats.completedExamsThisYear + "/" + stats.requiredExamsThisYear + " exams\n" +
		                    "✓ Completed 6+ courses (Certificate requirement)\n" +
		                    "✓ Overall Performance: " + String.format("%.1f", stats.overallPercentage) + "% (Required: 50%)\n\n" +
		                    "Current: Year " + currentYear + "\n" +
		                    "Promote to: Year " + nextYear + "\n\n" +
		                    "Do you want to proceed with promotion?"
		                );
		                
		                Optional<ButtonType> result = alert.showAndWait();
		                if (result.isPresent() && result.get() == ButtonType.OK) {
		                    // Update academic year
		                    updateStudentAcademicYear(studentId, true);
		                    
		                    Alert successAlert = new Alert(Alert.AlertType.INFORMATION);
		                    successAlert.setTitle("Promotion Successful");
		                    successAlert.setHeaderText("Congratulations!");
		                    successAlert.setContentText(
		                        "You have been promoted to Year " + nextYear + "!\n\n" +
		                        "Requirements met:\n" +
		                        "• 6+ courses completed ✓\n" +
		                        "• Exam performance ≥50% ✓\n" +
		                        "• Required exams completed ✓\n\n" +
		                        "Your academic progress has been updated."
		                    );
		                    successAlert.showAndWait();
		                }
		                
		            } else {
		                // Student hasn't met all requirements
		                StringBuilder message = new StringBuilder();
		                message.append("You need to complete more requirements:\n\n");
		                
		                if (!stats.meetsExamCountRequirement) {
		                    int examsNeeded = stats.requiredExamsThisYear - stats.completedExamsThisYear;
		                    message.append("• Need " + examsNeeded + " more exam(s) (");
		                    message.append(stats.completedExamsThisYear + "/" + stats.requiredExamsThisYear + " completed)\n");
		                }
		                
		                if (stats.overallPercentage < 50) {
		                    double neededPercent = 50 - stats.overallPercentage;
		                    message.append("• Need " + String.format("%.1f", neededPercent) + "% higher overall score\n");
		                }
		                
		                if (!hasCompleted6Courses) {
		                    int completedCourses = getCompletedCoursesCount(studentId);
		                    message.append("• Need " + (6 - completedCourses) + " more course(s) (");
		                    message.append(completedCourses + "/6 completed for promotion)\n");
		                }
		                
		                message.append("\nCurrent Status: Year " + currentYear + "\n");
		                
		                Alert alert = new Alert(Alert.AlertType.INFORMATION);
		                alert.setTitle("Promotion Requirements");
		                alert.setHeaderText("More Requirements Needed");
		                alert.setContentText(message.toString());
		                alert.showAndWait();
		            }
		        });
		        
		    } catch (Exception e) {
		        e.printStackTrace();
		    }
		}
	private int getMaxAcademicYearForDepartment(String department) {
	    if (department == null) return 4;
	    
	    String dept = department.toUpperCase();
	    if (dept.contains("CS") || dept.contains("IS") || dept.contains("DS") || dept.contains("IT")) {
	        return 4; // 4-year programs for CS, IS, DS, IT
	    }
	    return 4; // Default to 4 years
	}

	
	private int getExamsCompletedInCurrentYear(int studentId, int currentAcademicYear) {
	    int completedExams = 0;
	    
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        
	        LocalDate academicYearStart = LocalDate.of(LocalDate.now().getYear(), 9, 1);
	        if (LocalDate.now().getMonthValue() < 9) {
	            academicYearStart = academicYearStart.minusYears(1);
	        }
	        
	        String sql = """
	            SELECT COUNT(DISTINCT r.exam_id) as exam_count
	            FROM results r
	            JOIN exams e ON r.exam_id = e.exam_id
	            WHERE r.student_id = ?
	            AND r.status IN ('Pass', 'Fail')
	            AND r.end_time >= ?
	            AND e.academic_year = ?
	            """;
	        
	        PreparedStatement pstmt = conn.prepareStatement(sql);
	        pstmt.setInt(1, studentId);
	        pstmt.setDate(2, Date.valueOf(academicYearStart));
	        pstmt.setInt(3, currentAcademicYear);
	        
	        ResultSet rs = pstmt.executeQuery();
	        if (rs.next()) {
	            completedExams = rs.getInt("exam_count");
	        }
	        
	        conn.close();
	    } catch (SQLException e) {
	        e.printStackTrace();
	    }
	    
	    return completedExams;
	}
	
	private void logAcademicProgression(int studentId, String department, int oldYear, 
	                                   int newYear, String studentName, Connection conn) {
	    try {
	        DatabaseMetaData metaData = conn.getMetaData();
	        ResultSet tables = metaData.getTables(null, null, "academic_progress", null);
	        boolean tableExists = tables.next();
	        tables.close();
	        
	        if (!tableExists) {
	            String createSql = """
	                CREATE TABLE IF NOT EXISTS academic_progress (
	                    progress_id INT AUTO_INCREMENT PRIMARY KEY,
	                    student_id INT NOT NULL,
	                    student_name VARCHAR(255),
	                    department VARCHAR(50),
	                    old_year INT,
	                    new_year INT,
	                    progress_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
	                    notes VARCHAR(500)
	                )
	                """;
	            Statement stmt = conn.createStatement();
	            stmt.execute(createSql);
	        }
	        
	        
	        String insertSql = """
	            INSERT INTO academic_progress 
	            (student_id, student_name, department, old_year, new_year, notes)
	            VALUES (?, ?, ?, ?, ?, ?)
	            """;
	        
	        PreparedStatement pstmt = conn.prepareStatement(insertSql);
	        pstmt.setInt(1, studentId);
	        pstmt.setString(2, studentName);
	        pstmt.setString(3, department);
	        pstmt.setInt(4, oldYear);
	        pstmt.setInt(5, newYear);
	        
	        String notes = (newYear >= 4) ? 
	            "Reached final year - eligible for graduation" : 
	            "Promoted to next academic year";
	        pstmt.setString(6, notes);
	        
	        pstmt.executeUpdate();
	        
	    } catch (SQLException e) {
	        System.err.println("[WARN] Could not log academic progress: " + e.getMessage());
	    }
	}

	private int getCompletedCoursesCount(int studentId) {
	    int completedCount = 0;
	    
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        String sql = """
	            SELECT COUNT(DISTINCT course_id) as completed_courses
	            FROM course_completion 
	            WHERE student_id = ? 
	            AND status = 'completed'
	            AND certificate_eligible = TRUE
	            """;
	        
	        PreparedStatement pstmt = conn.prepareStatement(sql);
	        pstmt.setInt(1, studentId);
	        ResultSet rs = pstmt.executeQuery();
	        
	        if (rs.next()) {
	            completedCount = rs.getInt("completed_courses");
	        }
	        
	        conn.close();
	    } catch (SQLException e) {
	        e.printStackTrace();
	    }
	    
	    return completedCount;
	}
	
	private int getRequiredExamCountForYear(int academicYear, String department) {
	    Map<Integer, Integer> requirements = new HashMap<>();
	    
	    switch (department != null ? department.toUpperCase() : "CS") {
	        case "CS": 
	             
	            requirements.put(2, 7);  
	            requirements.put(3, 7);  
	            requirements.put(4, 6);  
	            break;
	        case "IS":
	            requirements.put(2, 5);
	            requirements.put(3, 5);
	            requirements.put(4, 5);
	            break;
	        case "IT": 
	            requirements.put(1, 4);
	            requirements.put(2, 5);
	            requirements.put(3, 5);
	            requirements.put(4, 5);
	            break;
	        case "SE": 
	            requirements.put(1, 4);
	            requirements.put(2, 5);
	            requirements.put(3, 6);
	            requirements.put(4, 5);
	            requirements.put(5, 4);
	            break;
	        default:
	            
	            requirements.put(1, 4);
	            requirements.put(2, 5);
	            requirements.put(3, 6);
	            requirements.put(4, 5);
	    }
	    
	    return requirements.getOrDefault(academicYear, 6); // Default to 6 if not found
	}
	private void showGraduationEligibilityAlert(String department, String studentName, int year) {
	    Alert alert = new Alert(Alert.AlertType.INFORMATION);
	    alert.setTitle("🎓 Graduation Eligibility");
	    alert.setHeaderText("Congratulations " + studentName + "!");
	    alert.setContentText(
	        "You have successfully completed Year " + year + "!\n\n" +
	        "Department: " + getDepartmentFullName(department) + "\n" +
	        "Status: ✅ ELIGIBLE FOR GRADUATION\n\n" +
	        "You have reached the final academic year.\n" +
	        "Please complete any remaining requirements and\n" +
	        "contact your department for graduation procedures."
	    );
	    
	    alert.showAndWait();
	}

	private void showGraduationMessage(String department, String studentName, int year) {
	    Alert alert = new Alert(Alert.AlertType.INFORMATION);
	    alert.setTitle("🎓 Final Year Achievement");
	    alert.setHeaderText("Outstanding Achievement!");
	    alert.setContentText(
	        "Congratulations " + studentName + "!\n\n" +
	        "You have completed Year " + year + " in " + 
	        getDepartmentFullName(department) + " department.\n\n" +
	        "This is the final academic year for your program.\n" +
	        "You are now eligible to apply for graduation."
	    );
	    
	    alert.showAndWait();
	}


	private void showPromotionAlert(int currentYear, int nextYear, String department, String studentName) {
	    Alert alert = new Alert(Alert.AlertType.INFORMATION);
	    alert.setTitle("📚 Academic Promotion");
	    alert.setHeaderText("Promotion Successful!");
	    alert.setContentText(
	        "Congratulations " + studentName + "!\n\n" +
	        "Department: " + getDepartmentFullName(department) + "\n" +
	        "Promoted from: Year " + currentYear + " → Year " + nextYear + "\n\n" +
	        "Your academic year has been updated successfully."
	    );
	    
	    alert.showAndWait();
	}

    private void showGraduationSuccessAlert(String department, String studentName, int year) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("🎓 Graduation Complete");
        alert.setHeaderText("CONGRATULATIONS " + studentName.toUpperCase() + "!");
        alert.setContentText(
            "You have officially graduated from:\n\n" +
            "🏛️  Debre Berhan University\n" +
            "📚  Department of " + getDepartmentFullName(department) + "\n" +
            "🎓  Class of " + java.time.Year.now().getValue() + "\n\n" +
            "Your graduation has been recorded in the system.\n" +
            "Best wishes for your future career!"
        );
        
        alert.showAndWait();
    }

    private void logGraduation(int studentId, String department, int graduationYear,
                              String fullName, Connection conn) {
        try {
            String createTableSql = """
                CREATE TABLE IF NOT EXISTS graduation_logs (
                    graduation_id INT AUTO_INCREMENT PRIMARY KEY,
                    student_id INT NOT NULL,
                    student_name VARCHAR(255) NOT NULL,
                    department VARCHAR(50) NOT NULL,
                    graduation_year INT NOT NULL,
                    graduation_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    certificate_generated BOOLEAN DEFAULT FALSE,
                    FOREIGN KEY (student_id) REFERENCES users(user_id)
                )
                """;
            
            Statement createStmt = conn.createStatement();
            createStmt.execute(createTableSql);
            
            String insertSql = """
                INSERT INTO graduation_logs 
                (student_id, student_name, department, graduation_year)
                VALUES (?, ?, ?, ?)
                """;
            
            PreparedStatement insertStmt = conn.prepareStatement(insertSql);
            insertStmt.setInt(1, studentId);
            insertStmt.setString(2, fullName);
            insertStmt.setString(3, department);
            insertStmt.setInt(4, graduationYear);
            insertStmt.executeUpdate();
            
        } catch (SQLException e) {
           }
    }

    private String getDepartmentFullName(String departmentCode) {
        if (departmentCode == null) return "Computer Science";
        
        switch (departmentCode.toUpperCase()) {
            case "CS": return "Computer Science";
            case "IS": return "Information Systems";
            case "DS": return "Data Science";
            case "IT": return "Information Technology";
            case "SE": return "Software Engineering";
            case "CE": return "Computer Engineering";
            default: return departmentCode;
        }
    }
}
