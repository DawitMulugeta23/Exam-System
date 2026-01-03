package com.elearning;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Callback;
import java.time.LocalTime;
import javafx.scene.control.DatePicker;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;

public class AdminDashboardController {
    
    @FXML private Label lblWelcome;
    @FXML private Label lblTotalUsers;
    @FXML private Label lblActiveExams;
    @FXML private Label lblLastUpdated;
    @FXML private StackPane contentArea;
    @FXML private Button btnLogout;
    @FXML private TableView<User> tblUsers; // Add this if not present
    
    private ObservableList<User> allUsers = FXCollections.observableArrayList();
    private ObservableList<Exam> allExams = FXCollections.observableArrayList();
    
    @FXML
    public void initialize() {
        SessionManager session = SessionManager.getInstance();
        if (session.getCurrentUser() != null) {
            lblWelcome.setText("Welcome, Admin " + session.getCurrentUser().getFirstName() + "!");
        } else {
            lblWelcome.setText("Welcome, Admin!");
        }
        
        // Set last updated timestamp
        lblLastUpdated.setText(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        
        // Load initial dashboard
        loadDashboard();
        updateStats();
    }
    
    // Navigation methods referenced in FXML
    @FXML
    public void loadDashboard() {
        try {
            VBox dashboardContent = new VBox(20);
            dashboardContent.setStyle("-fx-padding: 20;");
            
            // Statistics Cards Row
            HBox statsRow = new HBox(15);
            statsRow.setStyle("-fx-padding: 10 0;");
            
            // Create stat cards
            VBox totalUsersCard = createStatCard("👥 Total Users", getTotalUsers(), "#3498db", "users");
            VBox activeStudentsCard = createStatCard("🎓 Active Students", getActiveStudents(), "#2ecc71", "graduation-cap");
            VBox instructorsCard = createStatCard("👨‍🏫 Instructors", getActiveInstructors(), "#9b59b6", "chalkboard-teacher");
            VBox activeExamsCard = createStatCard("📝 Active Exams", getActiveExams(), "#e74c3c", "file-alt");
            VBox totalExamsCard = createStatCard("📚 Total Exams", getTotalExams(), "#f39c12", "books");
            VBox avgScoreCard = createStatCard("⭐ Avg Score", (int)getAverageScore(), "#1abc9c", "star");
            
            statsRow.getChildren().addAll(totalUsersCard, activeStudentsCard, instructorsCard, 
                                         activeExamsCard, totalExamsCard, avgScoreCard);
            
            // Charts Row
            HBox chartsRow = new HBox(20);
            chartsRow.setPrefHeight(350);
            
            PieChart userDistributionChart = createUserDistributionChart();
            BarChart<String, Number> examStatsChart = createExamStatsChart();
            LineChart<String, Number> performanceChart = createPerformanceTrendChart();
            
            chartsRow.getChildren().addAll(userDistributionChart, examStatsChart, performanceChart);
            
            // Recent Activity Section
            VBox activitySection = new VBox(10);
            activitySection.setStyle("-fx-padding: 20; -fx-background-color: white; -fx-background-radius: 10;");
            
            Label activityLabel = new Label("📊 Recent System Activity");
            activityLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            TableView<Map<String, Object>> activityTable = createActivityTable();
            
            activitySection.getChildren().addAll(activityLabel, activityTable);
            
            // Quick Actions
            HBox quickActions = new HBox(15);
            quickActions.setStyle("-fx-padding: 15; -fx-background-color: #ecf0f1; -fx-background-radius: 10;");
            
            Button btnAddUser = createQuickActionButton("➕ Add New User", "#3498db", this::handleAddUser);
            Button btnCreateExam = createQuickActionButton("📝 Create Exam", "#2ecc71", this::handleCreateExam);
            Button btnViewReports = createQuickActionButton("📊 Generate Reports", "#9b59b6", this::handleGenerateReports);
            Button btnSystemSettings = createQuickActionButton("⚙️ System Settings", "#f39c12", this::handleSystemSettings);
            
            quickActions.getChildren().addAll(btnAddUser, btnCreateExam, btnViewReports, btnSystemSettings);
            
            // Assemble dashboard
            dashboardContent.getChildren().addAll(
                statsRow,
                new Separator(),
                chartsRow,
                new Separator(),
                activitySection,
                new Separator(),
                quickActions
            );
            
            contentArea.getChildren().setAll(new ScrollPane(dashboardContent));
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load dashboard: " + e.getMessage());
        }
    }
    
    @FXML
    public void loadUserManagement() {
        try {
            VBox userManagementContent = new VBox(15);
            userManagementContent.setStyle("-fx-padding: 20;");
            
            // Header with search and add button
            HBox header = new HBox(10);
            header.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            
            TextField txtSearch = new TextField();
            txtSearch.setPromptText("Search users...");
            txtSearch.setPrefWidth(300);
            
            Button btnSearch = new Button("🔍 Search");
            btnSearch.setStyle("-fx-background-color: #3498db; -fx-text-fill: white;");
            btnSearch.setOnAction(e -> searchUsers(txtSearch.getText()));
            
            Button btnAddUser = new Button("➕ Add User");
            btnAddUser.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white;");
            btnAddUser.setOnAction(e -> handleAddUser());
            
            Button btnRefresh = new Button("🔄 Refresh");
            btnRefresh.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white;");
            btnRefresh.setOnAction(e -> loadUsers());
            
            header.getChildren().addAll(txtSearch, btnSearch, btnAddUser, btnRefresh);
            
            // Users Table
            TableView<User> usersTable = new TableView<>();
            setupUsersTable(usersTable);
            
            // Load users
            loadUsers(usersTable);
            
            userManagementContent.getChildren().addAll(
                new Label("👥 User Management"),
                header,
                usersTable
            );
            
            contentArea.getChildren().setAll(userManagementContent);
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load user management: " + e.getMessage());
        }
    }
    
    @FXML
    public void loadExamManagement() {
        try {
            // Create main container with scroll
            ScrollPane scrollPane = new ScrollPane();
            scrollPane.setFitToWidth(true);
            scrollPane.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
            
            VBox mainContent = new VBox(20);
            mainContent.setStyle("-fx-padding: 25; -fx-background-color: #f5f7fa;");
            
            // Header section
            Label headerLabel = new Label("📝 Exam Management");
            headerLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            // Search and Filter section
            VBox filterSection = new VBox(15);
            filterSection.setStyle("-fx-padding: 20; -fx-background-color: white; -fx-background-radius: 10;");
            
            HBox searchBox = new HBox(10);
            searchBox.setAlignment(Pos.CENTER_LEFT);
            
            TextField txtSearch = new TextField();
            txtSearch.setPromptText("Search exams by title, instructor, or ID...");
            txtSearch.setPrefWidth(300);
            txtSearch.setStyle("-fx-background-radius: 5; -fx-border-radius: 5;");
            
            ComboBox<String> cmbStatusFilter = new ComboBox<>();
            cmbStatusFilter.getItems().addAll("All Status", "Active", "Published", "Draft", "Completed", "Upcoming");
            cmbStatusFilter.setValue("All Status");
            cmbStatusFilter.setPrefWidth(150);
            
            ComboBox<String> cmbInstructorFilter = new ComboBox<>();
            cmbInstructorFilter.setPromptText("All Instructors");
            cmbInstructorFilter.setPrefWidth(200);
            
            // Load instructors for filter
            loadInstructorsForFilter(cmbInstructorFilter);
            
            DatePicker dpDateFrom = new DatePicker();
            dpDateFrom.setPromptText("From Date");
            dpDateFrom.setPrefWidth(120);
            
            DatePicker dpDateTo = new DatePicker();
            dpDateTo.setPromptText("To Date");
            dpDateTo.setPrefWidth(120);
            
            Button btnSearch = new Button("🔍 Search");
            btnSearch.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold;");
            
            Button btnClear = new Button("Clear Filters");
            btnClear.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
            
            searchBox.getChildren().addAll(
                new Label("Search:"), txtSearch,
                new Label("Status:"), cmbStatusFilter,
                new Label("Instructor:"), cmbInstructorFilter,
                new Label("Date Range:"), dpDateFrom, new Label("to"), dpDateTo,
                btnSearch, btnClear
            );
            
            // Action buttons
            HBox actionButtons = new HBox(10);
            actionButtons.setAlignment(Pos.CENTER_LEFT);
            
            Button btnCreateExam = new Button("➕ Create New Exam");
            btnCreateExam.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
            
            Button btnBulkActions = new Button("⚙️ Bulk Actions");
            btnBulkActions.setStyle("-fx-background-color: #9b59b6; -fx-text-fill: white;");
            
            Button btnRefresh = new Button("🔄 Refresh");
            btnRefresh.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white;");
            
            Button btnExport = new Button("📊 Export to CSV");
            btnExport.setStyle("-fx-background-color: #34495e; -fx-text-fill: white;");
            
            actionButtons.getChildren().addAll(btnCreateExam, btnBulkActions, btnRefresh, btnExport);
            
            // Statistics cards
            HBox statsContainer = new HBox(15);
            statsContainer.setAlignment(Pos.CENTER);
            
            // Create stat cards
            VBox totalExamsCard = createExamStatCard("Total Exams", "0", "#3498db");
            VBox activeExamsCard = createExamStatCard("Active Exams", "0", "#2ecc71");
            VBox avgQuestionsCard = createExamStatCard("Avg Questions", "0", "#9b59b6");
            VBox avgScoreCard = createExamStatCard("Avg Score", "0%", "#e74c3c");
            
            statsContainer.getChildren().addAll(totalExamsCard, activeExamsCard, avgQuestionsCard, avgScoreCard);
            
            // Exams table
            TableView<Exam> examsTable = new TableView<>();
            examsTable.setStyle("-fx-background-color: white; -fx-border-radius: 5;");
            examsTable.setPrefHeight(400);
            
            // Setup table columns
            setupExamsTable(examsTable);
            
            // Load exam data
            loadAllExams(examsTable);
            
            // Update statistics
            updateExamStatistics(totalExamsCard, activeExamsCard, avgQuestionsCard, avgScoreCard);
            
            // Event handlers
            btnSearch.setOnAction(e -> {
                searchExams(txtSearch.getText(), cmbStatusFilter.getValue(), 
                           cmbInstructorFilter.getValue(), dpDateFrom.getValue(), dpDateTo.getValue());
            });
            
            btnClear.setOnAction(e -> {
                txtSearch.clear();
                cmbStatusFilter.setValue("All Status");
                cmbInstructorFilter.setValue("All Instructors");
                dpDateFrom.setValue(null);
                dpDateTo.setValue(null);
                loadAllExams(examsTable);
            });
            
            btnCreateExam.setOnAction(e -> handleCreateExam());
            btnBulkActions.setOnAction(e -> showBulkActionsDialog());
            btnRefresh.setOnAction(e -> {
                loadAllExams(examsTable);
                updateExamStatistics(totalExamsCard, activeExamsCard, avgQuestionsCard, avgScoreCard);
            });
            
            btnExport.setOnAction(e -> exportExamsToCSV());
            
            // Assemble the UI
            filterSection.getChildren().addAll(
                new Label("Filter Exams"),
                new Separator(),
                searchBox,
                actionButtons
            );
            
            mainContent.getChildren().addAll(
                headerLabel,
                statsContainer,
                filterSection,
                new Label("Exam List"),
                examsTable
            );
            
            scrollPane.setContent(mainContent);
            contentArea.getChildren().setAll(scrollPane);
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load exam management interface: " + e.getMessage());
        }
    }

    // Helper method to create stat cards for exams
    private VBox createExamStatCard(String title, String value, String color) {
        VBox card = new VBox(10);
        card.setAlignment(Pos.CENTER);
        card.setStyle("-fx-background-color: white; -fx-padding: 20; -fx-background-radius: 10; " +
                     "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 10, 0, 0, 0);");
        card.setPrefWidth(200);
        card.setPrefHeight(100);
        
        Label titleLabel = new Label(title);
        titleLabel.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 14px;");
        
        Label valueLabel = new Label(value);
        valueLabel.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 28px; -fx-font-weight: bold;");
        
        card.getChildren().addAll(titleLabel, valueLabel);
        return card;
    }

    // Setup exams table columns
    private void setupExamsTable(TableView<Exam> table) {
        TableColumn<Exam, Integer> colExamId = new TableColumn<>("ID");
        colExamId.setPrefWidth(60);
        colExamId.setCellValueFactory(new PropertyValueFactory<>("examId"));
        
        TableColumn<Exam, String> colExamTitle = new TableColumn<>("Title");
        colExamTitle.setPrefWidth(200);
        colExamTitle.setCellValueFactory(new PropertyValueFactory<>("examTitle"));
        
        TableColumn<Exam, String> colInstructor = new TableColumn<>("Instructor");
        colInstructor.setPrefWidth(150);
        colInstructor.setCellValueFactory(cellData -> {
            try {
                Connection conn = DatabaseConnection.getConnection();
                String sql = "SELECT CONCAT(first_name, ' ', last_name) as name FROM users WHERE user_id = ?";
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, cellData.getValue().getInstructorId());
                ResultSet rs = pstmt.executeQuery();
                return new javafx.beans.property.SimpleStringProperty(
                    rs.next() ? rs.getString("name") : "Unknown"
                );
            } catch (SQLException e) {
                return new javafx.beans.property.SimpleStringProperty("Error");
            }
        });
        
        TableColumn<Exam, String> colStartDate = new TableColumn<>("Start Date");
        colStartDate.setPrefWidth(120);
        colStartDate.setCellValueFactory(cellData -> {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/dd/yy HH:mm");
            return new javafx.beans.property.SimpleStringProperty(
                cellData.getValue().getStartDate().format(formatter)
            );
        });
        
        TableColumn<Exam, String> colEndDate = new TableColumn<>("End Date");
        colEndDate.setPrefWidth(120);
        colEndDate.setCellValueFactory(cellData -> {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/dd/yy HH:mm");
            return new javafx.beans.property.SimpleStringProperty(
                cellData.getValue().getEndDate().format(formatter)
            );
        });
        
        TableColumn<Exam, Integer> colDuration = new TableColumn<>("Duration (min)");
        colDuration.setPrefWidth(100);
        colDuration.setCellValueFactory(new PropertyValueFactory<>("durationMinutes"));
        
        TableColumn<Exam, Integer> colTotalMarks = new TableColumn<>("Total Marks");
        colTotalMarks.setPrefWidth(80);
        colTotalMarks.setCellValueFactory(new PropertyValueFactory<>("totalMarks"));
        
        TableColumn<Exam, String> colStatus = new TableColumn<>("Status");
        colStatus.setPrefWidth(100);
        colStatus.setCellValueFactory(cellData -> {
            Exam exam = cellData.getValue();
            LocalDateTime now = LocalDateTime.now();
            String status;
            
            if (!exam.isPublished()) {
                status = "Draft";
            } else if (now.isBefore(exam.getStartDate())) {
                status = "Upcoming";
            } else if (now.isAfter(exam.getEndDate())) {
                status = "Completed";
            } else {
                status = "Active";
            }
            
            return new javafx.beans.property.SimpleStringProperty(status);
        });
        
        TableColumn<Exam, String> colActions = new TableColumn<>("Actions");
        colActions.setPrefWidth(200);
        colActions.setCellFactory(new Callback<>() {
            @Override
            public TableCell<Exam, String> call(TableColumn<Exam, String> param) {
                return new TableCell<>() {
                    final Button btnEdit = new Button("Edit");
                    final Button btnView = new Button("View");
                    final Button btnToggle = new Button("Toggle");
                    final HBox buttonBox = new HBox(5, btnEdit, btnView, btnToggle);
                    
                    {
                        btnEdit.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            // TODO: Implement edit exam
                            showAlert("Info", "Edit exam feature coming soon");
                        });
                        
                        btnView.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            // TODO: Implement view exam details
                            showAlert("Info", "View exam details feature coming soon");
                        });
                        
                        btnToggle.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            toggleExamStatus(exam);
                        });
                        
