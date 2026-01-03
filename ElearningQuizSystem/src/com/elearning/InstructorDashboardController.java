package com.elearning;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Callback;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

public class InstructorDashboardController {
    
    @FXML private Label lblWelcome;
    @FXML private Label lblStats;
    @FXML private Button btnLogout;
    @FXML private Button btnCreateExam;
    @FXML private Button btnRefresh;
    @FXML private Button btnAddQuestion;
    @FXML private ComboBox<String> cmbExamsForResults;
    @FXML private Button btnViewResults;
    @FXML private Button btnExportResults;
    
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
    
    @FXML private VBox questionManagementPane;
    @FXML private ComboBox<String> cmbExamForQuestions;
    @FXML private TableView<Question> tblQuestions;
    @FXML private TableColumn<Question, Integer> colQuestionId;
    @FXML private TableColumn<Question, String> colQuestionText;
    @FXML private TableColumn<Question, String> colCorrectAnswer;
    @FXML private TableColumn<Question, Integer> colQuestionMarks;
    @FXML private TableColumn<Question, String> colQuestionActions;
    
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
        colTotalMarks.setCellValueFactory(new PropertyValueFactory<>("totalMarks"));
        colStatus.setCellValueFactory(cellData -> {
            Exam exam = cellData.getValue();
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
                    final Button btnManageQuestions = new Button("Questions");
                    final Button btnPublish = new Button("Publish");
                    final Button btnDelete = new Button("Delete");
                    final HBox buttonBox = new HBox(5, btnEdit, btnManageQuestions, btnPublish, btnDelete);
                    
                    {
                        btnEdit.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            editExam(exam);
                        });
                        
                        btnManageQuestions.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            loadQuestionsForExam(exam.getExamId());
                            cmbExamForQuestions.setValue(exam.getExamTitle());
                        });
                        
                        btnPublish.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            togglePublishExam(exam);
                        });
                        
                        btnDelete.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            deleteExam(exam);
                        });
                        
                        // Apply CSS classes instead of inline styles
                        btnEdit.getStyleClass().add("btn-primary");
                        btnManageQuestions.getStyleClass().add("btn-info");
                        btnPublish.getStyleClass().add("btn-success");
                        btnDelete.getStyleClass().add("btn-danger");
                    }
                    
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty) {
                            setGraphic(null);
                        } else {
                            Exam exam = getTableView().getItems().get(getIndex());
                            
                            // Update button text based on exam status
                            btnPublish.setText(exam.isPublished() ? "Unpublish" : "Publish");
                            if (exam.isPublished()) {
                                btnPublish.getStyleClass().remove("btn-success");
                                btnPublish.getStyleClass().add("btn-warning");
                            } else {
                                btnPublish.getStyleClass().remove("btn-warning");
                                btnPublish.getStyleClass().add("btn-success");
                            }
                            
                            // Disable delete if exam is published
                            btnDelete.setDisable(exam.isPublished());
                            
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
        
        colQuestionActions.setCellFactory(new Callback<>() {
            @Override
            public TableCell<Question, String> call(TableColumn<Question, String> param) {
                return new TableCell<>() {
                    final Button btnEdit = new Button("Edit");
                    final Button btnDelete = new Button("Delete");
                    final HBox buttonBox = new HBox(5, btnEdit, btnDelete);
                    
                    {
                        btnEdit.setOnAction(event -> {
                            Question question = getTableView().getItems().get(getIndex());
                            showQuestionDialog(question);
                        });
                        
                        btnDelete.setOnAction(event -> {
                            Question question = getTableView().getItems().get(getIndex());
                            deleteQuestion(question);
                        });
                        
                        btnEdit.getStyleClass().add("btn-primary");
                        btnDelete.getStyleClass().add("btn-danger");
                    }
                    
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty) {
                            setGraphic(null);
                        } else {
                            setGraphic(buttonBox);
                        }
                    }
                };
            }
        });
        
        tblQuestions.setItems(examQuestions);
    }
    
    private void loadInstructorExams() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT * FROM exams WHERE instructor_id = ? ORDER BY created_at DESC";
            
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
            root.getStyleClass().add("card");
            root.setStyle("-fx-padding: 20;");
            
            // Form fields
            TextField txtTitle = new TextField();
            txtTitle.setPromptText("Exam Title");
            txtTitle.getStyleClass().add("text-field");
            if (exam != null) txtTitle.setText(exam.getExamTitle());
            
            TextField txtDuration = new TextField();
            txtDuration.setPromptText("Duration (minutes)");
            txtDuration.getStyleClass().add("text-field");
            if (exam != null) txtDuration.setText(String.valueOf(exam.getDurationMinutes()));
            
            TextField txtTotalMarks = new TextField();
            txtTotalMarks.setPromptText("Total Marks");
            txtTotalMarks.getStyleClass().add("text-field");
            if (exam != null) txtTotalMarks.setText(String.valueOf(exam.getTotalMarks()));
            
            TextField txtPassingMarks = new TextField();
            txtPassingMarks.setPromptText("Passing Marks");
            txtPassingMarks.getStyleClass().add("text-field");
            if (exam != null) txtPassingMarks.setText(String.valueOf(exam.getPassingMarks()));
            
            DatePicker dpStartDate = new DatePicker();
            dpStartDate.setPromptText("Start Date");
            DatePicker dpEndDate = new DatePicker();
            dpEndDate.setPromptText("End Date");
            
            CheckBox chkPublished = new CheckBox("Publish Exam");
            if (exam != null) chkPublished.setSelected(exam.isPublished());
            
            Button btnSave = new Button("Save");
            btnSave.getStyleClass().add("btn-success");
            
            Button btnCancel = new Button("Cancel");
            btnCancel.getStyleClass().add("btn-secondary");
            
            HBox buttonBox = new HBox(10, btnSave, btnCancel);
            
            root.getChildren().addAll(
                new Label("Exam Details"),
                new Separator(),
                new Label("Exam Title:"), txtTitle,
                new Label("Duration (minutes):"), txtDuration,
                new Label("Total Marks:"), txtTotalMarks,
                new Label("Passing Marks:"), txtPassingMarks,
                new Label("Start Date:"), dpStartDate,
                new Label("End Date:"), dpEndDate,
                chkPublished,
                new Separator(),
                buttonBox
            );
            
            btnSave.setOnAction(event -> {
                if (saveExam(exam, txtTitle.getText(), txtDuration.getText(), 
                           txtTotalMarks.getText(), txtPassingMarks.getText(),
                           dpStartDate.getValue(), dpEndDate.getValue(), 
                           chkPublished.isSelected())) {
                    dialog.close();
                    loadInstructorExams();
                    loadExamTitles();
                    loadExamTitlesForQuestions();
                    updateStats();
                }
            });
            
            btnCancel.setOnAction(event -> dialog.close());
            
            Scene scene = new Scene(root, 400, 550);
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
                           boolean published) {
        
        // Validation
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
            
            if (existingExam == null) {
                // Insert new exam
                sql = "INSERT INTO exams (exam_title, instructor_id, duration_minutes, " +
                     "total_marks, passing_marks, start_date, end_date, is_published, created_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())";
                pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                pstmt.setString(1, title);
                pstmt.setInt(2, SessionManager.getInstance().getUserId());
                pstmt.setInt(3, duration);
                pstmt.setInt(4, totalMarks);
                pstmt.setInt(5, passingMarks);
                pstmt.setTimestamp(6, Timestamp.valueOf(startDate.atStartOfDay()));
                pstmt.setTimestamp(7, Timestamp.valueOf(endDate.atStartOfDay()));
                pstmt.setBoolean(8, published);
            } else {
                // Update existing exam
                sql = "UPDATE exams SET exam_title = ?, duration_minutes = ?, " +
                     "total_marks = ?, passing_marks = ?, start_date = ?, " +
                     "end_date = ?, is_published = ? WHERE exam_id = ?";
                pstmt = conn.prepareStatement(sql);
                pstmt.setString(1, title);
                pstmt.setInt(2, duration);
                pstmt.setInt(3, totalMarks);
                pstmt.setInt(4, passingMarks);
                pstmt.setTimestamp(5, Timestamp.valueOf(startDate.atStartOfDay()));
                pstmt.setTimestamp(6, Timestamp.valueOf(endDate.atStartOfDay()));
                pstmt.setBoolean(7, published);
                pstmt.setInt(8, existingExam.getExamId());
            }
            
            int rowsAffected = pstmt.executeUpdate();
            
            if (rowsAffected > 0) {
                if (existingExam == null) {
                    // Get the generated exam ID for adding questions
                    ResultSet generatedKeys = pstmt.getGeneratedKeys();
                    if (generatedKeys.next()) {
                        int newExamId = generatedKeys.getInt(1);
                        showAlert("Success", "Exam created successfully!\nExam ID: " + newExamId + 
                                  "\nYou can now add questions to this exam.");
                        
                        // Optionally open question dialog for this new exam
                        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
                        confirmAlert.setTitle("Add Questions");
                        confirmAlert.setHeaderText("Would you like to add questions now?");
                        confirmAlert.setContentText("You can add questions to the exam now or later from the Questions tab.");
                        
                        Optional<ButtonType> result = confirmAlert.showAndWait();
                        if (result.isPresent() && result.get() == ButtonType.OK) {
                            loadExamTitlesForQuestions();
                            for (Exam e : instructorExams) {
                                if (e.getExamId() == newExamId) {
                                    cmbExamForQuestions.setValue(e.getExamTitle());
                                    break;
                                }
                            }
                        }
                    }
                } else {
                    showAlert("Success", "Exam updated successfully!");
                }
                return true;
            }
            
        } catch (NumberFormatException e) {
            showAlert("Error", "Please enter valid numbers!");
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Database error: " + e.getMessage());
        }
        
        return false;
    }
    
    private boolean saveQuestion(Question existingQuestion, int examId, String questionText,
                               String optionA, String optionB, String optionC, String optionD,
                               String correctAnswer, String marksStr) {
        
        // Validation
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
                // Update existing question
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
        // Check if exam has questions before publishing
        try {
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
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm Delete");
        alert.setHeaderText("Delete Exam");
        alert.setContentText("Are you sure you want to delete this exam?\nThis will also delete all questions and results associated with this exam.\nThis action cannot be undone.");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                Connection conn = DatabaseConnection.getConnection();
                
                // First delete questions (due to foreign key constraints)
                String deleteQuestionsSql = "DELETE FROM questions WHERE exam_id = ?";
                PreparedStatement deleteQuestionsStmt = conn.prepareStatement(deleteQuestionsSql);
                deleteQuestionsStmt.setInt(1, exam.getExamId());
                deleteQuestionsStmt.executeUpdate();
                
                // Then delete the exam
                String deleteExamSql = "DELETE FROM exams WHERE exam_id = ?";
                PreparedStatement deleteExamStmt = conn.prepareStatement(deleteExamSql);
                deleteExamStmt.setInt(1, exam.getExamId());
                
                int rowsAffected = deleteExamStmt.executeUpdate();
                
                if (rowsAffected > 0) {
                    loadInstructorExams();
                    loadExamTitles();
                    loadExamTitlesForQuestions();
                    updateStats();
                    showAlert("Success", "Exam deleted successfully!");
                }
                
            } catch (SQLException e) {
                e.printStackTrace();
                showAlert("Error", "Failed to delete exam!");
            }
        }
    }
    
    private void deleteQuestion(Question question) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm Delete");
        alert.setHeaderText("Delete Question");
        alert.setContentText("Are you sure you want to delete this question?\nThis action cannot be undone.");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                Connection conn = DatabaseConnection.getConnection();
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
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT r.*, u.first_name, u.last_name " +
                        "FROM results r " +
                        "JOIN users u ON r.student_id = u.user_id " +
                        "JOIN exams e ON r.exam_id = e.exam_id " +
                        "WHERE e.exam_title = ? AND e.instructor_id = ? " +
                        "ORDER BY r.percentage DESC";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, examTitle);
            pstmt.setInt(2, SessionManager.getInstance().getUserId());
            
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
                result.setEndTime(rs.getTimestamp("end_time").toLocalDateTime());
                
                // Set student name
                result.setExamTitle(rs.getString("first_name") + " " + rs.getString("last_name"));
                
                examResults.add(result);
            }
            
            // Setup results table
            colStudentName.setCellValueFactory(new PropertyValueFactory<>("examTitle"));
            colStudentScore.setCellValueFactory(new PropertyValueFactory<>("score"));
            colStudentPercentage.setCellValueFactory(new PropertyValueFactory<>("percentage"));
            colStudentStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
            colSubmissionTime.setCellValueFactory(cellData -> {
                Result result = cellData.getValue();
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
                return new javafx.beans.property.SimpleStringProperty(
                    result.getEndTime().format(formatter)
                );
            });
            
            tblStudentResults.setItems(examResults);
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    @FXML
    private void handleExportResults() {
        String selectedExam = cmbExamsForResults.getValue();
        if (selectedExam == null) {
            showAlert("Error", "Please select an exam first!");
            return;
        }
        
        // Simple CSV export implementation
        try {
            StringBuilder csvContent = new StringBuilder();
            csvContent.append("Student Name,Score,Total Marks,Percentage,Status,Submission Time\n");
            
            for (Result result : examResults) {
                csvContent.append(String.format("\"%s\",%.2f,%d,%.2f%%,%s,%s\n",
                    result.getExamTitle(),
                    result.getScore(),
                    result.getTotalMarks(),
                    result.getPercentage(),
                    result.getStatus(),
                    result.getEndTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                ));
            }
            
            // In a real implementation, you would save this to a file
            // For now, just show a preview
            TextArea preview = new TextArea(csvContent.toString());
            preview.setEditable(false);
            preview.setPrefRowCount(20);
            
            VBox vbox = new VBox(10, new Label("CSV Export Preview - " + selectedExam), preview);
            vbox.setPadding(new javafx.geometry.Insets(10));
            
            Stage exportStage = new Stage();
            exportStage.setTitle("Export Results - " + selectedExam);
            exportStage.setScene(new Scene(vbox, 600, 400));
            exportStage.show();
            
            showAlert("Info", "Export ready! Copy the content or implement file saving.");
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to export results: " + e.getMessage());
        }
    }
    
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
        
        lblStats.setText(String.format("Exams: %d | Published: %d | Questions: %d", 
            totalExams, publishedExams, totalQuestions));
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
}