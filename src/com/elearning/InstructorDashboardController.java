package com.elearning;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Callback;
import javafx.util.Pair;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Timer;
import java.util.TimerTask;
import java.util.stream.Collectors;

public class InstructorDashboardController {
    
    @FXML private Label lblWelcome;
    @FXML private Label lblStats;
    @FXML private Button btnLogout;
    @FXML private Button btnCreateExam;
    @FXML private Button btnRefresh;
    @FXML private Button btnAddQuestion;
    @FXML private ComboBox<String> cmbExamsForResults;
    @FXML private Button btnViewResults;
    @FXML private TextField txtStudentId;
    @FXML private TextField txtStudentName;
    @FXML private Button btnSearchResults;
    @FXML private Button btnClearSearch;
    
    @FXML private TableView<Exam> tblExams;
    @FXML private TableColumn<Exam, Integer> colExamId;
    @FXML private TableColumn<Exam, String> colExamTitle;
    @FXML private TableColumn<Exam, String> colStartDate;
    @FXML private TableColumn<Exam, String> colEndDate;
    @FXML private TableColumn<Exam, Integer> colTotalMarks;
    @FXML private TableColumn<Exam, String> colStatus;
    @FXML private TableColumn<Exam, String> colActions;
    
    @FXML private TableView<Result> tblStudentResults;
    @FXML private TableColumn<Result, String> colStudentName;
    @FXML private TableColumn<Result, Double> colStudentScore;
    @FXML private TableColumn<Result, Double> colStudentPercentage;
    @FXML private TableColumn<Result, String> colStudentStatus;
    @FXML private TableColumn<Result, String> colSubmissionTime;
    @FXML private TableColumn<Exam, String> colDepartment;
    
    @FXML private VBox questionManagementPane;
    @FXML private ComboBox<String> cmbExamForQuestions;
    @FXML private TableView<Question> tblQuestions;
    @FXML private TableColumn<Question, Integer> colQuestionId;
    @FXML private TableColumn<Question, String> colQuestionText;
    @FXML private TableColumn<Question, String> colCorrectAnswer;
    @FXML private TableColumn<Question, Integer> colQuestionMarks;
    // Removed: colQuestionActions
    
    private ObservableList<Exam> instructorExams = FXCollections.observableArrayList();
    private ObservableList<Result> examResults = FXCollections.observableArrayList();
    private ObservableList<String> examTitles = FXCollections.observableArrayList();
    private ObservableList<Question> examQuestions = FXCollections.observableArrayList();
    
    @FXML
    public void initialize() {
        SessionManager session = SessionManager.getInstance();
        lblWelcome.setText("Welcome, Prof. " + session.getCurrentUser().getFirstName()+" "+session.getCurrentUser().getLastName() + "!");
        
        setupExamTable();
        setupQuestionTable();
        loadInstructorExams();
        loadExamTitles();
        loadExamTitlesForQuestions();
        updateStats();
        setupNotifications();
    }
    
    private void setupExamTable() {
        colExamId.setCellValueFactory(new PropertyValueFactory<>("examId"));
        colExamTitle.setCellValueFactory(new PropertyValueFactory<>("examTitle"));
        colStartDate.setCellValueFactory(cellData -> {
            Exam exam = cellData.getValue();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            return new javafx.beans.property.SimpleStringProperty(
                exam.getStartDate().format(formatter)
            );
        });
        colEndDate.setCellValueFactory(cellData -> {
            Exam exam = cellData.getValue();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            return new javafx.beans.property.SimpleStringProperty(
                exam.getEndDate().format(formatter)
            );
        });
        colDepartment.setCellValueFactory(cellData -> {
            Exam exam = cellData.getValue();
            String deptInfo;
            if (exam.getDepartment() != null && exam.getDepartment().equals("Multi-Department")) {
                if (exam.getDepartments() != null && !exam.getDepartments().isEmpty()) {
                    deptInfo = "Multiple (" + exam.getDepartments().size() + " depts)";
                } else {
                    deptInfo = "Multiple Departments";
                }
            } else {
                deptInfo = exam.getDepartment() != null ? exam.getDepartment() : "General";
            }
            return new javafx.beans.property.SimpleStringProperty(deptInfo);
        });
     // In setupExamTable() method, add:
        TableColumn<Exam, String> colAcademicYear = new TableColumn<>("Academic Year");
        colAcademicYear.setCellValueFactory(cellData -> {
            Exam exam = cellData.getValue();
            int year = exam.getAcademicYear();
            String yearText = year + getOrdinalSuffix(year) + " Year";
            return new javafx.beans.property.SimpleStringProperty(yearText);
        });
        
        colTotalMarks.setCellValueFactory(new PropertyValueFactory<>("totalMarks"));
        colStatus.setCellValueFactory(cellData -> {
            Exam exam = cellData.getValue();
            
            // Check if exam is active
            if (!exam.isActive()) {
                return new javafx.beans.property.SimpleStringProperty("Inactive");
            }
            
            String status = exam.isPublished() ? "Published" : "Draft";
            LocalDateTime now = LocalDateTime.now();
            if (exam.isPublished()) {
                if (now.isBefore(exam.getStartDate())) {
                    status = "Scheduled";
                } else if (now.isAfter(exam.getEndDate())) {
                    status = "Completed";
                } else {
                    status = "Active";
                }
            }
            return new javafx.beans.property.SimpleStringProperty(status);
        });
        
        // Action column with buttons
        colActions.setCellFactory(new Callback<>() {
            @Override
            public TableCell<Exam, String> call(TableColumn<Exam, String> param) {
                return new TableCell<>() {
                    final Button btnEdit = new Button("Edit");
                    final Button btnPublish = new Button("Publish");
                    final Button btnActivate = new Button("Activate");
                    final Button btnDelete = new Button("Delete");
                    final HBox buttonBox = new HBox(5, btnEdit, btnPublish, btnActivate, btnDelete);
                    
                    {
                        btnEdit.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            editExam(exam);
                        });
                        
                        btnPublish.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            togglePublishExam(exam);
                        });
                        
                        btnActivate.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            toggleActivateExam(exam);
                        });
                        