                        btnEdit.setStyle("-fx-background-color: #3498db; -fx-text-fill: white;");
                        btnView.setStyle("-fx-background-color: #9b59b6; -fx-text-fill: white;");
                        btnToggle.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white;");
                    }
                    
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty) {
                            setGraphic(null);
                        } else {
                            Exam exam = getTableView().getItems().get(getIndex());
                            btnToggle.setText(exam.isPublished() ? "Unpublish" : "Publish");
                            setGraphic(buttonBox);
                        }
                    }
                };
            }
        });
        
        table.getColumns().addAll(colExamId, colExamTitle, colInstructor, colStartDate, 
                                 colEndDate, colDuration, colTotalMarks, colStatus, colActions);
    }

    // Load all exams
    private void loadAllExams(TableView<Exam> examsTable) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT e.* FROM exams e ORDER BY e.created_at DESC";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();
            
            allExams.clear();
            
            while (rs.next()) {
                Exam exam = new Exam();
                exam.setExamId(rs.getInt("exam_id"));
                exam.setExamTitle(rs.getString("exam_title"));
                exam.setInstructorId(rs.getInt("instructor_id"));
                exam.setDurationMinutes(rs.getInt("duration_minutes"));
                exam.setTotalMarks(rs.getInt("total_marks"));
                exam.setPassingMarks(rs.getInt("passing_marks"));
                exam.setStartDate(rs.getTimestamp("start_date").toLocalDateTime());
                exam.setEndDate(rs.getTimestamp("end_date").toLocalDateTime());
                exam.setPublished(rs.getBoolean("is_published"));
                exam.setCreatedAt(rs.getTimestamp("created_at") != null ? 
                                 rs.getTimestamp("created_at").toLocalDateTime() : LocalDateTime.now());
                
                allExams.add(exam);
            }
            
            examsTable.setItems(allExams);
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // Load instructors for filter
    private void loadInstructorsForFilter(ComboBox<String> comboBox) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT DISTINCT CONCAT(first_name, ' ', last_name) as name " +
                        "FROM users WHERE user_type = 'instructor' AND is_active = true " +
                        "ORDER BY name";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();
            
            ObservableList<String> instructors = FXCollections.observableArrayList();
            instructors.add("All Instructors");
            
            while (rs.next()) {
                instructors.add(rs.getString("name"));
            }
            
            comboBox.setItems(instructors);
            comboBox.setValue("All Instructors");
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // Enhanced search exams with date range
    private void searchExams(String keyword, String statusFilter, String instructorFilter, 
                            LocalDate dateFrom, LocalDate dateTo) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            StringBuilder sql = new StringBuilder("""
                SELECT e.*, CONCAT(u.first_name, ' ', u.last_name) as instructor_name
                FROM exams e
                LEFT JOIN users u ON e.instructor_id = u.user_id
                WHERE 1=1
                """);
            
            java.util.List<Object> params = new ArrayList<>();
            
            // Keyword search
            if (keyword != null && !keyword.trim().isEmpty()) {
                sql.append(" AND (LOWER(e.exam_title) LIKE ? OR LOWER(u.first_name) LIKE ? OR LOWER(u.last_name) LIKE ?)");
                String searchTerm = "%" + keyword.toLowerCase() + "%";
                params.add(searchTerm);
                params.add(searchTerm);
                params.add(searchTerm);
            }
            
            // Status filter
            if (!"All Status".equals(statusFilter)) {
                LocalDateTime now = LocalDateTime.now();
                switch (statusFilter) {
                    case "Active":
                        sql.append(" AND e.is_published = true AND e.start_date <= ? AND e.end_date >= ?");
                        params.add(now);
                        params.add(now);
                        break;
                    case "Published":
                        sql.append(" AND e.is_published = true");
                        break;
                    case "Draft":
                        sql.append(" AND e.is_published = false");
                        break;
                    case "Completed":
                        sql.append(" AND e.is_published = true AND e.end_date < ?");
                        params.add(now);
                        break;
                    case "Upcoming":
                        sql.append(" AND e.is_published = true AND e.start_date > ?");
                        params.add(now);
                        break;
                }
            }
            
            // Instructor filter
            if (instructorFilter != null && !"All Instructors".equals(instructorFilter)) {
                sql.append(" AND CONCAT(u.first_name, ' ', u.last_name) = ?");
                params.add(instructorFilter);
            }
            
            // Date range filter
            if (dateFrom != null) {
                sql.append(" AND DATE(e.start_date) >= ?");
                params.add(dateFrom);
            }
            
            if (dateTo != null) {
                sql.append(" AND DATE(e.end_date) <= ?");
                params.add(dateTo);
            }
            
            sql.append(" ORDER BY e.created_at DESC");
            
            PreparedStatement pstmt = conn.prepareStatement(sql.toString());
            for (int i = 0; i < params.size(); i++) {
                Object param = params.get(i);
                if (param instanceof LocalDateTime) {
                    pstmt.setTimestamp(i + 1, Timestamp.valueOf((LocalDateTime) param));
                } else if (param instanceof LocalDate) {
                    pstmt.setDate(i + 1, Date.valueOf((LocalDate) param));
                } else {
                    pstmt.setString(i + 1, (String) param);
                }
            }
            
            ResultSet rs = pstmt.executeQuery();
            allExams.clear();
            
            while (rs.next()) {
                Exam exam = new Exam();
                exam.setExamId(rs.getInt("exam_id"));
                exam.setExamTitle(rs.getString("exam_title"));
                exam.setInstructorId(rs.getInt("instructor_id"));
                exam.setDurationMinutes(rs.getInt("duration_minutes"));
                exam.setTotalMarks(rs.getInt("total_marks"));
                exam.setPassingMarks(rs.getInt("passing_marks"));
                exam.setStartDate(rs.getTimestamp("start_date").toLocalDateTime());
                exam.setEndDate(rs.getTimestamp("end_date").toLocalDateTime());
                exam.setPublished(rs.getBoolean("is_published"));
                exam.setCreatedAt(rs.getTimestamp("created_at") != null ? 
                                 rs.getTimestamp("created_at").toLocalDateTime() : LocalDateTime.now());
                
                allExams.add(exam);
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Search Error", "Failed to search exams: " + e.getMessage());
        }
    }

    // Update exam statistics
    private void updateExamStatistics(VBox totalExamsCard, VBox activeExamsCard, 
                                     VBox avgQuestionsCard, VBox avgScoreCard) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            // Total exams
            String totalSql = "SELECT COUNT(*) as total FROM exams";
            Statement totalStmt = conn.createStatement();
            ResultSet rs = totalStmt.executeQuery(totalSql);
            if (rs.next()) {
                updateExamStatCard(totalExamsCard, rs.getString("total"));
            }
            
            // Active exams
            String activeSql = """
                SELECT COUNT(*) as active FROM exams 
                WHERE is_published = true 
                AND start_date <= NOW() 
                AND end_date >= NOW()
                """;
            Statement activeStmt = conn.createStatement();
            rs = activeStmt.executeQuery(activeSql);
            if (rs.next()) {
                updateExamStatCard(activeExamsCard, rs.getString("active"));
            }
            
            // Average questions
            String avgQuestionsSql = """
                SELECT COALESCE(AVG(question_count), 0) as avg_questions 
                FROM (
                    SELECT COUNT(*) as question_count 
                    FROM questions 
                    GROUP BY exam_id
                ) as counts
                """;
            Statement avgQuestionsStmt = conn.createStatement();
            rs = avgQuestionsStmt.executeQuery(avgQuestionsSql);
            if (rs.next()) {
                updateExamStatCard(avgQuestionsCard, String.format("%.1f", rs.getDouble("avg_questions")));
            }
            
            // Average score
            String avgScoreSql = """
                SELECT COALESCE(AVG(percentage), 0) as avg_score 
                FROM results 
                WHERE percentage IS NOT NULL
                """;
            Statement avgScoreStmt = conn.createStatement();
            rs = avgScoreStmt.executeQuery(avgScoreSql);
            if (rs.next()) {
                updateExamStatCard(avgScoreCard, String.format("%.1f%%", rs.getDouble("avg_score")));
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // Update stat card value for exams
    private void updateExamStatCard(VBox card, String newValue) {
        if (card.getChildren().size() >= 2) {
            Label valueLabel = (Label) card.getChildren().get(1);
            valueLabel.setText(newValue);
        }
    }

    // Export exams to CSV
    private void exportExamsToCSV() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = """
                SELECT 
                    e.exam_id,
                    e.exam_title,
                    CONCAT(u.first_name, ' ', u.last_name) as instructor,
                    e.duration_minutes,
                    e.total_marks,
                    e.passing_marks,
                    e.start_date,
                    e.end_date,
                    CASE WHEN e.is_published THEN 'Published' ELSE 'Draft' END as status,
                    (SELECT COUNT(*) FROM questions q WHERE q.exam_id = e.exam_id) as question_count,
                    (SELECT COUNT(*) FROM results r WHERE r.exam_id = e.exam_id) as attempt_count,
                    COALESCE((SELECT AVG(percentage) FROM results r WHERE r.exam_id = e.exam_id), 0) as avg_score
                FROM exams e
                LEFT JOIN users u ON e.instructor_id = u.user_id
                ORDER BY e.created_at DESC
                """;
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();
            
            StringBuilder csv = new StringBuilder();
            csv.append("Exam ID,Title,Instructor,Duration (min),Total Marks,Passing Marks,Start Date,End Date,Status,Questions,Attempts,Avg Score\n");
            
            DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            
            while (rs.next()) {
                csv.append(String.format("%d,\"%s\",\"%s\",%d,%d,%d,\"%s\",\"%s\",\"%s\",%d,%d,%.2f%%\n",
                    rs.getInt("exam_id"),
                    escapeCsv(rs.getString("exam_title")),
                    escapeCsv(rs.getString("instructor")),
                    rs.getInt("duration_minutes"),
                    rs.getInt("total_marks"),
                    rs.getInt("passing_marks"),
                    rs.getTimestamp("start_date").toLocalDateTime().format(dateFormatter),
                    rs.getTimestamp("end_date").toLocalDateTime().format(dateFormatter),
                    rs.getString("status"),
                    rs.getInt("question_count"),
                    rs.getInt("attempt_count"),
                    rs.getDouble("avg_score")
                ));
            }
            
            // Show CSV in dialog
            Stage exportStage = new Stage();
            exportStage.setTitle("Export Exams to CSV");
            
            VBox root = new VBox(20);
            root.setStyle("-fx-padding: 20; -fx-background-color: white;");
            
            Label titleLabel = new Label("CSV Export");
            titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
            
            TextArea csvArea = new TextArea(csv.toString());
            csvArea.setEditable(false);
            csvArea.setPrefRowCount(20);
            csvArea.setStyle("-fx-font-family: 'Monospaced'; -fx-font-size: 12px;");
            
            HBox buttonBox = new HBox(10);
            buttonBox.setAlignment(Pos.CENTER_RIGHT);
            
            Button btnCopy = new Button("📋 Copy to Clipboard");
            btnCopy.setStyle("-fx-background-color: #3498db; -fx-text-fill: white;");
            btnCopy.setOnAction(e -> {
                Clipboard clipboard = Clipboard.getSystemClipboard();
                ClipboardContent content = new ClipboardContent();
                content.putString(csv.toString());
                clipboard.setContent(content);
                showAlert("Success", "CSV data copied to clipboard!");
            });
            
            Button btnClose = new Button("Close");
            btnClose.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
            btnClose.setOnAction(e -> exportStage.close());
            
            buttonBox.getChildren().addAll(btnCopy, btnClose);
            
            root.getChildren().addAll(titleLabel, csvArea, buttonBox);
            
            Scene scene = new Scene(root, 800, 600);
            exportStage.setScene(scene);
            exportStage.show();
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Export Error", "Failed to export exams: " + e.getMessage());
        }
    }

    // Helper method to escape CSV values
    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    // Format duration helper method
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

    // Create exam dialog
    private void handleCreateExam() {
        Stage dialog = new Stage();
        dialog.setTitle("Create New Exam");
        dialog.initModality(Modality.APPLICATION_MODAL);
        
        VBox root = new VBox(15);
        root.setStyle("-fx-padding: 25; -fx-background-color: white;");
        root.setPrefWidth(500);
        
        Label titleLabel = new Label("Create New Exam");
        titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        
        // Form fields
        TextField txtExamTitle = new TextField();
        txtExamTitle.setPromptText("Enter exam title");
        txtExamTitle.setPrefWidth(400);
        
        ComboBox<String> cmbInstructor = new ComboBox<>();
        cmbInstructor.setPromptText("Select instructor");
        cmbInstructor.setPrefWidth(400);
        loadInstructors(cmbInstructor);
        
        HBox durationBox = new HBox(10);
        TextField txtDuration = new TextField();
        txtDuration.setPromptText("Duration in minutes");
        txtDuration.setPrefWidth(150);
        
        Label durationLabel = new Label("minutes (1-180)");
        durationLabel.setStyle("-fx-text-fill: #7f8c8d;");
        durationBox.getChildren().addAll(txtDuration, durationLabel);
        
        HBox marksBox = new HBox(10);
        TextField txtTotalMarks = new TextField();
        txtTotalMarks.setPromptText("Total marks");
        txtTotalMarks.setPrefWidth(150);
        
        TextField txtPassingMarks = new TextField();
        txtPassingMarks.setPromptText("Passing marks");
        txtPassingMarks.setPrefWidth(150);
        marksBox.getChildren().addAll(txtTotalMarks, txtPassingMarks);
        
        // Date and time controls - Use TextFields for time since TimePicker might not be available
        VBox dateTimeBox = new VBox(10);
        
        HBox startDateTimeBox = new HBox(10);
        DatePicker dpStartDate = new DatePicker();
        dpStartDate.setPromptText("Start date");
        TextField txtStartTime = new TextField();
        txtStartTime.setPromptText("HH:mm (24h format)");
        startDateTimeBox.getChildren().addAll(
            new VBox(5, new Label("Start Date:"), dpStartDate),
            new VBox(5, new Label("Start Time:"), txtStartTime)
        );
        
        HBox endDateTimeBox = new HBox(10);
        DatePicker dpEndDate = new DatePicker();
        dpEndDate.setPromptText("End date");
        TextField txtEndTime = new TextField();
        txtEndTime.setPromptText("HH:mm (24h format)");
        endDateTimeBox.getChildren().addAll(
            new VBox(5, new Label("End Date:"), dpEndDate),
            new VBox(5, new Label("End Time:"), txtEndTime)
        );
        
        dateTimeBox.getChildren().addAll(
            new Label("Exam Schedule:"),
            startDateTimeBox,
            endDateTimeBox
        );
        
        CheckBox chkPublished = new CheckBox("Publish exam immediately");
        
        HBox buttonBox = new HBox(15);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);
        
        Button btnCreate = new Button("Create Exam");
        btnCreate.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
        btnCreate.setPrefWidth(120);
        
        Button btnCancel = new Button("Cancel");
        btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
        btnCancel.setPrefWidth(120);
        
        buttonBox.getChildren().addAll(btnCancel, btnCreate);
        
        // Validation labels
        Label validationLabel = new Label();
        validationLabel.setStyle("-fx-text-fill: #e74c3c;");
        
        // Add components to root
        root.getChildren().addAll(
            titleLabel,
            new Separator(),
            new Label("Exam Title:"),
            txtExamTitle,
            new Label("Instructor:"),
            cmbInstructor,
            new Label("Duration:"),
            durationBox,
            new Label("Marks:"),
            marksBox,
            dateTimeBox,
            chkPublished,
            validationLabel,
            new Separator(),
            buttonBox
        );
        
        // Event handlers
        btnCreate.setOnAction(e -> {
            if (validateExamForm(txtExamTitle, cmbInstructor, txtDuration, txtTotalMarks, 
                               txtPassingMarks, dpStartDate, txtStartTime, dpEndDate, txtEndTime, validationLabel)) {
                // Create exam logic here
                createExam(
                    txtExamTitle.getText(),
                    cmbInstructor.getValue(),
                    Integer.parseInt(txtDuration.getText()),
                    Integer.parseInt(txtTotalMarks.getText()),
                    Integer.parseInt(txtPassingMarks.getText()),
                    dpStartDate.getValue(),
                    txtStartTime.getText(),
                    dpEndDate.getValue(),
                    txtEndTime.getText(),
                    chkPublished.isSelected()
                );
                showAlert("Success", "Exam created successfully!");
                dialog.close();
                loadExamManagement();
            }
        });
        
        btnCancel.setOnAction(e -> dialog.close());
        
        Scene scene = new Scene(root);
        dialog.setScene(scene);
        dialog.showAndWait();
    }

    // Create exam in database
    private boolean createExam(String title, String instructorName, int duration, 
                             int totalMarks, int passingMarks, LocalDate startDate, 
                             String startTime, LocalDate endDate, String endTime, 
                             boolean published) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            // Get instructor ID
            int instructorId = getInstructorId(instructorName);
            if (instructorId == -1) {
                showAlert("Error", "Instructor not found!");
                return false;
            }
            
            // Parse time strings
            LocalTime startLocalTime = LocalTime.parse(startTime);
            LocalTime endLocalTime = LocalTime.parse(endTime);
            
            LocalDateTime startDateTime = LocalDateTime.of(startDate, startLocalTime);
            LocalDateTime endDateTime = LocalDateTime.of(endDate, endLocalTime);
            
            String sql = "INSERT INTO exams (exam_title, instructor_id, duration_minutes, " +
                        "total_marks, passing_marks, start_date, end_date, is_published, created_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, title);
            pstmt.setInt(2, instructorId);
            pstmt.setInt(3, duration);
            pstmt.setInt(4, totalMarks);
            pstmt.setInt(5, passingMarks);
            pstmt.setTimestamp(6, Timestamp.valueOf(startDateTime));
            pstmt.setTimestamp(7, Timestamp.valueOf(endDateTime));
            pstmt.setBoolean(8, published);
            
            int rowsAffected = pstmt.executeUpdate();
            return rowsAffected > 0;
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to create exam: " + e.getMessage());
            return false;
        }
    }

    // Get instructor ID from name
    private int getInstructorId(String instructorName) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT user_id FROM users WHERE CONCAT(first_name, ' ', last_name) = ? AND user_type = 'instructor'";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, instructorName);
            
            ResultSet rs = pstmt.executeQuery();
            return rs.next() ? rs.getInt("user_id") : -1;
            
        } catch (SQLException e) {
            e.printStackTrace();
            return -1;
        }
    }

    // Validate exam form
    private boolean validateExamForm(TextField txtTitle, ComboBox<String> cmbInstructor, 
                                   TextField txtDuration, TextField txtTotalMarks, TextField txtPassingMarks,
                                   DatePicker dpStartDate, TextField txtStartTime, 
                                   DatePicker dpEndDate, TextField txtEndTime, Label validationLabel) {
        
        validationLabel.setText("");
        
        // Check required fields
        if (txtTitle.getText().trim().isEmpty()) {
            validationLabel.setText("Exam title is required");
            txtTitle.requestFocus();
            return false;
        }
        
        if (cmbInstructor.getValue() == null) {
            validationLabel.setText("Please select an instructor");
            cmbInstructor.requestFocus();
            return false;
        }
        
        // Validate duration
        try {
            int duration = Integer.parseInt(txtDuration.getText());
            if (duration < 1 || duration > 180) {
                validationLabel.setText("Duration must be between 1 and 180 minutes");
                txtDuration.requestFocus();
                return false;
            }
        } catch (NumberFormatException e) {
            validationLabel.setText("Please enter a valid duration");
            txtDuration.requestFocus();
            return false;
        }
        
        // Validate marks
        try {
            int totalMarks = Integer.parseInt(txtTotalMarks.getText());
            int passingMarks = Integer.parseInt(txtPassingMarks.getText());
            
            if (totalMarks <= 0) {
                validationLabel.setText("Total marks must be positive");
                txtTotalMarks.requestFocus();
                return false;
            }
            
            if (passingMarks < 0 || passingMarks > totalMarks) {
                validationLabel.setText("Passing marks must be between 0 and total marks");
                txtPassingMarks.requestFocus();
                return false;
            }
        } catch (NumberFormatException e) {
            validationLabel.setText("Please enter valid marks");
            return false;
        }
        
        // Validate dates
        if (dpStartDate.getValue() == null || txtStartTime.getText().trim().isEmpty() ||
            dpEndDate.getValue() == null || txtEndTime.getText().trim().isEmpty()) {
            validationLabel.setText("Please select all date and time fields");
            return false;
        }
        
        try {
            // Parse times
            LocalTime startLocalTime = LocalTime.parse(txtStartTime.getText());
            LocalTime endLocalTime = LocalTime.parse(txtEndTime.getText());
            
            LocalDateTime startDateTime = LocalDateTime.of(dpStartDate.getValue(), startLocalTime);
            LocalDateTime endDateTime = LocalDateTime.of(dpEndDate.getValue(), endLocalTime);
            
            if (!endDateTime.isAfter(startDateTime)) {
                validationLabel.setText("End date/time must be after start date/time");
                return false;
            }
            
            // Check if start time is in the future
            if (startDateTime.isBefore(LocalDateTime.now())) {
                validationLabel.setText("Start time cannot be in the past");
                return false;
            }
            
            // Check minimum exam duration (5 minutes)
            java.time.Duration duration = java.time.Duration.between(startDateTime, endDateTime);
            if (duration.toMinutes() < 5) {
                validationLabel.setText("Exam must be at least 5 minutes long");
                return false;
            }
            
        } catch (Exception e) {
            validationLabel.setText("Invalid time format. Use HH:mm (24-hour format)");
            return false;
        }
        
        return true;
    }

    // Toggle exam status
    private void toggleExamStatus(Exam exam) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm Action");
        alert.setHeaderText(exam.isPublished() ? "Unpublish Exam" : "Publish Exam");
        alert.setContentText("Are you sure you want to " + 
                            (exam.isPublished() ? "unpublish" : "publish") + 
                            " this exam?");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                Connection conn = DatabaseConnection.getConnection();
                String sql = "UPDATE exams SET is_published = ? WHERE exam_id = ?";
                
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setBoolean(1, !exam.isPublished());
                pstmt.setInt(2, exam.getExamId());
                
                int rowsAffected = pstmt.executeUpdate();
                
                if (rowsAffected > 0) {
                    showAlert("Success", "Exam " + (!exam.isPublished() ? "published" : "unpublished") + " successfully!");
                    loadExamManagement();
                }
                
            } catch (SQLException e) {
                e.printStackTrace();
                showAlert("Error", "Failed to update exam status!");
            }
        }
    }

    // Show bulk actions dialog
    private void showBulkActionsDialog() {
        Stage dialog = new Stage();
        dialog.setTitle("Bulk Actions");
        
        VBox root = new VBox(15);
        root.setStyle("-fx-padding: 25; -fx-background-color: white;");
        
        Label titleLabel = new Label("Bulk Actions for Exams");
        titleLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        
        ComboBox<String> cmbAction = new ComboBox<>();
        cmbAction.getItems().addAll(
            "Publish Selected Exams",
            "Unpublish Selected Exams"
        );
        cmbAction.setValue("Publish Selected Exams");
        
        TextArea txtSelectedExams = new TextArea();
        txtSelectedExams.setPromptText("Enter exam IDs separated by commas...");
        txtSelectedExams.setPrefRowCount(3);
        
        HBox buttonBox = new HBox(10);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);
        
        Button btnExecute = new Button("Execute");
        btnExecute.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white;");
        
        Button btnCancel = new Button("Cancel");
        btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
        
        buttonBox.getChildren().addAll(btnExecute, btnCancel);
        
        root.getChildren().addAll(
            titleLabel,
            new Separator(),
            new Label("Select Action:"),
            cmbAction,
            new Label("Exam IDs (comma-separated):"),
            txtSelectedExams,
            new Separator(),
            buttonBox
        );
        
        btnExecute.setOnAction(event -> {
            executeBulkAction(cmbAction.getValue(), txtSelectedExams.getText());
            dialog.close();
        });
        
        btnCancel.setOnAction(event -> dialog.close());
        
        Scene scene = new Scene(root, 400, 350);
        dialog.setScene(scene);
        dialog.show();
    }

    // Execute bulk action
    private void executeBulkAction(String action, String examIdsStr) {
        if (examIdsStr == null || examIdsStr.trim().isEmpty()) {
            showAlert("Error", "Please enter exam IDs!");
            return;
        }
        
        String[] ids = examIdsStr.split(",");
        java.util.List<Integer> examIds = new ArrayList<>();
        
        for (String id : ids) {
            try {
                examIds.add(Integer.parseInt(id.trim()));
            } catch (NumberFormatException e) {
                showAlert("Error", "Invalid exam ID: " + id);
                return;
            }
        }
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            int affectedRows = 0;
            
            if ("Publish Selected Exams".equals(action)) {
                affectedRows = bulkPublishExams(conn, examIds, true);
            } else if ("Unpublish Selected Exams".equals(action)) {
                affectedRows = bulkPublishExams(conn, examIds, false);
            }
            
            showAlert("Success", "Bulk action completed. Affected exams: " + affectedRows);
            loadExamManagement();
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to execute bulk action!");
        }
    }

    // Bulk publish/unpublish exams
    private int bulkPublishExams(Connection conn, java.util.List<Integer> examIds, boolean publish) throws SQLException {
        String placeholders = String.join(",", Collections.nCopies(examIds.size(), "?"));
        String sql = "UPDATE exams SET is_published = ? WHERE exam_id IN (" + placeholders + ")";
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setBoolean(1, publish);
        
        for (int i = 0; i < examIds.size(); i++) {
            pstmt.setInt(i + 2, examIds.get(i));
        }
        
        return pstmt.executeUpdate();
    }

    // Load instructors for combo box
    private void loadInstructors(ComboBox<String> comboBox) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT CONCAT(first_name, ' ', last_name) as name FROM users " +
                        "WHERE user_type = 'instructor' AND is_active = true ORDER BY name";
            
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            ObservableList<String> instructors = FXCollections.observableArrayList();
            
            while (rs.next()) {
                instructors.add(rs.getString("name"));
            }
            
            comboBox.setItems(instructors);
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    @FXML
    public void loadSystemStatistics() {
        try {
            VBox statsContent = new VBox(20);
            statsContent.setStyle("-fx-padding: 20;");
            
            // System Overview
            VBox overviewBox = new VBox(15);
            overviewBox.setStyle("-fx-padding: 20; -fx-background-color: white; -fx-background-radius: 10;");
            
            Label overviewLabel = new Label("📈 System Overview");
            overviewLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            GridPane statsGrid = new GridPane();
            statsGrid.setHgap(20);
            statsGrid.setVgap(15);
            statsGrid.setStyle("-fx-padding: 10;");
            
            // Add statistics
            addStatRow(statsGrid, 0, "Total Users:", String.valueOf(getTotalUsers()));
            addStatRow(statsGrid, 1, "Active Users:", String.valueOf(getActiveUserCount()));
            addStatRow(statsGrid, 2, "Total Exams:", String.valueOf(getTotalExams()));
            addStatRow(statsGrid, 3, "Active Exams:", String.valueOf(getActiveExams()));
            addStatRow(statsGrid, 4, "Total Questions:", String.valueOf(getTotalQuestions()));
            addStatRow(statsGrid, 5, "Total Results:", String.valueOf(getTotalResults()));
            addStatRow(statsGrid, 6, "Average Score:", String.format("%.1f%%", getAverageScore()));
            addStatRow(statsGrid, 7, "Pass Rate:", String.format("%.1f%%", getPassRate()));
            
            overviewBox.getChildren().addAll(overviewLabel, new Separator(), statsGrid);
            
            // Performance Charts
            VBox chartsBox = new VBox(15);
            chartsBox.setStyle("-fx-padding: 20; -fx-background-color: white; -fx-background-radius: 10;");
            
            Label chartsLabel = new Label("📊 Performance Analytics");
            chartsLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            HBox chartsRow = new HBox(20);
            AreaChart<String, Number> performanceChart = createAreaChart();
            ScatterChart<Number, Number> correlationChart = createScatterChart();
            
            chartsRow.getChildren().addAll(performanceChart, correlationChart);
            chartsBox.getChildren().addAll(chartsLabel, new Separator(), chartsRow);
            
            // Database Info
            VBox dbBox = new VBox(15);
            dbBox.setStyle("-fx-padding: 20; -fx-background-color: white; -fx-background-radius: 10;");
            
            Label dbLabel = new Label("🗄️ Database Information");
            dbLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            TextArea dbInfo = new TextArea();
            dbInfo.setEditable(false);
            dbInfo.setPrefHeight(150);
            dbInfo.setText(getDatabaseInfo());
            dbInfo.setStyle("-fx-font-family: 'Consolas', monospace; -fx-font-size: 12px;");
            
            dbBox.getChildren().addAll(dbLabel, new Separator(), dbInfo);
            
            // Assemble content
            statsContent.getChildren().addAll(overviewBox, chartsBox, dbBox);
            
            contentArea.getChildren().setAll(new ScrollPane(statsContent));
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load system statistics: " + e.getMessage());
        }
    }
    
    @FXML
    public void loadActiveSessions() {
        try {
            VBox sessionsContent = new VBox(15);
            sessionsContent.setStyle("-fx-padding: 20;");
            
            Label titleLabel = new Label("🖥️ Active User Sessions");
            titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            Button btnRefresh = new Button("🔄 Refresh Sessions");
            btnRefresh.setStyle("-fx-background-color: #3498db; -fx-text-fill: white;");
            btnRefresh.setOnAction(e -> {
                TableView<Map<String, Object>> sessionsTable = createSessionsTable();
                loadSessionsTable(sessionsTable);
            });
            
            Button btnForceLogout = new Button("🚫 Force Logout");
            btnForceLogout.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white;");
            btnForceLogout.setOnAction(e -> forceLogoutSelected());
            
            HBox buttonBox = new HBox(10, btnRefresh, btnForceLogout);
            
            TableView<Map<String, Object>> sessionsTable = createSessionsTable();
            loadSessionsTable(sessionsTable);
            
            sessionsContent.getChildren().addAll(titleLabel, buttonBox, sessionsTable);
            
            contentArea.getChildren().setAll(sessionsContent);
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load active sessions: " + e.getMessage());
        }
    }
    
    @FXML
    public void handleSystemSettings() {
        showAlert("Info", "System settings feature will be implemented soon!");
    }
    
    @FXML
    public void handleGenerateReports() {
        try {
            Stage reportStage = new Stage();
            reportStage.setTitle("📊 Generate System Reports");
            
            VBox root = new VBox(20);
            root.setStyle("-fx-padding: 30; -fx-background-color: white;");
            
            Label titleLabel = new Label("Generate System Reports");
            titleLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            VBox reportOptions = new VBox(15);
            
            CheckBox chkUserReport = new CheckBox("📋 User Activity Report");
            CheckBox chkExamReport = new CheckBox("📝 Exam Performance Report");
            CheckBox chkSystemReport = new CheckBox("⚙️ System Usage Report");
            CheckBox chkFinancialReport = new CheckBox("💰 Financial Report (if applicable)");
            
            DatePicker dpStartDate = new DatePicker();
            dpStartDate.setPromptText("Start Date");
            
            DatePicker dpEndDate = new DatePicker();
            dpEndDate.setPromptText("End Date");
            
            ComboBox<String> cmbFormat = new ComboBox<>();
            cmbFormat.getItems().addAll("PDF", "Excel", "CSV", "HTML");
            cmbFormat.setValue("PDF");
            
            Button btnGenerate = new Button("Generate Report");
            btnGenerate.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
            
            Button btnCancel = new Button("Cancel");
            btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
            
            HBox buttonBox = new HBox(15, btnGenerate, btnCancel);
            buttonBox.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
            
            reportOptions.getChildren().addAll(
                chkUserReport, chkExamReport, chkSystemReport, chkFinancialReport,
                new Label("Date Range:"),
                dpStartDate, dpEndDate,
                new Label("Output Format:"),
                cmbFormat
            );
            
            btnGenerate.setOnAction(e -> {
                // Generate report based on selections
                showAlert("Info", "Report generation feature will be implemented soon!");
                reportStage.close();
            });
            
            btnCancel.setOnAction(e -> reportStage.close());
            
            root.getChildren().addAll(titleLabel, new Separator(), reportOptions, buttonBox);
            
            Scene scene = new Scene(root, 400, 450);
            reportStage.setScene(scene);
            reportStage.show();
            
        } catch (Exception e) {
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
    
    // Helper methods
    private VBox createStatCard(String title, int value, String color, String icon) {
        VBox card = new VBox(10);
        card.setStyle("-fx-background-color: white; -fx-padding: 20; -fx-background-radius: 10; " +
                     "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 10, 0, 0, 0);");
        card.setPrefWidth(180);
        card.setPrefHeight(120);
        
        HBox header = new HBox(10);
        header.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        
        Label iconLabel = new Label(title.split(" ")[0]);
        iconLabel.setStyle("-fx-font-size: 20px;");
        
        Label titleLabel = new Label(title.substring(title.indexOf(" ") + 1));
        titleLabel.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 14px;");
        
        header.getChildren().addAll(iconLabel, titleLabel);
        
        Label valueLabel = new Label(String.valueOf(value));
        valueLabel.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 36px; -fx-font-weight: bold;");
        
        card.getChildren().addAll(header, valueLabel);
        return card;
    }
    
    private Button createQuickActionButton(String text, String color, Runnable action) {
        Button button = new Button(text);
        button.setStyle("-fx-background-color: " + color + "; -fx-text-fill: white; " +
                       "-fx-font-weight: bold; -fx-padding: 12 20; -fx-font-size: 14px;");
        button.setOnAction(e -> action.run());
        return button;
    }
    
    private PieChart createUserDistributionChart() {
        PieChart pieChart = new PieChart();
        pieChart.setTitle("👥 User Distribution");
        pieChart.setPrefSize(350, 300);
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT user_type, COUNT(*) as count FROM users WHERE is_active = true GROUP BY user_type";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            while (rs.next()) {
                PieChart.Data slice = new PieChart.Data(
                    rs.getString("user_type").toUpperCase(),
                    rs.getInt("count")
                );
                pieChart.getData().add(slice);
            }
            
            // Add custom colors
            int i = 0;
            String[] colors = {"#3498db", "#2ecc71", "#9b59b6", "#e74c3c", "#f39c12"};
            for (PieChart.Data data : pieChart.getData()) {
                data.getNode().setStyle("-fx-pie-color: " + colors[i % colors.length] + ";");
                i++;
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
        
        return pieChart;
    }
    
    private BarChart<String, Number> createExamStatsChart() {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        BarChart<String, Number> barChart = new BarChart<>(xAxis, yAxis);
        barChart.setTitle("📊 Exam Statistics");
        barChart.setPrefSize(400, 300);
        barChart.setLegendVisible(false);
        
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT " +
                       "SUM(CASE WHEN is_published = true THEN 1 ELSE 0 END) as published, " +
                       "SUM(CASE WHEN is_published = false THEN 1 ELSE 0 END) as draft, " +
                       "COUNT(*) as total FROM exams";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            if (rs.next()) {
                series.getData().add(new XYChart.Data<>("Published", rs.getInt("published")));
                series.getData().add(new XYChart.Data<>("Draft", rs.getInt("draft")));
                series.getData().add(new XYChart.Data<>("Total", rs.getInt("total")));
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
        
        barChart.getData().add(series);
        
        // Customize bar colors
        int i = 0;
        String[] colors = {"#2ecc71", "#f39c12", "#3498db"};
        for (XYChart.Data<String, Number> data : series.getData()) {
            data.getNode().setStyle("-fx-bar-fill: " + colors[i] + ";");
            i++;
        }
        
        return barChart;
    }
    
    private LineChart<String, Number> createPerformanceTrendChart() {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        LineChart<String, Number> lineChart = new LineChart<>(xAxis, yAxis);
        lineChart.setTitle("📈 Performance Trend");
        lineChart.setPrefSize(400, 300);
        
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Average Score %");
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT DATE(end_time) as exam_date, AVG(percentage) as avg_score " +
                        "FROM results " +
                        "WHERE end_time >= DATE_SUB(NOW(), INTERVAL 7 DAY) " +
                        "GROUP BY DATE(end_time) " +
                        "ORDER BY exam_date";
            
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            while (rs.next()) {
                series.getData().add(new XYChart.Data<>(
                    rs.getDate("exam_date").toString(),
                    rs.getDouble("avg_score")
                ));
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
        
        lineChart.getData().add(series);
        
        // Customize line color
        series.getNode().setStyle("-fx-stroke: #9b59b6; -fx-stroke-width: 2px;");
        
        return lineChart;
    }
    
    private TableView<Map<String, Object>> createActivityTable() {
        TableView<Map<String, Object>> table = new TableView<>();
        table.setPrefHeight(200);
        
        TableColumn<Map<String, Object>, String> colUser = new TableColumn<>("User");
        colUser.setPrefWidth(150);
        colUser.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("username").toString())
        );
        
        TableColumn<Map<String, Object>, String> colActivity = new TableColumn<>("Activity");
        colActivity.setPrefWidth(200);
        colActivity.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("activity").toString())
        );
        
        TableColumn<Map<String, Object>, String> colTime = new TableColumn<>("Time");
        colTime.setPrefWidth(150);
        colTime.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("time").toString())
        );
        
        TableColumn<Map<String, Object>, String> colIP = new TableColumn<>("IP Address");
        colIP.setPrefWidth(120);
        colIP.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("ip_address").toString())
        );
        
        table.getColumns().addAll(colUser, colActivity, colTime, colIP);
        
        // Load data
        loadRecentActivity(table);
        
        return table;
    }
    
    private void loadRecentActivity(TableView<Map<String, Object>> table) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT u.username, s.login_time, s.ip_address, " +
                        "CASE WHEN s.logout_time IS NULL THEN 'Logged In' ELSE 'Logged Out' END as activity " +
                        "FROM user_sessions s " +
                        "JOIN users u ON s.user_id = u.user_id " +
                        "ORDER BY s.login_time DESC LIMIT 10";
            
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            ObservableList<Map<String, Object>> data = FXCollections.observableArrayList();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/dd HH:mm");
            
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("username", rs.getString("username"));
                row.put("activity", rs.getString("activity"));
                row.put("time", rs.getTimestamp("login_time").toLocalDateTime().format(formatter));
                row.put("ip_address", rs.getString("ip_address"));
                data.add(row);
            }
            
            table.setItems(data);
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void setupUsersTable(TableView<User> table) {
        TableColumn<User, Integer> colId = new TableColumn<>("ID");
        colId.setPrefWidth(60);
        colId.setCellValueFactory(new PropertyValueFactory<>("userId"));
        
        TableColumn<User, String> colUsername = new TableColumn<>("Username");
        colUsername.setPrefWidth(120);
        colUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
        
        TableColumn<User, String> colName = new TableColumn<>("Name");
        colName.setPrefWidth(150);
        colName.setCellValueFactory(cellData -> 
            new javafx.beans.property.SimpleStringProperty(
                cellData.getValue().getFirstName() + " " + cellData.getValue().getLastName()
            )
        );
        
        TableColumn<User, String> colEmail = new TableColumn<>("Email");
        colEmail.setPrefWidth(200);
        colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        
        TableColumn<User, String> colType = new TableColumn<>("User Type");
        colType.setPrefWidth(100);
        colType.setCellValueFactory(new PropertyValueFactory<>("userType"));
        
        TableColumn<User, String> colStatus = new TableColumn<>("Status");
        colStatus.setPrefWidth(100);
        colStatus.setCellValueFactory(cellData -> 
            new javafx.beans.property.SimpleStringProperty(
                cellData.getValue().isActive() ? "Active" : "Inactive"
            )
        );
        
        TableColumn<User, String> colActions = new TableColumn<>("Actions");
        colActions.setPrefWidth(200);
        colActions.setCellFactory(new Callback<>() {
            @Override
            public TableCell<User, String> call(TableColumn<User, String> param) {
                return new TableCell<>() {
                    final Button btnEdit = new Button("Edit");
                    final Button btnToggle = new Button("Toggle");
                    final Button btnDelete = new Button("Delete");
                    final HBox buttonBox = new HBox(5, btnEdit, btnToggle, btnDelete);
                    
                    {
                        btnEdit.setOnAction(event -> {
                            User user = getTableView().getItems().get(getIndex());
                            editUser(user);
                        });
                        
                        btnToggle.setOnAction(event -> {
                            User user = getTableView().getItems().get(getIndex());
                            toggleUserStatus(user);
                        });
                        
                        btnDelete.setOnAction(event -> {
                            User user = getTableView().getItems().get(getIndex());
                            deleteUser(user);
                        });
                        
                        btnEdit.setStyle("-fx-background-color: #3498db; -fx-text-fill: white;");
                        btnToggle.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white;");
                        btnDelete.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white;");
                    }
                    
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty) {
                            setGraphic(null);
                        } else {
                            User user = getTableView().getItems().get(getIndex());
                            btnToggle.setText(user.isActive() ? "Deactivate" : "Activate");
                            setGraphic(buttonBox);
                        }
                    }
                };
            }
        });
        
        table.getColumns().addAll(colId, colUsername, colName, colEmail, colType, colStatus, colActions);
    }
    
    private void loadUsers(TableView<User> usersTable) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT * FROM users ORDER BY user_id";
            
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            allUsers.clear();
            
            while (rs.next()) {
                User user = new User();
                user.setUserId(rs.getInt("user_id"));
                user.setUsername(rs.getString("username"));
                user.setEmail(rs.getString("email"));
                user.setFirstName(rs.getString("first_name"));
                user.setLastName(rs.getString("last_name"));
                user.setUserType(rs.getString("user_type"));
                user.setActive(rs.getBoolean("is_active"));
                user.setCreatedAt(rs.getTimestamp("created_at") != null ? 
                                 rs.getTimestamp("created_at").toLocalDateTime() : LocalDateTime.now());
                
                allUsers.add(user);
            }
            
            usersTable.setItems(allUsers);
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void loadUsers() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            // Enhanced SQL to get user statistics
            String sql = """
                SELECT u.*, 
                       COALESCE(r.exam_attempts, 0) as exam_attempts,
                       COALESCE(e.exams_created, 0) as exams_created,
                       COALESCE(r.avg_score, 0) as avg_score
                FROM users u
                LEFT JOIN (
                    SELECT student_id, 
                           COUNT(*) as exam_attempts,
                           AVG(percentage) as avg_score
                    FROM results 
                    GROUP BY student_id
                ) r ON u.user_id = r.student_id
                LEFT JOIN (
                    SELECT instructor_id, 
                           COUNT(*) as exams_created
                    FROM exams 
                    GROUP BY instructor_id
                ) e ON u.user_id = e.instructor_id
                ORDER BY u.created_at DESC
                """;
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();
            
            // Clear existing data
            allUsers.clear();
            
            while (rs.next()) {
                User user = new User();
                user.setUserId(rs.getInt("user_id"));
                user.setUsername(rs.getString("username"));
                user.setEmail(rs.getString("email"));
                user.setFirstName(rs.getString("first_name"));
                user.setLastName(rs.getString("last_name"));
                user.setUserType(rs.getString("user_type"));
                user.setActive(rs.getBoolean("is_active"));
                user.setCreatedAt(rs.getTimestamp("created_at") != null ? 
                                 rs.getTimestamp("created_at").toLocalDateTime() : LocalDateTime.now());
                
                // Store user statistics in session
                Map<String, Object> stats = new HashMap<>();
                stats.put("exam_attempts", rs.getInt("exam_attempts"));
                stats.put("exams_created", rs.getInt("exams_created"));
                stats.put("avg_score", rs.getDouble("avg_score"));
                
                SessionManager.getInstance().setSessionData("user_stats_" + user.getUserId(), stats);
                
                allUsers.add(user);
            }
            
            // Update UI if there's a users table reference
            if (tblUsers != null) {
                tblUsers.refresh();
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Database Error", "Failed to load users: " + e.getMessage());
        }
    }
    
    private void searchUsers(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return;
        }
        
        String searchTerm = "%" + keyword.toLowerCase() + "%";
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT * FROM users WHERE LOWER(username) LIKE ? OR " +
                        "LOWER(email) LIKE ? OR LOWER(first_name) LIKE ? OR " +
                        "LOWER(last_name) LIKE ? ORDER BY user_id";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, searchTerm);
            pstmt.setString(2, searchTerm);
            pstmt.setString(3, searchTerm);
            pstmt.setString(4, searchTerm);
            
            ResultSet rs = pstmt.executeQuery();
            allUsers.clear();
            
            while (rs.next()) {
                User user = new User();
                user.setUserId(rs.getInt("user_id"));
                user.setUsername(rs.getString("username"));
                user.setEmail(rs.getString("email"));
                user.setFirstName(rs.getString("first_name"));
                user.setLastName(rs.getString("last_name"));
                user.setUserType(rs.getString("user_type"));
                user.setActive(rs.getBoolean("is_active"));
                
                allUsers.add(user);
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void handleAddUser() {
        showUserDialog(null);
    }
    
    private void editUser(User user) {
        showUserDialog(user);
    }
    
    private void showUserDialog(User existingUser) {
        try {
            Stage dialog = new Stage();
            dialog.setTitle(existingUser == null ? "Add New User" : "Edit User");
            
            VBox root = new VBox(15);
            root.setStyle("-fx-padding: 25; -fx-background-color: white;");
            
            // Form fields
            TextField txtFirstName = new TextField();
            txtFirstName.setPromptText("First Name");
            if (existingUser != null) txtFirstName.setText(existingUser.getFirstName());
            
            TextField txtLastName = new TextField();
            txtLastName.setPromptText("Last Name");
            if (existingUser != null) txtLastName.setText(existingUser.getLastName());
            
            TextField txtUsername = new TextField();
            txtUsername.setPromptText("Username");
            if (existingUser != null) txtUsername.setText(existingUser.getUsername());
            
            TextField txtEmail = new TextField();
            txtEmail.setPromptText("Email");
            if (existingUser != null) txtEmail.setText(existingUser.getEmail());
            
            PasswordField txtPassword = new PasswordField();
            txtPassword.setPromptText("Password");
            
            PasswordField txtConfirmPassword = new PasswordField();
            txtConfirmPassword.setPromptText("Confirm Password");
            
            ComboBox<String> cmbUserType = new ComboBox<>();
            cmbUserType.getItems().addAll("student", "instructor", "admin");
            if (existingUser != null) cmbUserType.setValue(existingUser.getUserType());
            
            CheckBox chkActive = new CheckBox("Active");
            if (existingUser != null) chkActive.setSelected(existingUser.isActive());
            
            HBox buttonBox = new HBox(10);
            buttonBox.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
            
            Button btnSave = new Button("Save");
            btnSave.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white;");
            
            Button btnCancel = new Button("Cancel");
            btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
            
            buttonBox.getChildren().addAll(btnSave, btnCancel);
            
            root.getChildren().addAll(
                new Label(existingUser == null ? "Add New User" : "Edit User"),
                new Separator(),
                new Label("First Name:"), txtFirstName,
                new Label("Last Name:"), txtLastName,
                new Label("Username:"), txtUsername,
                new Label("Email:"), txtEmail,
                new Label("Password:"), txtPassword,
                new Label("Confirm Password:"), txtConfirmPassword,
                new Label("User Type:"), cmbUserType,
                chkActive,
                new Separator(),
                buttonBox
            );
            
            btnSave.setOnAction(event -> {
                if (saveUser(existingUser, txtFirstName.getText(), txtLastName.getText(),
                           txtUsername.getText(), txtEmail.getText(), txtPassword.getText(),
                           txtConfirmPassword.getText(), cmbUserType.getValue(), chkActive.isSelected())) {
                    dialog.close();
                    loadUserManagement();
                }
            });
            
            btnCancel.setOnAction(event -> dialog.close());
            
            Scene scene = new Scene(root, 400, 600);
            dialog.setScene(scene);
            dialog.showAndWait();
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private boolean saveUser(User existingUser, String firstName, String lastName,
                           String username, String email, String password,
                           String confirmPassword, String userType, boolean isActive) {
        
        // Validation
        if (firstName.isEmpty() || lastName.isEmpty() || username.isEmpty() || 
            email.isEmpty() || userType == null) {
            showAlert("Error", "Please fill all required fields!");
            return false;
        }
        
        if (existingUser == null && (password.isEmpty() || confirmPassword.isEmpty())) {
            showAlert("Error", "Password is required for new users!");
            return false;
        }
        
        if (!password.equals(confirmPassword)) {
            showAlert("Error", "Passwords do not match!");
            return false;
        }
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            if (existingUser == null) {
                // Insert new user
                String insertSql = "INSERT INTO users (username, password, email, first_name, last_name, user_type, is_active) " +
                                 "VALUES (?, ?, ?, ?, ?, ?, ?)";
                PreparedStatement pstmt = conn.prepareStatement(insertSql);
                pstmt.setString(1, username);
                pstmt.setString(2, password);
                pstmt.setString(3, email);
                pstmt.setString(4, firstName);
                pstmt.setString(5, lastName);
                pstmt.setString(6, userType);
                pstmt.setBoolean(7, isActive);
                
                int rowsAffected = pstmt.executeUpdate();
                
                if (rowsAffected > 0) {
                    showAlert("Success", "User created successfully!");
                    return true;
                }
                
            } else {
                // Update existing user
                String updateSql = "UPDATE users SET username = ?, email = ?, first_name = ?, " +
                                 "last_name = ?, user_type = ?, is_active = ? WHERE user_id = ?";
                
                PreparedStatement pstmt = conn.prepareStatement(updateSql);
                pstmt.setString(1, username);
                pstmt.setString(2, email);
                pstmt.setString(3, firstName);
                pstmt.setString(4, lastName);
                pstmt.setString(5, userType);
                pstmt.setBoolean(6, isActive);
                pstmt.setInt(7, existingUser.getUserId());
                
                int rowsAffected = pstmt.executeUpdate();
                
                if (rowsAffected > 0) {
                    // Update password if provided
                    if (!password.isEmpty()) {
                        String passwordSql = "UPDATE users SET password = ? WHERE user_id = ?";
                        PreparedStatement passwordStmt = conn.prepareStatement(passwordSql);
                        passwordStmt.setString(1, password);
                        passwordStmt.setInt(2, existingUser.getUserId());
                        passwordStmt.executeUpdate();
                    }
                    
                    showAlert("Success", "User updated successfully!");
                    return true;
                }
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Database error: " + e.getMessage());
        }
        
        return false;
    }
    
    private void toggleUserStatus(User user) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "UPDATE users SET is_active = ? WHERE user_id = ?";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setBoolean(1, !user.isActive());
            pstmt.setInt(2, user.getUserId());
            
            int rowsAffected = pstmt.executeUpdate();
            
            if (rowsAffected > 0) {
                user.setActive(!user.isActive());
                showAlert("Success", "User " + (!user.isActive() ? "deactivated" : "activated") + " successfully!");
                loadUserManagement();
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to update user status!");
        }
    }
    
    private void deleteUser(User user) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm Delete");
        alert.setHeaderText("Delete User");
        alert.setContentText("Are you sure you want to delete user: " + user.getUsername() + "?\nThis action cannot be undone.");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                Connection conn = DatabaseConnection.getConnection();
                
                // Soft delete (deactivate) instead of hard delete
                String softDeleteSql = "UPDATE users SET is_active = false WHERE user_id = ?";
                PreparedStatement softDeleteStmt = conn.prepareStatement(softDeleteSql);
                softDeleteStmt.setInt(1, user.getUserId());
                
                int rowsAffected = softDeleteStmt.executeUpdate();
                
                if (rowsAffected > 0) {
                    showAlert("Success", "User deactivated successfully!");
                    loadUserManagement();
                }
                
            } catch (SQLException e) {
                e.printStackTrace();
                showAlert("Error", "Failed to delete user!");
            }
        }
    }
    
    private void addStatRow(GridPane grid, int row, String label, String value) {
        Label lbl = new Label(label);
        lbl.setStyle("-fx-font-weight: bold; -fx-text-fill: #34495e;");
        
        Label val = new Label(value);
        val.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50; -fx-font-size: 14px;");
        
        grid.add(lbl, 0, row);
        grid.add(val, 1, row);
    }
    
    private AreaChart<String, Number> createAreaChart() {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        AreaChart<String, Number> areaChart = new AreaChart<>(xAxis, yAxis);
        areaChart.setTitle("Performance Over Time");
        areaChart.setPrefSize(400, 250);
        
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Average Score %");
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT DATE(end_time) as date, AVG(percentage) as avg_score " +
                        "FROM results " +
                        "WHERE end_time >= DATE_SUB(NOW(), INTERVAL 30 DAY) " +
                        "GROUP BY DATE(end_time) " +
                        "ORDER BY date";
            
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            while (rs.next()) {
                String date = rs.getDate("date").toString().substring(5); // MM-DD
                series.getData().add(new XYChart.Data<>(date, rs.getDouble("avg_score")));
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
        
        areaChart.getData().add(series);
        series.getNode().setStyle("-fx-fill: rgba(52, 152, 219, 0.3); -fx-stroke: #3498db;");
        
        return areaChart;
    }
    
    private ScatterChart<Number, Number> createScatterChart() {
        NumberAxis xAxis = new NumberAxis();
        NumberAxis yAxis = new NumberAxis();
        ScatterChart<Number, Number> scatterChart = new ScatterChart<>(xAxis, yAxis);
        scatterChart.setTitle("Time vs Score Correlation");
        scatterChart.setPrefSize(400, 250);
        
        XYChart.Series<Number, Number> series = new XYChart.Series<>();
        series.setName("Exam Attempts");
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT time_taken_seconds, percentage FROM results " +
                        "WHERE time_taken_seconds IS NOT NULL AND percentage > 0 " +
                        "LIMIT 50";
            
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            while (rs.next()) {
                series.getData().add(new XYChart.Data<>(
                    rs.getInt("time_taken_seconds") / 60.0,
                    rs.getDouble("percentage")
                ));
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
        
        scatterChart.getData().add(series);
        
        return scatterChart;
    }
    
    private String getDatabaseInfo() {
        StringBuilder info = new StringBuilder();
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            DatabaseMetaData metaData = conn.getMetaData();
            
            info.append("Database: ").append(metaData.getDatabaseProductName()).append(" ")
                .append(metaData.getDatabaseProductVersion()).append("\n");
            info.append("Driver: ").append(metaData.getDriverName()).append(" ")
                .append(metaData.getDriverVersion()).append("\n");
            info.append("URL: ").append(metaData.getURL()).append("\n");
            info.append("User: ").append(metaData.getUserName()).append("\n\n");
            
            // Table sizes
            String[] tables = {"users", "exams", "questions", "results", "student_answers", "user_sessions"};
            
            for (String table : tables) {
                String countSql = "SELECT COUNT(*) as count FROM " + table;
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery(countSql);
                
                if (rs.next()) {
                    info.append(String.format("%-20s: %d records\n", table, rs.getInt("count")));
                }
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            info.append("Error retrieving database information");
        }
        
        return info.toString();
    }
    
    private TableView<Map<String, Object>> createSessionsTable() {
        TableView<Map<String, Object>> table = new TableView<>();
        table.setPrefHeight(400);
        
        TableColumn<Map<String, Object>, String> colUser = new TableColumn<>("User");
        colUser.setPrefWidth(150);
        colUser.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("username").toString())
        );
        
        TableColumn<Map<String, Object>, String> colType = new TableColumn<>("User Type");
        colType.setPrefWidth(100);
        colType.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("user_type").toString())
        );
        
        TableColumn<Map<String, Object>, String> colLoginTime = new TableColumn<>("Login Time");
        colLoginTime.setPrefWidth(150);
        colLoginTime.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("login_time").toString())
        );
        
        TableColumn<Map<String, Object>, String> colDuration = new TableColumn<>("Duration");
        colDuration.setPrefWidth(100);
        colDuration.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("duration").toString())
        );
        
        TableColumn<Map<String, Object>, String> colIP = new TableColumn<>("IP Address");
        colIP.setPrefWidth(120);
        colIP.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("ip_address").toString())
        );
        
        TableColumn<Map<String, Object>, String> colStatus = new TableColumn<>("Status");
        colStatus.setPrefWidth(100);
        colStatus.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("status").toString())
        );
        
        table.getColumns().addAll(colUser, colType, colLoginTime, colDuration, colIP, colStatus);
        
        return table;
    }
    
    private void loadSessionsTable(TableView<Map<String, Object>> sessionsTable) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            // Enhanced session query with user details and duration calculation
            String sql = """
                SELECT 
                    s.session_id,
                    s.user_id,
                    u.username,
                    CONCAT(u.first_name, ' ', u.last_name) as full_name,
                    u.user_type,
                    s.login_time,
                    s.logout_time,
                    s.ip_address,
                    s.user_agent,
                    TIMESTAMPDIFF(SECOND, s.login_time, COALESCE(s.logout_time, NOW())) as duration_seconds,
                    CASE 
                        WHEN s.logout_time IS NULL THEN 'Active'
                        ELSE 'Ended'
                    END as status
                FROM user_sessions s
                JOIN users u ON s.user_id = u.user_id
                WHERE s.login_time >= DATE_SUB(NOW(), INTERVAL 24 HOUR)
                ORDER BY s.login_time DESC
                """;
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();
            
            // Clear existing data
            ObservableList<Map<String, Object>> sessionsData = FXCollections.observableArrayList();
            
            while (rs.next()) {
                Map<String, Object> session = new HashMap<>();
                session.put("session_id", rs.getString("session_id"));
                session.put("username", rs.getString("username"));
                session.put("full_name", rs.getString("full_name"));
                session.put("user_type", rs.getString("user_type"));
                
                // Format dates
                LocalDateTime loginTime = rs.getTimestamp("login_time").toLocalDateTime();
                LocalDateTime logoutTime = rs.getTimestamp("logout_time") != null ? 
                                          rs.getTimestamp("logout_time").toLocalDateTime() : null;
                
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                session.put("login_time", loginTime.format(formatter));
                session.put("logout_time", logoutTime != null ? logoutTime.format(formatter) : "Active");
                
                // Format duration
                long durationSeconds = rs.getLong("duration_seconds");
                session.put("duration", formatDuration(durationSeconds));
                
                session.put("ip_address", rs.getString("ip_address"));
                session.put("user_agent", rs.getString("user_agent"));
                session.put("status", rs.getString("status"));
                
                sessionsData.add(session);
            }
            
            // Setup table columns if not already set up
            if (sessionsTable.getColumns().isEmpty()) {
                setupSessionsTableColumns(sessionsTable);
            }
            
            // Set the data
            sessionsTable.setItems(sessionsData);
            
            // Add row factory for highlighting active sessions
            sessionsTable.setRowFactory(tv -> new TableRow<Map<String, Object>>() {
                @Override
                protected void updateItem(Map<String, Object> session, boolean empty) {
                    super.updateItem(session, empty);
                    if (session == null || empty) {
                        setStyle("");
                    } else {
                        if ("Active".equals(session.get("status"))) {
                            setStyle("-fx-background-color: #e8f5e8; -fx-font-weight: bold;");
                        } else {
                            setStyle("");
                        }
                    }
                }
            });
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Database Error", "Failed to load sessions: " + e.getMessage());
        }
    }

    // Helper method to setup sessions table columns
    private void setupSessionsTableColumns(TableView<Map<String, Object>> table) {
        // Username column
        TableColumn<Map<String, Object>, String> colUsername = new TableColumn<>("Username");
        colUsername.setPrefWidth(120);
        colUsername.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("username").toString()));
        
        // Full Name column
        TableColumn<Map<String, Object>, String> colFullName = new TableColumn<>("Full Name");
        colFullName.setPrefWidth(150);
        colFullName.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("full_name").toString()));
        
        // User Type column
        TableColumn<Map<String, Object>, String> colUserType = new TableColumn<>("User Type");
        colUserType.setPrefWidth(100);
        colUserType.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("user_type").toString()));
        
        // Login Time column
        TableColumn<Map<String, Object>, String> colLoginTime = new TableColumn<>("Login Time");
        colLoginTime.setPrefWidth(150);
        colLoginTime.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("login_time").toString()));
        
        // Logout Time column
        TableColumn<Map<String, Object>, String> colLogoutTime = new TableColumn<>("Logout Time");
        colLogoutTime.setPrefWidth(150);
        colLogoutTime.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("logout_time").toString()));
        
        // Duration column
        TableColumn<Map<String, Object>, String> colDuration = new TableColumn<>("Duration");
        colDuration.setPrefWidth(100);
        colDuration.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("duration").toString()));
        
        // IP Address column
        TableColumn<Map<String, Object>, String> colIP = new TableColumn<>("IP Address");
        colIP.setPrefWidth(120);
        colIP.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("ip_address").toString()));
        
        // Status column with colored cells
        TableColumn<Map<String, Object>, String> colStatus = new TableColumn<>("Status");
        colStatus.setPrefWidth(80);
        colStatus.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().get("status").toString()));
        
        // Add custom cell factory for status column
        colStatus.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(status);
                    if ("Active".equals(status)) {
                        setStyle("-fx-text-fill: #27ae60; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-text-fill: #7f8c8d;");
                    }
                }
            }
        });
        
        // Add all columns to table
        table.getColumns().addAll(colUsername, colFullName, colUserType, colLoginTime, 
                                  colLogoutTime, colDuration, colIP, colStatus);
    }
    
    private void forceLogoutSelected() {
        showAlert("Info", "Force logout feature will be implemented soon!");
    }
    
    // Statistics methods
    private int getTotalUsers() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT COUNT(*) FROM users";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return 0;
        }
    }
    
    private int getActiveUserCount() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT COUNT(*) FROM users WHERE is_active = true";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return 0;
        }
    }
    
    private int getActiveStudents() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT COUNT(*) FROM users WHERE user_type = 'student' AND is_active = true";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return 0;
        }
    }
    
    private int getActiveInstructors() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT COUNT(*) FROM users WHERE user_type = 'instructor' AND is_active = true";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return 0;
        }
    }
    
    private int getActiveExams() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT COUNT(*) FROM exams WHERE is_published = true AND end_date > NOW()";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return 0;
        }
    }
    
    private int getTotalExams() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT COUNT(*) FROM exams";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return 0;
        }
    }
    
    private int getTotalQuestions() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT COUNT(*) FROM questions";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return 0;
        }
    }
    
    private int getTotalResults() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT COUNT(*) FROM results WHERE status IN ('Pass', 'Fail')";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return 0;
        }
    }
    
    private double getAverageScore() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT AVG(percentage) FROM results WHERE status IN ('Pass', 'Fail')";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            e.printStackTrace();
            return 0.0;
        }
    }
    
    private double getPassRate() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT " +
                        "(SUM(CASE WHEN status = 'Pass' THEN 1 ELSE 0 END) * 100.0 / COUNT(*)) as pass_rate " +
                        "FROM results WHERE status IN ('Pass', 'Fail')";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next() ? rs.getDouble("pass_rate") : 0.0;
        } catch (SQLException e) {
            e.printStackTrace();
            return 0.0;
        }
    }
    
    private void updateStats() {
        lblTotalUsers.setText(String.valueOf(getTotalUsers()));
        lblActiveExams.setText(String.valueOf(getActiveExams()));
    }
    
    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    
}