                        btnDelete.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            deleteExam(exam);
                        });
                        
                        // Apply CSS classes
                        btnEdit.getStyleClass().add("btn-primary");
                        btnPublish.getStyleClass().add("btn-success");
                        btnActivate.getStyleClass().add("btn-warning");
                        btnDelete.getStyleClass().add("btn-danger");
                    }
                    
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty) {
                            setGraphic(null);
                        } else {
                            Exam exam = getTableView().getItems().get(getIndex());
                            
                            // Update publish button text
                            btnPublish.setText(exam.isPublished() ? "Unpublish" : "Publish");
                            if (exam.isPublished()) {
                                btnPublish.getStyleClass().remove("btn-success");
                                btnPublish.getStyleClass().add("btn-warning");
                            } else {
                                btnPublish.getStyleClass().remove("btn-warning");
                                btnPublish.getStyleClass().add("btn-success");
                            }
                            
                            // Update activate button text
                            btnActivate.setText(exam.isActive() ? "Deactivate" : "Activate");
                            if (exam.isActive()) {
                                btnActivate.getStyleClass().remove("btn-warning");
                                btnActivate.getStyleClass().add("btn-secondary");
                            } else {
                                btnActivate.getStyleClass().remove("btn-secondary");
                                btnActivate.getStyleClass().add("btn-warning");
                            }
                            
                            btnPublish.setDisable(!exam.isActive());
                            
                            // Delete button only enabled for inactive exams
                            btnDelete.setDisable(exam.isActive());
                            
                            // Tooltips for better UX
                            btnDelete.setTooltip(new Tooltip(
                                exam.isActive() ? 
                                "Cannot delete active exams. Deactivate first." : 
                                "Delete this inactive exam"
                            ));
                            
                            setGraphic(buttonBox);
                        }
                    }
                };
            }
        });
        
        tblExams.setItems(instructorExams);
    }
    
    private void setupQuestionTable() {
        colQuestionId.setCellValueFactory(new PropertyValueFactory<>("questionId"));
        colQuestionText.setCellValueFactory(new PropertyValueFactory<>("questionText"));
        colCorrectAnswer.setCellValueFactory(cellData -> {
            Question question = cellData.getValue();
            char answer = question.getCorrectAnswer();
            String answerText = "";
            switch (answer) {
                case 'A': answerText = "A: " + question.getOptionA(); break;
                case 'B': answerText = "B: " + question.getOptionB(); break;
                case 'C': answerText = "C: " + question.getOptionC(); break;
                case 'D': answerText = "D: " + question.getOptionD(); break;
            }
            return new javafx.beans.property.SimpleStringProperty(answerText);
        });
        colQuestionMarks.setCellValueFactory(new PropertyValueFactory<>("marks"));
        
        // Removed the action column for questions table
        // Questions will be edited/deleted through the "Questions" button in exams table
        
        tblQuestions.setItems(examQuestions);
    }
    
    private void loadInstructorExams() {
    try {
        Connection conn = DatabaseConnection.getConnection();
        String sql = "SELECT e.*, " +
                    "(SELECT GROUP_CONCAT(department) FROM exam_departments ed " +
                    "WHERE ed.exam_id = e.exam_id) as allowed_departments " +
                    "FROM exams e WHERE instructor_id = ? ORDER BY created_at DESC";
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, SessionManager.getInstance().getUserId());
        
        ResultSet rs = pstmt.executeQuery();
        instructorExams.clear();
        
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
            exam.setDepartment(rs.getString("department"));
            exam.setAcademicYear(rs.getInt("academic_year"));  // Load academic year
            
            // Load allowed departments
            String deptString = rs.getString("allowed_departments");
            if (deptString != null && !deptString.trim().isEmpty()) {
                List<String> depts = Arrays.asList(deptString.split(","));
                exam.setDepartments(depts);
            }
            
            instructorExams.add(exam);
        }
        
    } catch (SQLException e) {
        e.printStackTrace();
    }
}
    
    private void loadExamTitles() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT exam_id, exam_title FROM exams WHERE instructor_id = ? ORDER BY exam_title";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, SessionManager.getInstance().getUserId());
            
            ResultSet rs = pstmt.executeQuery();
            examTitles.clear();
            
            while (rs.next()) {
                examTitles.add(rs.getString("exam_title"));
            }
            
            cmbExamsForResults.setItems(examTitles);
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void loadExamTitlesForQuestions() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT exam_id, exam_title FROM exams WHERE instructor_id = ? ORDER BY exam_title";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, SessionManager.getInstance().getUserId());
            
            ResultSet rs = pstmt.executeQuery();
            ObservableList<String> examTitlesForQuestions = FXCollections.observableArrayList();
            
            while (rs.next()) {
                examTitlesForQuestions.add(rs.getString("exam_title"));
            }
            
            cmbExamForQuestions.setItems(examTitlesForQuestions);
            
            // Add listener to load questions when exam is selected
            cmbExamForQuestions.setOnAction(event -> {
                String selectedExam = cmbExamForQuestions.getValue();
                if (selectedExam != null) {
                    loadQuestionsForExamTitle(selectedExam);
                }
            });
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void loadQuestionsForExamTitle(String examTitle) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT q.* FROM questions q " +
                        "JOIN exams e ON q.exam_id = e.exam_id " +
                        "WHERE e.exam_title = ? AND e.instructor_id = ? " +
                        "ORDER BY q.question_id";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, examTitle);
            pstmt.setInt(2, SessionManager.getInstance().getUserId());
            
            ResultSet rs = pstmt.executeQuery();
            examQuestions.clear();
            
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
                
                examQuestions.add(question);
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void loadQuestionsForExam(int examId) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT * FROM questions WHERE exam_id = ? ORDER BY question_id";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, examId);
            
            ResultSet rs = pstmt.executeQuery();
            examQuestions.clear();
            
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
                
                examQuestions.add(question);
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    @FXML
    private void handleCreateExam() {
        showExamDialog(null);
    }
    
    @FXML
    private void handleAddQuestion() {
        String selectedExam = cmbExamForQuestions.getValue();
        if (selectedExam == null) {
            showAlert("Error", "Please select an exam first!");
            return;
        }
        
        // Get exam ID from selected exam title
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT exam_id FROM exams WHERE exam_title = ? AND instructor_id = ?";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, selectedExam);
            pstmt.setInt(2, SessionManager.getInstance().getUserId());
            
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                int examId = rs.getInt("exam_id");
                showQuestionDialog(null, examId);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void showExamDialog(Exam exam) {
        try {
            Stage dialog = new Stage();
            dialog.setTitle(exam == null ? "Create New Exam" : "Edit Exam");
            
            VBox root = new VBox(15);
            root.setStyle("-fx-padding: 20;");
            
            // Get instructor's department
            User currentUser = SessionManager.getInstance().getCurrentUser();
            String instructorDepartment = currentUser.getDepartment();
            
            TextField txtTitle = new TextField();
            txtTitle.setPromptText("Exam Title");
            if (exam != null) txtTitle.setText(exam.getExamTitle());
            
            TextField txtDuration = new TextField();
            txtDuration.setPromptText("Duration (minutes)");
            if (exam != null) txtDuration.setText(String.valueOf(exam.getDurationMinutes()));
            
            TextField txtTotalMarks = new TextField();
            txtTotalMarks.setPromptText("Total Marks");
            if (exam != null) txtTotalMarks.setText(String.valueOf(exam.getTotalMarks()));
            
            TextField txtPassingMarks = new TextField();
            txtPassingMarks.setPromptText("Passing Marks");
            if (exam != null) txtPassingMarks.setText(String.valueOf(exam.getPassingMarks()));
            
            // Department ComboBox with predefined departments
            ComboBox<String> cmbDepartment = new ComboBox<>();
            cmbDepartment.getItems().addAll("CS", "SE", "IT", "IC", "DS", "General");
            cmbDepartment.setPromptText("Select Department");
            
            // Academic Year ComboBox
            ComboBox<Integer> cmbAcademicYear = new ComboBox<>();
            cmbAcademicYear.getItems().addAll(1, 2, 3, 4, 5); // 1st to 5th year
            cmbAcademicYear.setPromptText("Select Academic Year");
            
            // Set default values
            if (exam != null && exam.getDepartment() != null) {
                cmbDepartment.setValue(exam.getDepartment());
            } else if (instructorDepartment != null && !instructorDepartment.isEmpty()) {
                cmbDepartment.setValue(instructorDepartment);
            } else {
                cmbDepartment.setValue("CS");
            }
            
            // Set academic year default value
            if (exam != null && exam.getAcademicYear() > 0) {
                cmbAcademicYear.setValue(exam.getAcademicYear());
            } else {
                cmbAcademicYear.setValue(1); // Default to 1st year
            }
            
            javafx.scene.control.DatePicker dpStartDate = new javafx.scene.control.DatePicker();
            dpStartDate.setPromptText("Start Date");
            
            javafx.scene.control.DatePicker dpEndDate = new javafx.scene.control.DatePicker();
            dpEndDate.setPromptText("End Date");
            
            CheckBox chkPublished = new CheckBox("Publish Exam");
            if (exam != null) chkPublished.setSelected(exam.isPublished());
            
            // Add Active checkbox (only for editing existing exams)
            CheckBox chkActive = new CheckBox("Active Exam");
            
            if (exam != null) {
                chkActive.setSelected(exam.isActive());
                chkActive.setTooltip(new Tooltip("Inactive exams are not visible to students"));
            } else {
                // For new exams, it should be active by default
                chkActive.setSelected(true);
                chkActive.setVisible(false);
                chkActive.setManaged(false);
            }
            
            Button btnSave = new Button("Save");
            btnSave.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white;");
            
            Button btnCancel = new Button("Cancel");
            btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
            
            HBox buttonBox = new HBox(10, btnSave, btnCancel);
            
            root.getChildren().addAll(
                new Label("Exam Details"),
                new Separator(),
                new Label("Exam Title:"), txtTitle,
                new Label("Duration (minutes):"), txtDuration,
                new Label("Total Marks:"), txtTotalMarks,
                new Label("Passing Marks:"), txtPassingMarks,
                new Label("Department:"), cmbDepartment,
                new Label("Academic Year:"), cmbAcademicYear,
                new Label("Start Date:"), dpStartDate,
                new Label("End Date:"), dpEndDate,
                chkPublished,
                chkActive,
                new Separator(),
                buttonBox
            );
            
            btnSave.setOnAction(event -> {
                // Get selected department from ComboBox
                String selectedDepartment = cmbDepartment.getValue();
                if (selectedDepartment == null || selectedDepartment.isEmpty()) {
                    showAlert("Error", "Please select a department!");
                    return;
                }
                
                // Get selected academic year
                Integer selectedAcademicYear = cmbAcademicYear.getValue();
                if (selectedAcademicYear == null) {
                    showAlert("Error", "Please select an academic year!");
                    return;
                }
                
                // Create a list with just the selected department
                List<String> departments = new ArrayList<>();
                departments.add(selectedDepartment);
                
                boolean isActive = exam == null ? true : chkActive.isSelected();
                
                if (saveExam(exam, txtTitle.getText(), txtDuration.getText(), 
                           txtTotalMarks.getText(), txtPassingMarks.getText(),
                           dpStartDate.getValue(), dpEndDate.getValue(), 
                           chkPublished.isSelected(), departments, isActive,
                           selectedAcademicYear)) {  // Pass academic year
                    dialog.close();
                    loadInstructorExams();
                    loadExamTitles();
                    loadExamTitlesForQuestions();
                    updateStats();
                }
            });
            
            btnCancel.setOnAction(event -> dialog.close());
            
            Scene scene = new Scene(root, 400, exam != null ? 570 : 520);
            dialog.setScene(scene);
            dialog.show();
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void showQuestionDialog(Question question) {
        showQuestionDialog(question, question != null ? question.getExamId() : -1);
    }
    
    private void showQuestionDialog(Question question, int examId) {
        try {
            Stage dialog = new Stage();
            dialog.setTitle(question == null ? "Add New Question" : "Edit Question");
            
            VBox root = new VBox(15);
            root.getStyleClass().add("card");
            root.setStyle("-fx-padding: 20;");
            
            // Form fields
            TextArea txtQuestionText = new TextArea();
            txtQuestionText.setPromptText("Enter question text here...");
            txtQuestionText.setPrefRowCount(4);
            txtQuestionText.getStyleClass().add("text-area");
            if (question != null) txtQuestionText.setText(question.getQuestionText());
            
            TextField txtOptionA = new TextField();
            txtOptionA.setPromptText("Option A");
            txtOptionA.getStyleClass().add("text-field");
            if (question != null) txtOptionA.setText(question.getOptionA());
            
            TextField txtOptionB = new TextField();
            txtOptionB.setPromptText("Option B");
            txtOptionB.getStyleClass().add("text-field");
            if (question != null) txtOptionB.setText(question.getOptionB());
            
            TextField txtOptionC = new TextField();
            txtOptionC.setPromptText("Option C");
            txtOptionC.getStyleClass().add("text-field");
            if (question != null) txtOptionC.setText(question.getOptionC());
            
            TextField txtOptionD = new TextField();
            txtOptionD.setPromptText("Option D");
            txtOptionD.getStyleClass().add("text-field");
            if (question != null) txtOptionD.setText(question.getOptionD());
            
            ComboBox<String> cmbCorrectAnswer = new ComboBox<>();
            cmbCorrectAnswer.getItems().addAll("A", "B", "C", "D");
            cmbCorrectAnswer.setPromptText("Select Correct Answer");
            if (question != null) cmbCorrectAnswer.setValue(String.valueOf(question.getCorrectAnswer()));
            
            TextField txtMarks = new TextField();
            txtMarks.setPromptText("Marks for this question");
            txtMarks.getStyleClass().add("text-field");
            if (question != null) txtMarks.setText(String.valueOf(question.getMarks()));
            
            Button btnSave = new Button("Save");
            btnSave.getStyleClass().add("btn-success");
            
            Button btnCancel = new Button("Cancel");
            btnCancel.getStyleClass().add("btn-secondary");
            
            HBox buttonBox = new HBox(10, btnSave, btnCancel);
            
            root.getChildren().addAll(
                new Label("Question Details"),
                new Separator(),
                new Label("Question Text:"), txtQuestionText,
                new Label("Option A:"), txtOptionA,
                new Label("Option B:"), txtOptionB,
                new Label("Option C:"), txtOptionC,
                new Label("Option D:"), txtOptionD,
                new Label("Correct Answer:"), cmbCorrectAnswer,
                new Label("Marks:"), txtMarks,
                new Separator(),
                buttonBox
            );
            
            btnSave.setOnAction(event -> {
                if (saveQuestion(question, examId, txtQuestionText.getText(),
                               txtOptionA.getText(), txtOptionB.getText(),
                               txtOptionC.getText(), txtOptionD.getText(),
                               cmbCorrectAnswer.getValue(), txtMarks.getText())) {
                    dialog.close();
                    loadQuestionsForExam(examId);
                    loadExamTitlesForQuestions();
                }
            });
            
            btnCancel.setOnAction(event -> dialog.close());
            
            Scene scene = new Scene(root, 500, 700);
            dialog.setScene(scene);
            dialog.show();
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private boolean saveExam(Exam existingExam, String title, String durationStr, 
        String totalMarksStr, String passingMarksStr,
        java.time.LocalDate startDate, java.time.LocalDate endDate,
		        boolean published, List<String> departments, boolean isActive,
		        int academicYear) {
		    
		    // Validation (add more validation as needed)
		    if (title.isEmpty() || durationStr.isEmpty() || totalMarksStr.isEmpty() || 
		        passingMarksStr.isEmpty() || startDate == null || endDate == null) {
		        showAlert("Error", "Please fill all fields!");
		        return false;
		    }
		    
		    // Validate academic year
		    if (academicYear < 1 || academicYear > 5) {
		        showAlert("Error", "Academic year must be between 1 and 5!");
		        return false;
		    }
		    
		    try {
		        int duration = Integer.parseInt(durationStr);
		        int totalMarks = Integer.parseInt(totalMarksStr);
		        int passingMarks = Integer.parseInt(passingMarksStr);
		        
		        // Validate positive numbers
		        if (duration <= 0) {
		            showAlert("Error", "Duration must be a positive number!");
		            return false;
		        }
		        
		        if (totalMarks <= 0) {
		            showAlert("Error", "Total marks must be a positive number!");
		            return false;
		        }
		        
		        if (passingMarks <= 0) {
		            showAlert("Error", "Passing marks must be a positive number!");
		            return false;
		        }
		        
		        // Validate passing marks don't exceed total marks
		        if (passingMarks > totalMarks) {
		            showAlert("Error", "Passing marks cannot exceed total marks!");
		            return false;
		        }
		        
		        // Validate end date is after start date
		        if (!endDate.isAfter(startDate)) {
		            showAlert("Error", "End date must be after start date!");
		            return false;
		        }
		        
		        // Get department - use first from list or default
		        String departmentToUse;
		        if (departments != null && !departments.isEmpty() && departments.get(0) != null) {
		            departmentToUse = departments.get(0);
		        } else {
		            departmentToUse = "CS";
		        }
		        
		        Connection conn = DatabaseConnection.getConnection();
		        String sql;
		        PreparedStatement pstmt;
		        
		        if (existingExam == null) {
		            // Insert new exam
		            sql = "INSERT INTO exams (exam_title, instructor_id, duration_minutes, " +
		                  "total_marks, passing_marks, start_date, end_date, is_published, " +
		                  "department, is_active, academic_year, created_at) " +
		                  "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())";
		            
		            pstmt = conn.prepareStatement(sql);
		            pstmt.setString(1, title);
		            pstmt.setInt(2, SessionManager.getInstance().getUserId());
		            pstmt.setInt(3, duration);
		            pstmt.setInt(4, totalMarks);
		            pstmt.setInt(5, passingMarks);
		            pstmt.setTimestamp(6, Timestamp.valueOf(startDate.atStartOfDay()));
		            pstmt.setTimestamp(7, Timestamp.valueOf(endDate.atStartOfDay()));
		            pstmt.setBoolean(8, published);
		            pstmt.setString(9, departmentToUse);
		            pstmt.setBoolean(10, isActive);
		            pstmt.setInt(11, academicYear);
		            
		            int rowsAffected = pstmt.executeUpdate();
		            
		            if (rowsAffected > 0) {
		                showAlert("Success", "Exam created successfully!");
		                return true;
		            }
		        } else {
		            // Update existing exam
		            sql = "UPDATE exams SET " +
		                  "exam_title = ?, duration_minutes = ?, total_marks = ?, " +
		                  "passing_marks = ?, start_date = ?, end_date = ?, " +
		                  "is_published = ?, department = ?, is_active = ?, " +
		                  "academic_year = ? WHERE exam_id = ?";
		            
		            pstmt = conn.prepareStatement(sql);
		            pstmt.setString(1, title);
		            pstmt.setInt(2, duration);
		            pstmt.setInt(3, totalMarks);
		            pstmt.setInt(4, passingMarks);
		            pstmt.setTimestamp(5, Timestamp.valueOf(startDate.atStartOfDay()));
		            pstmt.setTimestamp(6, Timestamp.valueOf(endDate.atStartOfDay()));
		            pstmt.setBoolean(7, published);
		            pstmt.setString(8, departmentToUse);
		            pstmt.setBoolean(9, isActive);
		            pstmt.setInt(10, academicYear);
		            pstmt.setInt(11, existingExam.getExamId());
		            
		            int rowsAffected = pstmt.executeUpdate();
		            
		            if (rowsAffected > 0) {
		                showAlert("Success", "Exam updated successfully!");
		                return true;
		            }
		        }
		        
		    } catch (NumberFormatException e) {
		        showAlert("Error", "Please enter valid numbers for duration, total marks, and passing marks!");
		    } catch (SQLException e) {
		        e.printStackTrace();
		        showAlert("Database Error", "Failed to save exam: " + e.getMessage());
		        
		        // More specific error messages for common constraints
		        if (e.getMessage().contains("exams_chk_1")) {
		            showAlert("Constraint Error", 
		                "The exam data violates a database constraint.\n" +
		                "Please check:\n" +
		                "1. End date must be after start date\n" +
		                "2. Passing marks must be ≤ total marks\n" +
		                "3. Duration and marks must be positive\n" +
		                "4. Academic year must be 1-5");
		        }
		    }
		    
		    return false;
		}
    
    private boolean saveQuestion(Question existingQuestion, int examId, String questionText,
                               String optionA, String optionB, String optionC, String optionD,
                               String correctAnswer, String marksStr) {
        
        if (questionText.isEmpty() || optionA.isEmpty() || optionB.isEmpty() || 
            optionC.isEmpty() || optionD.isEmpty() || correctAnswer == null || marksStr.isEmpty()) {
            showAlert("Error", "Please fill all fields!");
            return false;
        }
        
        if (!correctAnswer.matches("[A-D]")) {
            showAlert("Error", "Correct answer must be A, B, C, or D!");
            return false;
        }
        
        try {
            int marks = Integer.parseInt(marksStr);
            if (marks <= 0) {
                showAlert("Error", "Marks must be a positive number!");
                return false;
            }
            
            Connection conn = DatabaseConnection.getConnection();
            String sql;
            PreparedStatement pstmt;
            
            if (existingQuestion == null) {
                // Insert new question
                sql = "INSERT INTO questions (exam_id, question_text, option_a, option_b, " +
                     "option_c, option_d, correct_answer, marks) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, examId);
                pstmt.setString(2, questionText);
                pstmt.setString(3, optionA);
                pstmt.setString(4, optionB);
                pstmt.setString(5, optionC);
                pstmt.setString(6, optionD);
                pstmt.setString(7, correctAnswer);
                pstmt.setInt(8, marks);
            } else {
                sql = "UPDATE questions SET question_text = ?, option_a = ?, option_b = ?, " +
                     "option_c = ?, option_d = ?, correct_answer = ?, marks = ? " +
                     "WHERE question_id = ?";
                pstmt = conn.prepareStatement(sql);
                pstmt.setString(1, questionText);
                pstmt.setString(2, optionA);
                pstmt.setString(3, optionB);
                pstmt.setString(4, optionC);
                pstmt.setString(5, optionD);
                pstmt.setString(6, correctAnswer);
                pstmt.setInt(7, marks);
                pstmt.setInt(8, existingQuestion.getQuestionId());
            }
            
            int rowsAffected = pstmt.executeUpdate();
            
            if (rowsAffected > 0) {
                showAlert("Success", "Question " + (existingQuestion == null ? "added" : "updated") + " successfully!");
                return true;
            }
            
        } catch (NumberFormatException e) {
            showAlert("Error", "Please enter valid marks!");
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Database error: " + e.getMessage());
        }
        
        return false;
    }
    
    private void editExam(Exam exam) {
        showExamDialog(exam);
    }
    
    private void togglePublishExam(Exam exam) {
        try {
            // Check if exam is active before publishing/unpublishing
            if (!exam.isActive()) {
                showAlert("Error", "Cannot publish/unpublish an inactive exam!\nActivate the exam first.");
                return;
            }
            
            Connection conn = DatabaseConnection.getConnection();
            String checkSql = "SELECT COUNT(*) as question_count FROM questions WHERE exam_id = ?";
            PreparedStatement checkStmt = conn.prepareStatement(checkSql);
            checkStmt.setInt(1, exam.getExamId());
            ResultSet rs = checkStmt.executeQuery();
            
            if (rs.next() && rs.getInt("question_count") == 0 && !exam.isPublished()) {
                showAlert("Error", "Cannot publish exam without questions!\nPlease add questions first.");
                return;
            }
            
            String sql = "UPDATE exams SET is_published = ? WHERE exam_id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setBoolean(1, !exam.isPublished());
            pstmt.setInt(2, exam.getExamId());
            
            int rowsAffected = pstmt.executeUpdate();
            
            if (rowsAffected > 0) {
                loadInstructorExams();
                updateStats();
                showAlert("Success", "Exam " + (!exam.isPublished() ? "published" : "unpublished") + " successfully!");
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to update exam status!");
        }
    }
    
    private void deleteExam(Exam exam) {
        // Check if exam is active
        if (exam.isActive()) {
            showAlert("Error", "Cannot delete an active exam!\nPlease deactivate the exam first.");
            return;
        }
        
        // Additional check: ensure exam is really inactive in database
        try {
            Connection conn = DatabaseConnection.getConnection();
            String checkSql = "SELECT is_active FROM exams WHERE exam_id = ?";
            PreparedStatement checkStmt = conn.prepareStatement(checkSql);
            checkStmt.setInt(1, exam.getExamId());
            ResultSet rs = checkStmt.executeQuery();
            
            if (rs.next() && rs.getBoolean("is_active")) {
                showAlert("Error", "Exam is still active in the database!\nPlease refresh and try again.");
                return;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to verify exam status!");
            return;
        }
        
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm Delete");
        alert.setHeaderText("Delete Inactive Exam");
        alert.setContentText("Are you sure you want to delete this INACTIVE exam?\nThis will also delete all questions and results associated with this exam.\nThis action cannot be undone.");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                Connection conn = DatabaseConnection.getConnection();
                
                // Start a transaction
                conn.setAutoCommit(false);
                
                try {
                    // 1. Delete student answers first (foreign key references questions)
                    String deleteStudentAnswersSql = """
                        DELETE sa FROM student_answers sa
                        JOIN questions q ON sa.question_id = q.question_id
                        WHERE q.exam_id = ?
                        """;
                    PreparedStatement deleteStudentAnswersStmt = conn.prepareStatement(deleteStudentAnswersSql);
                    deleteStudentAnswersStmt.setInt(1, exam.getExamId());
                    deleteStudentAnswersStmt.executeUpdate();
                    
                    // 2. Delete questions
                    String deleteQuestionsSql = "DELETE FROM questions WHERE exam_id = ?";
                    PreparedStatement deleteQuestionsStmt = conn.prepareStatement(deleteQuestionsSql);
                    deleteQuestionsStmt.setInt(1, exam.getExamId());
                    deleteQuestionsStmt.executeUpdate();
                    
                    // 3. Delete results
                    String deleteResultsSql = "DELETE FROM results WHERE exam_id = ?";
                    PreparedStatement deleteResultsStmt = conn.prepareStatement(deleteResultsSql);
                    deleteResultsStmt.setInt(1, exam.getExamId());
                    deleteResultsStmt.executeUpdate();
                    
                    // 4. Delete exam departments
                    String deleteExamDeptsSql = "DELETE FROM exam_departments WHERE exam_id = ?";
                    PreparedStatement deleteExamDeptsStmt = conn.prepareStatement(deleteExamDeptsSql);
                    deleteExamDeptsStmt.setInt(1, exam.getExamId());
                    deleteExamDeptsStmt.executeUpdate();
                    
                    // 5. Finally delete the exam
                    String deleteExamSql = "DELETE FROM exams WHERE exam_id = ?";
                    PreparedStatement deleteExamStmt = conn.prepareStatement(deleteExamSql);
                    deleteExamStmt.setInt(1, exam.getExamId());
                    
                    int rowsAffected = deleteExamStmt.executeUpdate();
                    
                    if (rowsAffected > 0) {
                        conn.commit();
                        loadInstructorExams();
                        loadExamTitles();
                        loadExamTitlesForQuestions();
                        updateStats();
                        showAlert("Success", "Inactive exam deleted successfully!");
                    } else {
                        conn.rollback();
                    }
                    
                } catch (SQLException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
                
            } catch (SQLException e) {
                e.printStackTrace();
                showAlert("Error", "Failed to delete exam! " + e.getMessage());
            }
        }
    }
    
    private void deleteQuestion(Question question) {
        // Check if the exam is active before allowing question deletion
        try {
            Connection conn = DatabaseConnection.getConnection();
            String checkSql = "SELECT is_active FROM exams WHERE exam_id = ?";
            PreparedStatement checkStmt = conn.prepareStatement(checkSql);
            checkStmt.setInt(1, question.getExamId());
            ResultSet rs = checkStmt.executeQuery();
            
            if (rs.next() && rs.getBoolean("is_active")) {
                showAlert("Error", "Cannot delete questions from an active exam!\nPlease deactivate the exam first.");
                return;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to check exam status!");
            return;
        }
        
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm Delete");
        alert.setHeaderText("Delete Question");
        alert.setContentText("Are you sure you want to delete this question?\nThis will also delete all student answers for this question.\nThis action cannot be undone.");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                Connection conn = DatabaseConnection.getConnection();
                
                // Delete student answers first
                String deleteAnswersSql = "DELETE FROM student_answers WHERE question_id = ?";
                PreparedStatement deleteAnswersStmt = conn.prepareStatement(deleteAnswersSql);
                deleteAnswersStmt.setInt(1, question.getQuestionId());
                deleteAnswersStmt.executeUpdate();
                
                // Then delete the question
                String sql = "DELETE FROM questions WHERE question_id = ?";
                
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, question.getQuestionId());
                
                int rowsAffected = pstmt.executeUpdate();
                
                if (rowsAffected > 0) {
                    loadQuestionsForExam(question.getExamId());
                    showAlert("Success", "Question deleted successfully!");
                }
                
            } catch (SQLException e) {
                e.printStackTrace();
                showAlert("Error", "Failed to delete question!");
            }
        }
    }
    
    @FXML
    private void handleViewResults() {
        String selectedExam = cmbExamsForResults.getValue();
        if (selectedExam == null) {
            showAlert("Error", "Please select an exam!");
            return;
        }
        
        loadExamResults(selectedExam);
    }
    
    private void loadExamResults(String examTitle) {
        loadExamResultsWithSearch(examTitle, "", "");
    }
    
    private void loadExamResultsWithSearch(String examTitle, String studentId, String studentName) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            StringBuilder sqlBuilder = new StringBuilder(
                "SELECT r.*, u.user_id, u.first_name, u.last_name " +
                "FROM results r " +
                "JOIN users u ON r.student_id = u.user_id " +
                "JOIN exams e ON r.exam_id = e.exam_id " +
                "WHERE e.exam_title = ? AND e.instructor_id = ? "
            );
            
            List<Object> params = new ArrayList<>();
            params.add(examTitle);
            params.add(SessionManager.getInstance().getUserId());
            
            if (!studentId.isEmpty()) {
                try {
                    int id = Integer.parseInt(studentId);
                    sqlBuilder.append("AND u.user_id = ? ");
                    params.add(id);
                } catch (NumberFormatException e) {
                    showAlert("Error", "Student ID must be a number!");
                    return;
                }
            }
            
            if (!studentName.isEmpty()) {
                sqlBuilder.append("AND (u.first_name LIKE ? OR u.last_name LIKE ? OR CONCAT(u.first_name, ' ', u.last_name) LIKE ?) ");
                String namePattern = "%" + studentName + "%";
                params.add(namePattern);
                params.add(namePattern);
                params.add(namePattern);
            }
            
            sqlBuilder.append("ORDER BY r.percentage DESC");
            
            PreparedStatement pstmt = conn.prepareStatement(sqlBuilder.toString());
            
            for (int i = 0; i < params.size(); i++) {
                pstmt.setObject(i + 1, params.get(i));
            }
            
            ResultSet rs = pstmt.executeQuery();
            examResults.clear();
            
            while (rs.next()) {
                Result result = new Result();
                result.setResultId(rs.getInt("result_id"));
                result.setStudentId(rs.getInt("student_id"));
                result.setScore(rs.getDouble("score"));
                result.setTotalMarks(rs.getInt("total_marks"));
                result.setPercentage(rs.getDouble("percentage"));
                result.setStatus(rs.getString("status"));
                
                Timestamp endTime = rs.getTimestamp("end_time");
                if (endTime != null) {
                    result.setEndTime(endTime.toLocalDateTime());
                } else {
                    result.setEndTime(LocalDateTime.now());
                }
                
                result.setExamTitle(rs.getString("first_name") + " " + rs.getString("last_name") + 
                                  " (ID: " + rs.getInt("user_id") + ")");
                
                examResults.add(result);
            }
            
            colStudentName.setCellValueFactory(new PropertyValueFactory<>("examTitle"));
            colStudentScore.setCellValueFactory(new PropertyValueFactory<>("score"));
            colStudentPercentage.setCellValueFactory(new PropertyValueFactory<>("percentage"));
            colStudentStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
            colSubmissionTime.setCellValueFactory(cellData -> {
               Result result = cellData.getValue();
               DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
               
               if (result.getEndTime() != null) {
                   return new javafx.beans.property.SimpleStringProperty(
                       result.getEndTime().format(formatter)
                   );
               } else {
                   return new javafx.beans.property.SimpleStringProperty("Not submitted");
               }
            });
            
            tblStudentResults.setItems(examResults);
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load results: " + e.getMessage());
        }
    }
    
    // Removed handleExportResults() method
    
    @FXML
    private void handleRefresh() {
        loadInstructorExams();
        loadExamTitles();
        loadExamTitlesForQuestions();
        updateStats();
    }
    
    private void updateStats() {
        int totalExams = instructorExams.size();
        int publishedExams = (int) instructorExams.stream()
            .filter(Exam::isPublished)
            .count();
        
        int activeExams = (int) instructorExams.stream()
            .filter(Exam::isActive)
            .count();
        
        int totalQuestions = 0;
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT COUNT(*) as total FROM questions q " +
                        "JOIN exams e ON q.exam_id = e.exam_id " +
                        "WHERE e.instructor_id = ?";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, SessionManager.getInstance().getUserId());
            
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                totalQuestions = rs.getInt("total");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        
        lblStats.setText(String.format("Exams: %d | Active: %d | Published: %d | Questions: %d", 
            totalExams, activeExams, publishedExams, totalQuestions));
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
            stage.centerOnScreen();
            
        } catch (Exception e) {
            e.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Logout Error");
            alert.setHeaderText("Failed to logout");
            alert.setContentText("Error: " + e.getMessage());
            alert.showAndWait();
        }
    }
    
    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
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
        
        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == changeButton) {
                try {
                    Connection conn = DatabaseConnection.getConnection();
                    int userId = SessionManager.getInstance().getUserId();
                    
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
                        
                        if (!newUsername.getText().isEmpty()) {
                            if (!Validation.isValidUsername(newUsername.getText())) {
                                showAlert("Error", "Username must be 4-8 characters!");
                                return null;
                            }
                            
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
                        
                        updateSql.setLength(updateSql.length() - 2);
                        updateSql.append(" WHERE user_id = ?");
                        params.add(userId);
                        
                        PreparedStatement updateStmt = conn.prepareStatement(updateSql.toString());
                        for (int i = 0; i < params.size(); i++) {
                            updateStmt.setObject(i + 1, params.get(i));
                        }
                        
                        int rowsUpdated = updateStmt.executeUpdate();
                        if (rowsUpdated > 0) {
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
    
    private void setupNotifications() {
        Timer notificationTimer = new Timer();
        notificationTimer.schedule(new TimerTask() {
            @Override
            public void run() {
                Platform.runLater(() -> {
                    checkForNotifications();
                });
            }
        }, 0, 60000);
    }

    private void checkForNotifications() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            String examSql = """
                SELECT COUNT(*) as expiring_soon 
                FROM exams 
                WHERE end_date BETWEEN NOW() AND DATE_ADD(NOW(), INTERVAL 1 DAY)
                AND is_published = true
                """;
            
            String userSql = """
                SELECT COUNT(*) as pending_users 
                FROM users 
                WHERE is_active = false AND created_at > DATE_SUB(NOW(), INTERVAL 7 DAY)
                """;
            
            int totalNotifications = 0;
            
            try (PreparedStatement examStmt = conn.prepareStatement(examSql);
                 PreparedStatement userStmt = conn.prepareStatement(userSql)) {
                
                ResultSet examRs = examStmt.executeQuery();
                if (examRs.next()) {
                    totalNotifications += examRs.getInt("expiring_soon");
                }
                
                ResultSet userRs = userStmt.executeQuery();
                if (userRs.next()) {
                    totalNotifications += userRs.getInt("pending_users");
                }
            }
            
            showNotificationBadge(totalNotifications);
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void showNotificationBadge(int totalNotifications) {
        if (totalNotifications > 0) {
            Platform.runLater(() -> {
                System.out.println("Notifications: " + totalNotifications);
            });
        }
    }

    @FXML
    private void handleSearchResults() {
        String selectedExam = cmbExamsForResults.getValue();
        if (selectedExam == null) {
            showAlert("Error", "Please select an exam first!");
            return;
        }
        
        String studentId = txtStudentId.getText().trim();
        String studentName = txtStudentName.getText().trim();
        
        loadExamResultsWithSearch(selectedExam, studentId, studentName);
    }

    @FXML
    private void handleClearSearch() {
        txtStudentId.clear();
        txtStudentName.clear();
        handleViewResults();
    }

    @FXML
    private void handleViewDetailedResult() {
        Result selectedResult = tblStudentResults.getSelectionModel().getSelectedItem();
        if (selectedResult == null) {
            showAlert("Error", "Please select a student result first!");
            return;
        }
        
        String selectedExam = cmbExamsForResults.getValue();
        if (selectedExam == null) {
            showAlert("Error", "Please select an exam first!");
            return;
        }
        
        showStudentDetailedResult(selectedExam, selectedResult.getStudentId());
    }

    private void showStudentDetailedResult(String examTitle, int studentId) {
        try {
            Stage dialog = new Stage();
            dialog.setTitle("Student Detailed Results");
            
            VBox root = new VBox(15);
            root.setStyle("-fx-padding: 20;");
            
            Connection conn = DatabaseConnection.getConnection();
            
            // Get student info
            String studentSql = "SELECT first_name, last_name FROM users WHERE user_id = ?";
            PreparedStatement studentStmt = conn.prepareStatement(studentSql);
            studentStmt.setInt(1, studentId);
            ResultSet studentRs = studentStmt.executeQuery();
            
            String studentName = "Unknown Student";
            if (studentRs.next()) {
                studentName = studentRs.getString("first_name") + " " + studentRs.getString("last_name");
            }
            
            // Get exam info
            String examSql = "SELECT exam_id FROM exams WHERE exam_title = ? AND instructor_id = ?";
            PreparedStatement examStmt = conn.prepareStatement(examSql);
            examStmt.setString(1, examTitle);
            examStmt.setInt(2, SessionManager.getInstance().getUserId());
            ResultSet examRs = examStmt.executeQuery();
            
            if (!examRs.next()) {
                showAlert("Error", "Exam not found!");
                return;
            }
            
            int examId = examRs.getInt("exam_id");
            
            // Get student answers
            String answersSql = """
                SELECT q.question_text, q.option_a, q.option_b, q.option_c, q.option_d, 
                       q.correct_answer, sa.selected_answer, q.marks,
                       CASE 
                         WHEN sa.selected_answer = q.correct_answer THEN q.marks 
                         ELSE 0 
                       END as obtained_marks
                FROM questions q
                LEFT JOIN student_answers sa ON q.question_id = sa.question_id 
                    AND sa.student_id = ? AND sa.exam_id = ?
                WHERE q.exam_id = ?
                ORDER BY q.question_id
                """;
            
            PreparedStatement answersStmt = conn.prepareStatement(answersSql);
            answersStmt.setInt(1, studentId);
            answersStmt.setInt(2, examId);
            answersStmt.setInt(3, examId);
            ResultSet answersRs = answersStmt.executeQuery();
            
            VBox questionsBox = new VBox(10);
            questionsBox.setStyle("-fx-padding: 10;");
            
            int questionNumber = 1;
            int totalObtainedMarks = 0;
            int totalPossibleMarks = 0;
            
            while (answersRs.next()) {
                HBox questionBox = new HBox(10);
                questionBox.setStyle("-fx-border-color: #ddd; -fx-border-radius: 5; -fx-padding: 10;");
                
                String questionText = answersRs.getString("question_text");
                char correctAnswer = answersRs.getString("correct_answer").charAt(0);
                String selectedAnswer = answersRs.getString("selected_answer");
                int marks = answersRs.getInt("marks");
                int obtainedMarks = answersRs.getInt("obtained_marks");
                
                totalPossibleMarks += marks;
                totalObtainedMarks += obtainedMarks;
                
                String status = "❌ Wrong";
                if (selectedAnswer == null) {
                    status = "⏸️ Not Answered";
                } else if (selectedAnswer.charAt(0) == correctAnswer) {
                    status = "✅ Correct";
                }
                
                VBox questionDetails = new VBox(5);
                questionDetails.getChildren().addAll(
                    new Label("Q" + questionNumber + ": " + questionText),
                    new Label("Correct Answer: " + correctAnswer),
                    new Label("Student's Answer: " + (selectedAnswer != null ? selectedAnswer : "Not answered")),
                    new Label("Status: " + status),
                    new Label("Marks: " + obtainedMarks + "/" + marks)
                );
                
                questionBox.getChildren().add(questionDetails);
                questionsBox.getChildren().add(questionBox);
                questionNumber++;
            }
            
            ScrollPane scrollPane = new ScrollPane(questionsBox);
            scrollPane.setFitToWidth(true);
            scrollPane.setPrefHeight(500);
            
            Label summaryLabel = new Label(String.format(
                "Student: %s (ID: %d) | Exam: %s\nTotal Score: %d/%d | Percentage: %.1f%%",
                studentName, studentId, examTitle, totalObtainedMarks, totalPossibleMarks,
                (totalPossibleMarks > 0 ? (totalObtainedMarks * 100.0 / totalPossibleMarks) : 0)
            ));
            summaryLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
            
            Button btnClose = new Button("Close");
            btnClose.setOnAction(event -> dialog.close());
            
            root.getChildren().addAll(summaryLabel, new Separator(), scrollPane, btnClose);
            
            Scene scene = new Scene(root, 800, 600);
            dialog.setScene(scene);
            dialog.show();
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load detailed results: " + e.getMessage());
        }
    } 

    private void toggleActivateExam(Exam exam) {
        try {
            String message;
            if (exam.isActive()) {
                // Check if exam is currently active (students might be taking it)
                LocalDateTime now = LocalDateTime.now();
                if (now.isAfter(exam.getStartDate()) && now.isBefore(exam.getEndDate())) {
                    showAlert("Warning", "Cannot deactivate an exam that is currently active!\nWait until the exam period ends or change the end date.");
                    return;
                }
                
                Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
                confirmAlert.setTitle("Confirm Deactivate");
                confirmAlert.setHeaderText("Deactivate Exam");
                confirmAlert.setContentText("Are you sure you want to deactivate this exam?\nDeactivated exams will not be visible to students.\nYou can reactivate it later.");
                
                Optional<ButtonType> confirmResult = confirmAlert.showAndWait();
                if (confirmResult.isEmpty() || confirmResult.get() != ButtonType.OK) {
                    return;
                }
                
                message = "Exam deactivated successfully!";
            } else {
                message = "Exam activated successfully!";
            }
            
            Connection conn = DatabaseConnection.getConnection();
            String sql = "UPDATE exams SET is_active = ? WHERE exam_id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setBoolean(1, !exam.isActive());
            pstmt.setInt(2, exam.getExamId());
            
            int rowsAffected = pstmt.executeUpdate();
            
            if (rowsAffected > 0) {
                loadInstructorExams();
                updateStats();
                showAlert("Success", message);
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to update exam status!");
        }
    }

    private String getOrdinalSuffix(int number) {
        if (number >= 11 && number <= 13) {
            return "th";
        }
        switch (number % 10) {
            case 1: return "st";
            case 2: return "nd";
            case 3: return "rd";
            default: return "th";
        }
    }
    
    private boolean validateExamMarks(int examId) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            // Check if sum of question marks equals exam total marks
            String sql = """
                SELECT 
                    e.total_marks as exam_total,
                    COALESCE(SUM(q.marks), 0) as question_sum,
                    CASE 
                        WHEN e.total_marks = COALESCE(SUM(q.marks), 0) THEN 'VALID'
                        WHEN e.total_marks > COALESCE(SUM(q.marks), 0) THEN 'UNDER_ALLOCATED'
                        ELSE 'OVER_ALLOCATED'
                    END as status
                FROM exams e
                LEFT JOIN questions q ON e.exam_id = q.exam_id
                WHERE e.exam_id = ?
                GROUP BY e.exam_id, e.total_marks
                """;
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, examId);
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                int examTotal = rs.getInt("exam_total");
                int questionSum = rs.getInt("question_sum");
                String status = rs.getString("status");
                
                if (!status.equals("VALID")) {
                    int difference = Math.abs(examTotal - questionSum);
                    
                    Alert alert = new Alert(Alert.AlertType.WARNING);
                    alert.setTitle("Exam Marks Validation");
                    alert.setHeaderText("Marks Inconsistency Found");
                    alert.setContentText(String.format(
                        "Exam total marks: %d\n" +
                        "Sum of question marks: %d\n" +
                        "Difference: %d marks\n\n" +
                        "Status: %s\n\n" +
                        "Do you want to auto-fix this issue?",
                        examTotal, questionSum, difference, status
                    ));
                    
                    alert.getButtonTypes().clear();
                    alert.getButtonTypes().addAll(
                        new ButtonType("Auto-fix", ButtonBar.ButtonData.OK_DONE),
                        new ButtonType("Manual fix", ButtonBar.ButtonData.NO),
                        new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE)
                    );
                    
                    Optional<ButtonType> result = alert.showAndWait();
                    if (result.isPresent() && result.get().getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                        // Call stored procedure to fix
                        String fixSql = "CALL fix_exam_total_marks(?)";
                        CallableStatement cstmt = conn.prepareCall(fixSql);
                        cstmt.setInt(1, examId);
                        cstmt.execute();
                        
                        showAlert("Success", "Exam marks have been auto-fixed!");
                        return true;
                    } else if (result.isPresent() && result.get().getButtonData() == ButtonBar.ButtonData.NO) {
                        return false; // Let user fix manually
                    }
                }
            }
            
            return true; // Marks are valid
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to validate exam marks: " + e.getMessage());
            return false;
        }
    }
}