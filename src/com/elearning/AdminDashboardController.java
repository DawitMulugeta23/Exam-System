package com.elearning;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.embed.swing.SwingFXUtils;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.WritableImage;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Callback;
import javafx.util.Pair;

import java.time.LocalTime;
import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.File;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Timer;
import java.util.TimerTask;

import javax.imageio.ImageIO;
import javax.imageio.stream.ImageOutputStream;

import com.elearning.Validation;
import java.time.LocalDate;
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
    @FXML private TableView<User> tblUsers;
    @FXML private TableColumn<Exam, String> colDepartment;
    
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
        
        loadDashboard();
        updateStats();
    }
    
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
            activitySection.setStyle("-fx-padding: 20; -fx-background-color: white; " +
                                    "-fx-background-radius: 10; -fx-border-color: #e0e0e0; " +
                                    "-fx-border-width: 1; -fx-border-radius: 10;");
            Label activityLabel = new Label("📊 Recent System Activity");
            activityLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            

			TableView<Map<String, Object>> activityTable = createActivityTable();
			activityTable.setStyle("-fx-font-size: 12px;");
			
            	activitySection.getChildren().addAll(activityLabel, activityTable);

            // Quick Actions
            HBox quickActions = new HBox(15);
            quickActions.setStyle("-fx-padding: 15; -fx-background-color: #ecf0f1; -fx-background-radius: 10;");
            
            Button btnAddUser = createQuickActionButton("➕ Add New User", "#3498db", this::handleAddUser);
            Button btnCreateExam = createQuickActionButton("📝 Create Exam", "#2ecc71", this::handleCreateExam);
            Button btnViewReports = createQuickActionButton("📊 Generate Reports", "#9b59b6", this::handleGenerateReports);
          
            quickActions.getChildren().addAll(btnAddUser, btnCreateExam);
            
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
    
    
 // Method to retrieve/show hidden users
    private void loadHiddenUsers() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            // Check if the hidden column exists
            boolean hasHiddenColumn = false;
            try {
                Statement checkStmt = conn.createStatement();
                ResultSet checkRs = checkStmt.executeQuery(
                    "SHOW COLUMNS FROM users LIKE 'is_hidden'"
                );
                hasHiddenColumn = checkRs.next();
                checkStmt.close();
            } catch (SQLException e) {
                hasHiddenColumn = false;
            }
            
            if (!hasHiddenColumn) {
                showAlert("Info", "The 'is_hidden' column does not exist in the users table.");
                return;
            }
            
            String sql = "SELECT * FROM users WHERE is_hidden = true ORDER BY user_id";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            Stage hiddenUsersStage = new Stage();
            hiddenUsersStage.setTitle("Hidden/Deleted Users");
            hiddenUsersStage.initModality(Modality.APPLICATION_MODAL);
            
            VBox root = new VBox(15);
            root.setStyle("-fx-padding: 20; -fx-background-color: white;");
            
            Label titleLabel = new Label("🗑️ Hidden/Deleted Users");
            titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
            
            // Create table for hidden users
            TableView<User> hiddenUsersTable = new TableView<>();
            hiddenUsersTable.setPrefHeight(400);
            
            // Setup table columns (similar to regular users table)
            TableColumn<User, Integer> colId = new TableColumn<>("ID");
            colId.setPrefWidth(60);
            colId.setCellValueFactory(new PropertyValueFactory<>("userId"));
            
            TableColumn<User, String> colUsername = new TableColumn<>("Username");
            colUsername.setPrefWidth(120);
            colUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
            
            TableColumn<User, String> colName = new TableColumn<>("Name");
            colName.setPrefWidth(150);
            colName.setCellValueFactory(cellData -> 
                new SimpleStringProperty(
                    cellData.getValue().getFirstName() + " " + cellData.getValue().getLastName()
                )
            );
            
            TableColumn<User, String> colEmail = new TableColumn<>("Email");
            colEmail.setPrefWidth(200);
            colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
            
            TableColumn<User, String> colUserType = new TableColumn<>("User Type");
            colUserType.setPrefWidth(100);
            colUserType.setCellValueFactory(new PropertyValueFactory<>("userType"));
            
            TableColumn<User, String> colActions = new TableColumn<>("Actions");
            colActions.setPrefWidth(200);
            colActions.setCellFactory(new Callback<>() {
                @Override
                public TableCell<User, String> call(TableColumn<User, String> param) {
                    return new TableCell<>() {
                        final Button btnRestore = new Button("↩️ Restore");
                        final Button btnPermanentDelete = new Button("🗑️ Permanent Delete");
                        final HBox buttonBox = new HBox(5, btnRestore, btnPermanentDelete);
                        
                        {
                            btnRestore.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-size: 11px;");
                            btnPermanentDelete.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-size: 11px;");
                            
                            btnRestore.setOnAction(event -> {
                                User user = getTableView().getItems().get(getIndex());
                                if (user != null) {
                                    restoreHiddenUser(user);
                                }
                            });
                            
                            btnPermanentDelete.setOnAction(event -> {
                                User user = getTableView().getItems().get(getIndex());
                                if (user != null) {
                                    permanentlyDeleteUser(user);
                                }
                            });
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
            
            hiddenUsersTable.getColumns().addAll(colId, colUsername, colName, colEmail, colUserType, colActions);
            
            // Load hidden users
            ObservableList<User> hiddenUsers = FXCollections.observableArrayList();
            
            while (rs.next()) {
                User user = new User();
                user.setUserId(rs.getInt("user_id"));
                user.setUsername(rs.getString("username"));
                user.setEmail(rs.getString("email"));
                user.setFirstName(rs.getString("first_name"));
                user.setLastName(rs.getString("last_name"));
                user.setUserType(rs.getString("user_type"));
                user.setActive(rs.getBoolean("is_active"));
                hiddenUsers.add(user);
            }
            
            hiddenUsersTable.setItems(hiddenUsers);
            
            Button btnClose = new Button("Close");
            btnClose.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
            btnClose.setOnAction(e -> hiddenUsersStage.close());
            
            root.getChildren().addAll(
                titleLabel,
                new Separator(),
                hiddenUsersTable,
                btnClose
            );
            
            Scene scene = new Scene(root, 700, 500);
            hiddenUsersStage.setScene(scene);
            hiddenUsersStage.showAndWait();
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load hidden users: " + e.getMessage());
        }
    }

    // Method to restore a hidden user
    private void restoreHiddenUser(User user) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Restore User");
        alert.setHeaderText("Restore User: " + user.getUsername());
        alert.setContentText("This will restore the user and make them visible again.\nAre you sure?");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                Connection conn = DatabaseConnection.getConnection();
                String sql = "UPDATE users SET is_hidden = false, hidden_at = NULL WHERE user_id = ?";
                
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, user.getUserId());
                
                int rowsAffected = pstmt.executeUpdate();
                
                if (rowsAffected > 0) {
                    showAlert("Success", "User restored successfully!");
                    loadHiddenUsers(); // Refresh the hidden users list
                    loadUserManagement(); // Refresh the main user management view
                }
                
            } catch (SQLException e) {
                e.printStackTrace();
                showAlert("Error", "Failed to restore user!");
            }
        }
    }

    // Method to permanently delete a user from database
    private void permanentlyDeleteUser(User user) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("⚠️ PERMANENT DELETE");
        alert.setHeaderText("PERMANENT DELETE - This cannot be undone!");
        alert.setContentText("You are about to PERMANENTLY DELETE user:\n\n" +
                            "Username: " + user.getUsername() + "\n" +
                            "Name: " + user.getFirstName() + " " + user.getLastName() + "\n" +
                            "Email: " + user.getEmail() + "\n\n" +
                            "⚠️  This action will:\n" +
                            "• Delete all user data from database\n" +
                            "• Delete all related exam results\n" +
                            "• Delete all related sessions\n" +
                            "• Cannot be recovered\n\n" +
                            "Are you absolutely sure?");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                Connection conn = DatabaseConnection.getConnection();
                
                // Start transaction
                conn.setAutoCommit(false);
                
                try {
                    // 1. Delete user's exam results
                    String deleteResultsSql = "DELETE FROM results WHERE student_id = ?";
                    PreparedStatement deleteResultsStmt = conn.prepareStatement(deleteResultsSql);
                    deleteResultsStmt.setInt(1, user.getUserId());
                    deleteResultsStmt.executeUpdate();
                    
                    // 2. Delete user's sessions
                    String deleteSessionsSql = "DELETE FROM user_sessions WHERE user_id = ?";
                    PreparedStatement deleteSessionsStmt = conn.prepareStatement(deleteSessionsSql);
                    deleteSessionsStmt.setInt(1, user.getUserId());
                    deleteSessionsStmt.executeUpdate();
                    
                    // 3. If user is instructor, handle their exams (set instructor_id to NULL or another admin)
                    if ("instructor".equals(user.getUserType())) {
                        String updateExamsSql = "UPDATE exams SET instructor_id = NULL WHERE instructor_id = ?";
                        PreparedStatement updateExamsStmt = conn.prepareStatement(updateExamsSql);
                        updateExamsStmt.setInt(1, user.getUserId());
                        updateExamsStmt.executeUpdate();
                    }
                    
                    // 4. Delete the user from users table
                    String deleteUserSql = "DELETE FROM users WHERE user_id = ?";
                    PreparedStatement deleteUserStmt = conn.prepareStatement(deleteUserSql);
                    deleteUserStmt.setInt(1, user.getUserId());
                    int rowsAffected = deleteUserStmt.executeUpdate();
                    
                    if (rowsAffected > 0) {
                        conn.commit();
                        showAlert("Success", "User permanently deleted from database!");
                        loadHiddenUsers(); // Refresh the hidden users list
                        loadUserManagement(); // Refresh the main user management view
                        
                        // Log the action
                        logAdminAction("Permanently deleted user ID: " + user.getUserId() + 
                                      " (" + user.getUsername() + ")");
                    } else {
                        conn.rollback();
                        showAlert("Error", "Failed to delete user!");
                    }
                    
                } catch (SQLException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
                
            } catch (SQLException e) {
                e.printStackTrace();
                showAlert("Error", "Database error during permanent deletion: " + e.getMessage());
            }
        }
    }

    // Method to add the "Show Hidden Users" button to dashboard
    private void addHiddenUsersButton() {
        // This method can be called from initialize() or loadUserManagement()
        // Add a button to the user management interface
    }
    
	   @FXML
	public void loadUserManagement() {
	    try {
	        VBox userManagementContent = new VBox(15);
	        userManagementContent.setStyle("-fx-padding: 20;");
	        
	        // Main header with title on left and action buttons on right
	        HBox topHeader = new HBox();
	        topHeader.setAlignment(Pos.CENTER_LEFT);
	        topHeader.setStyle("-fx-padding: 0 0 15 0;");
	        
	        // Left side: Title
	        HBox leftSection = new HBox();
	        leftSection.setAlignment(Pos.CENTER_LEFT);
	        Label titleLabel = new Label("👥 User Management");
	        titleLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
	        leftSection.getChildren().add(titleLabel);
	        
	        // Right side: Action buttons (aligned to right like logout)
	        HBox rightActionButtons = new HBox(10);
	        rightActionButtons.setAlignment(Pos.CENTER_RIGHT);
	        rightActionButtons.setStyle("-fx-padding: 0 0 0 20;");
	        
	        // Refresh button
	        Button btnRefresh = new Button("🔄 Refresh");
	        btnRefresh.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white; -fx-font-weight: bold;");
	        btnRefresh.setOnAction(e -> loadUsers());
	        
	        // Show Hidden Users button
	        Button btnShowHiddenUsers = new Button("🗑️ Show Hidden Users");
	        btnShowHiddenUsers.setStyle("-fx-background-color: #34495e; -fx-text-fill: white; -fx-font-weight: bold;");
	        btnShowHiddenUsers.setOnAction(e -> loadHiddenUsers());
	        
	        rightActionButtons.getChildren().addAll(btnRefresh, btnShowHiddenUsers);
	        
	        // Set HBox to expand both sections
	        HBox.setHgrow(leftSection, Priority.ALWAYS);
	        topHeader.getChildren().addAll(leftSection, rightActionButtons);
	        
	        // Search and Filter section
	        VBox filterSection = new VBox(15);
	        filterSection.setStyle("-fx-padding: 15; -fx-background-color: #f8f9fa; -fx-background-radius: 5;");
	        
	        // Search field with prompt
	        TextField txtSearch = new TextField();
	        txtSearch.setPromptText("Search by ID, name, username, email, or type...");
	        txtSearch.setPrefWidth(300);
	        
	        // Add key listener for instant search
	        txtSearch.textProperty().addListener((observable, oldValue, newValue) -> {
	            searchUsers(newValue);
	        });
	        
	        // Search type dropdown
	        ComboBox<String> cmbSearchType = new ComboBox<>();
	        cmbSearchType.getItems().addAll("All Fields", "ID", "Name", "Username", "Email", "User Type");
	        cmbSearchType.setValue("All Fields");
	        cmbSearchType.setPrefWidth(120);
	        
	        // User type filter
	        ComboBox<String> cmbUserTypeFilter = new ComboBox<>();
	        cmbUserTypeFilter.getItems().addAll("All Types", "student", "instructor", "admin");
	        cmbUserTypeFilter.setValue("All Types");
	        cmbUserTypeFilter.setPrefWidth(120);
	        
	        // Status filter
	        ComboBox<String> cmbStatusFilter = new ComboBox<>();
	        cmbStatusFilter.getItems().addAll("All Status", "Active", "Inactive");
	        cmbStatusFilter.setValue("All Status");
	        cmbStatusFilter.setPrefWidth(120);
	        
	        // Action buttons (Search, Clear, Add User)
	        HBox searchActionButtons = new HBox(10);
	        searchActionButtons.setAlignment(Pos.CENTER_LEFT);
	        
	        Button btnSearch = new Button("🔍 Search");
	        btnSearch.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold;");
	        btnSearch.setOnAction(e -> performAdvancedSearch(
	            txtSearch.getText(), 
	            cmbSearchType.getValue(),
	            cmbUserTypeFilter.getValue(),
	            cmbStatusFilter.getValue()
	        ));
	        
	        Button btnClear = new Button("Clear");
	        btnClear.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
	        btnClear.setOnAction(e -> {
	            txtSearch.clear();
	            cmbSearchType.setValue("All Fields");
	            cmbUserTypeFilter.setValue("All Types");
	            cmbStatusFilter.setValue("All Status");
	            loadUsers();
	        });
	        
	        Button btnAddUser = new Button("➕ Add User");
	        btnAddUser.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
	        btnAddUser.setOnAction(e -> handleAddUser());
	        
	        searchActionButtons.getChildren().addAll(btnSearch, btnClear, btnAddUser);
	        
	        // Create filter HBox
	        HBox filterBox = new HBox(10);
	        filterBox.setAlignment(Pos.CENTER_LEFT);
	        filterBox.getChildren().addAll(
	            new Label("Search:"), txtSearch,
	            new Label("Search By:"), cmbSearchType,
	            new Label("User Type:"), cmbUserTypeFilter,
	            new Label("Status:"), cmbStatusFilter
	        );
	        
	        filterSection.getChildren().addAll(
	            new Label("Filter Users"),
	            new Separator(),
	            filterBox,
	            searchActionButtons
	        );
	        
	        // Users Table
	        TableView<User> usersTable = new TableView<>();
	        usersTable.setStyle("-fx-background-color: white; -fx-border-radius: 5;");
	        usersTable.setPrefHeight(500);
	        setupUsersTable(usersTable);
	        
	        // Load users
	        loadUsers(usersTable);
	        
	        // Assemble the UI
	        userManagementContent.getChildren().addAll(
	            topHeader,
	            new Separator(),
	            filterSection,
	            usersTable
	        );
	        
	        contentArea.getChildren().setAll(new ScrollPane(userManagementContent));
	        
	    } catch (Exception e) {
	        e.printStackTrace();
	        showAlert("Error", "Failed to load user management: " + e.getMessage());
	    }
	}
    
    @FXML
	public void loadExamManagement() {
	    try {
	        // Clear content area first
	        contentArea.getChildren().clear();
	        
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
	        
	        ComboBox<String> cmbYearFilter = new ComboBox<>();
	        cmbYearFilter.getItems().addAll("All Years", "1st Year", "2nd Year", "3rd Year", "4th Year", "5th Year");
	        cmbYearFilter.setValue("All Years");
	        cmbYearFilter.setPrefWidth(100);
	        
	        // Load instructors for filter
	        loadInstructorsForFilter(cmbInstructorFilter);
	        
	        
	        Button btnSearch = new Button("🔍 Search");
	        btnSearch.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold;");
	        
	        Button btnClear = new Button("Clear Filters");
	        btnClear.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
	        
	        searchBox.getChildren().addAll(
	            new Label("Search:"), txtSearch,
	            new Label("Status:"), cmbStatusFilter,
	            new Label("Instructor:"), cmbInstructorFilter,
	            new Label("Year:"), cmbYearFilter,
	            btnSearch, btnClear
	        );
	        
	        // Action buttons - CREATE ONLY ONCE
	        HBox actionButtons = new HBox(10);
	        actionButtons.setAlignment(Pos.CENTER_LEFT);
	        
	        Button btnCreateExam = new Button("➕ Create New Exam");
	        btnCreateExam.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
	        
	        Button btnBulkActions = new Button("⚙️ Bulk Actions");
	        btnBulkActions.setStyle("-fx-background-color: #9b59b6; -fx-text-fill: white;");
	        
	        Button btnRefresh = new Button("🔄 Refresh");
	        btnRefresh.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white;");
	        
	        // Add all buttons at once (export buttons removed)
	        actionButtons.getChildren().addAll(btnCreateExam, btnBulkActions, btnRefresh);
	        
	        // Statistics cards
	        HBox statsContainer = new HBox(15);
	        statsContainer.setAlignment(Pos.CENTER);
	        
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
	                       cmbInstructorFilter.getValue(), cmbYearFilter.getValue());
	        });
	        
	        btnClear.setOnAction(e -> {
	            txtSearch.clear();
	            cmbStatusFilter.setValue("All Status");
	            cmbInstructorFilter.setValue("All Instructors");
	            cmbYearFilter.setValue("All Years");  
	            loadAllExams(examsTable);
	        });
	        
	        btnCreateExam.setOnAction(e -> handleCreateExam());
	        btnBulkActions.setOnAction(e -> showBulkActionsDialog());
	        btnRefresh.setOnAction(e -> {
	            loadAllExams(examsTable);
	            updateExamStatistics(totalExamsCard, activeExamsCard, avgQuestionsCard, avgScoreCard);
	        });
	        
	        // Export button handlers removed
	        
	        // Assemble the UI
	        filterSection.getChildren().addAll(
	            new Label("Filter Exams"),
	            new Separator(),
	            searchBox,
	            actionButtons  // Add actionButtons only once here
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

    private void performAdvancedSearch(String keyword, String searchType, String userTypeFilter, String statusFilter) {
        if ((keyword == null || keyword.trim().isEmpty()) && 
            "All Types".equals(userTypeFilter) && 
            "All Status".equals(statusFilter)) {
            loadUsers(); // Reload all if no filters
            return;
        }
        
        String searchTerm = "%" + keyword.toLowerCase() + "%";
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            StringBuilder sql = new StringBuilder("""
                SELECT * FROM users 
                WHERE 1=1
                """);
            
            List<Object> params = new ArrayList<>();
            
            // Keyword search based on search type
            if (keyword != null && !keyword.trim().isEmpty()) {
                switch (searchType) {
                    case "ID":
                        sql.append(" AND (user_id = ? OR CAST(user_id AS CHAR) LIKE ?)");
                        try {
                            int userId = Integer.parseInt(keyword.trim());
                            params.add(userId);
                            params.add("%" + keyword.trim() + "%");
                        } catch (NumberFormatException e) {
                            params.add(-1);
                            params.add("%" + keyword.trim() + "%");
                        }
                        break;
                    case "Name":
                        sql.append(" AND (LOWER(first_name) LIKE ? OR LOWER(last_name) LIKE ?)");
                        params.add(searchTerm);
                        params.add(searchTerm);
                        break;
                    case "Username":
                        sql.append(" AND LOWER(username) LIKE ?");
                        params.add(searchTerm);
                        break;
                    case "Email":
                        sql.append(" AND LOWER(email) LIKE ?");
                        params.add(searchTerm);
                        break;
                    case "User Type":
                        sql.append(" AND LOWER(user_type) LIKE ?");
                        params.add(searchTerm);
                        break;
                    case "All Fields":
                    default:
                        sql.append("""
                            AND (
                                LOWER(username) LIKE ? 
                                OR LOWER(email) LIKE ? 
                                OR LOWER(first_name) LIKE ? 
                                OR LOWER(last_name) LIKE ?
                                OR LOWER(user_type) LIKE ?
                                OR user_id = ?
                                OR CAST(user_id AS CHAR) LIKE ?
                            )
                            """);
                        params.add(searchTerm);
                        params.add(searchTerm);
                        params.add(searchTerm);
                        params.add(searchTerm);
                        params.add(searchTerm);
                        try {
                            int userId = Integer.parseInt(keyword.trim());
                            params.add(userId);
                            params.add("%" + keyword.trim() + "%");
                        } catch (NumberFormatException e) {
                            params.add(-1);
                            params.add("%" + keyword.trim() + "%");
                        }
                        break;
                }
            }
            
            // User type filter
            if (!"All Types".equals(userTypeFilter)) {
                sql.append(" AND user_type = ?");
                params.add(userTypeFilter.toLowerCase());
            }
            
            // Status filter
            if (!"All Status".equals(statusFilter)) {
                boolean isActive = "Active".equals(statusFilter);
                sql.append(" AND is_active = ?");
                params.add(isActive);
            }
            
            sql.append(" ORDER BY user_id");
            
            PreparedStatement pstmt = conn.prepareStatement(sql.toString());
            for (int i = 0; i < params.size(); i++) {
                Object param = params.get(i);
                if (param instanceof Integer) {
                    pstmt.setInt(i + 1, (Integer) param);
                } else if (param instanceof Boolean) {
                    pstmt.setBoolean(i + 1, (Boolean) param);
                } else {
                    pstmt.setString(i + 1, (String) param);
                }
            }
            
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
                user.setCreatedAt(rs.getTimestamp("created_at") != null ? 
                                 rs.getTimestamp("created_at").toLocalDateTime() : LocalDateTime.now());
                
                allUsers.add(user);
            }
            
            if (tblUsers != null) {
                tblUsers.setItems(allUsers);
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Search Error", "Failed to search users: " + e.getMessage());
        }
    }
    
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
        
        TableColumn<Exam, String> colDepartment = new TableColumn<>("Department");
        colDepartment.setPrefWidth(120);
        colDepartment.setCellValueFactory(cellData -> 
            new javafx.beans.property.SimpleStringProperty(
                cellData.getValue().getDepartment() != null ? cellData.getValue().getDepartment() : "General"
            )
        );
        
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
        colActions.setPrefWidth(250);
        colActions.setCellFactory(new Callback<>() {
            @Override
            public TableCell<Exam, String> call(TableColumn<Exam, String> param) {
                return new TableCell<>() {
                    final Button btnEdit = new Button("Edit");
                    final Button btnView = new Button("View");
                    final Button btnToggle = new Button("Toggle");
                    final Button btnDelete = new Button("Delete");
                    final HBox buttonBox = new HBox(5, btnEdit, btnView, btnToggle, btnDelete);
                    
                    {
                    	btnEdit.setOnAction(event -> {
                    	    Exam exam = getTableView().getItems().get(getIndex());
                    	    showExamDetailsDialog(exam, true); // true for edit mode
                    	});
                        
                    	btnView.setOnAction(event -> {
                    	    Exam exam = getTableView().getItems().get(getIndex());
                    	    showExamQuestions(exam.getExamId()); // This now shows questions in exam format
                    	});
                        
                        btnToggle.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            toggleExamStatus(exam);
                        });
                        
                        btnDelete.setOnAction(event -> {
                            Exam exam = getTableView().getItems().get(getIndex());
                            softDeleteExam(exam);
                        });
                        
                        btnEdit.setStyle("-fx-background-color: #3498db; -fx-text-fill: white;");
                        btnView.setStyle("-fx-background-color: #9b59b6; -fx-text-fill: white;");
                        btnToggle.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white;");
                        btnDelete.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white;");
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
        
        table.getColumns().addAll(colExamId, colExamTitle, colInstructor, colDepartment, 
                                 colStartDate, colEndDate, colDuration, colTotalMarks, 
                                 colStatus, colActions);
    }

    
    private void showExamDetailsDialog(Exam exam, boolean editMode) {
        try {
        	 	 Stage dialog = new Stage();
             dialog.setTitle(editMode ? "Edit Exam: " + exam.getExamTitle() : "View Exam: " + exam.getExamTitle());
             dialog.initModality(Modality.APPLICATION_MODAL);
             
            VBox root = new VBox(15);
            root.setStyle("-fx-padding: 25; -fx-background-color: white;");
            root.setPrefWidth(600);
            
            Label titleLabel = new Label(editMode ? "✏️ Edit Exam" : "👁️ View Exam Details");
            titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
            
            // Get exam details from database
            Exam detailedExam = getExamDetails(exam.getExamId());
            
            // Create form fields
            GridPane formGrid = new GridPane();
            formGrid.setHgap(15);
            formGrid.setVgap(10);
            formGrid.setPadding(new Insets(20));
            
            // Exam Title
            TextField txtExamTitle = new TextField(detailedExam.getExamTitle());
            txtExamTitle.setPromptText("Exam Title");
            txtExamTitle.setDisable(!editMode);
            formGrid.add(new Label("Exam Title:"), 0, 0);
            formGrid.add(txtExamTitle, 1, 0);
            
            // Instructor
            TextField txtInstructor = new TextField(getInstructorName(detailedExam.getInstructorId()));
            txtInstructor.setDisable(true);
            formGrid.add(new Label("Instructor:"), 0, 1);
            formGrid.add(txtInstructor, 1, 1);
            
            // Department
            TextField txtDepartment = new TextField(detailedExam.getDepartment() != null ? 
                                                   detailedExam.getDepartment() : "General");
            txtDepartment.setDisable(!editMode);
            formGrid.add(new Label("Department:"), 0, 2);
            formGrid.add(txtDepartment, 1, 2);
            
            // Duration
            TextField txtDuration = new TextField(String.valueOf(detailedExam.getDurationMinutes()));
            txtDuration.setPromptText("Duration in minutes");
            txtDuration.setDisable(!editMode);
            formGrid.add(new Label("Duration (min):"), 0, 3);
            formGrid.add(txtDuration, 1, 3);
            
            // Marks
            HBox marksBox = new HBox(10);
            TextField txtTotalMarks = new TextField(String.valueOf(detailedExam.getTotalMarks()));
            txtTotalMarks.setPromptText("Total Marks");
            txtTotalMarks.setDisable(!editMode);
            TextField txtPassingMarks = new TextField(String.valueOf(detailedExam.getPassingMarks()));
            txtPassingMarks.setPromptText("Passing Marks");
            txtPassingMarks.setDisable(!editMode);
            marksBox.getChildren().addAll(
                new VBox(5, new Label("Total Marks:"), txtTotalMarks),
                new VBox(5, new Label("Passing Marks:"), txtPassingMarks)
            );
            formGrid.add(new Label("Marks:"), 0, 4);
            formGrid.add(marksBox, 1, 4);
            
            // Dates
            DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            HBox datesBox = new HBox(10);
            TextField txtStartDate = new TextField(detailedExam.getStartDate().format(dateFormatter));
            txtStartDate.setDisable(!editMode);
            TextField txtEndDate = new TextField(detailedExam.getEndDate().format(dateFormatter));
            txtEndDate.setDisable(!editMode);
            datesBox.getChildren().addAll(
                new VBox(5, new Label("Start Date:"), txtStartDate),
                new VBox(5, new Label("End Date:"), txtEndDate)
            );
            formGrid.add(new Label("Schedule:"), 0, 5);
            formGrid.add(datesBox, 1, 5);
            
            // Status
            Label lblStatus = new Label(getExamStatus(detailedExam));
            lblStatus.setStyle("-fx-font-weight: bold;");
            formGrid.add(new Label("Status:"), 0, 6);
            formGrid.add(lblStatus, 1, 6);
            
            // Question count
            int questionCount = getExamQuestionCount(detailedExam.getExamId());
            Label lblQuestionCount = new Label(String.valueOf(questionCount));
            formGrid.add(new Label("Questions:"), 0, 7);
            formGrid.add(lblQuestionCount, 1, 7);
            
            // Statistics
            VBox statsBox = new VBox(10);
            statsBox.setStyle("-fx-padding: 15; -fx-background-color: #f8f9fa; -fx-border-color: #dee2e6;");
            
            Label statsLabel = new Label("📊 Exam Statistics");
            statsLabel.setStyle("-fx-font-weight: bold;");
            
            // Get exam statistics
            Map<String, Object> examStats = getExamStatistics(detailedExam.getExamId());
            
            HBox statsGrid = new HBox(20);
            VBox leftStats = new VBox(5);
            VBox rightStats = new VBox(5);
            
            leftStats.getChildren().addAll(
                new Label("Attempts: " + examStats.get("attempts")),
                new Label("Average Score: " + examStats.get("avg_score") + "%"),
                new Label("Pass Rate: " + examStats.get("pass_rate") + "%")
            );
            
            rightStats.getChildren().addAll(
                new Label("Highest Score: " + examStats.get("highest_score") + "%"),
                new Label("Lowest Score: " + examStats.get("lowest_score") + "%"),
                new Label("Avg Time: " + examStats.get("avg_time"))
            );
            
            statsGrid.getChildren().addAll(leftStats, rightStats);
            statsBox.getChildren().addAll(statsLabel, statsGrid);
            
            // Buttons
            HBox buttonBox = new HBox(15);
            buttonBox.setAlignment(Pos.CENTER_RIGHT);
            
            if (editMode) {
                Button btnSave = new Button("💾 Save Changes");
                btnSave.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white;");
                btnSave.setOnAction(e -> {
                    if (validateAndSaveExam(detailedExam, txtExamTitle.getText(), txtDuration.getText(),
                                           txtTotalMarks.getText(), txtPassingMarks.getText(),
                                           txtDepartment.getText())) {
                        showAlert("Success", "Exam updated successfully!");
                        dialog.close();
                        loadExamManagement();
                    }
                });
                
                buttonBox.getChildren().add(btnSave);
            }
            
            
            
            Button btnViewQuestions = new Button("📝 View Questions");
            btnViewQuestions.setStyle("-fx-background-color: #3498db; -fx-text-fill: white;");
            btnViewQuestions.setOnAction(e -> {
                dialog.close(); // Close the details dialog
                showAllExamQuestions(exam.getExamId()); // Open questions view
            });
            
            Button btnClose = new Button("Close");
            btnClose.setOnAction(e -> dialog.close());
            
            buttonBox.getChildren().addAll(btnViewQuestions, btnClose);
            
            root.getChildren().addAll(
                titleLabel,
                new Separator(),
                formGrid,
                new Separator(),
                statsBox,
                new Separator(),
                buttonBox
            );
            
            Scene scene = new Scene(root);
            dialog.setScene(scene);
            dialog.showAndWait();
            
        }  catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load exam details: " + e.getMessage());
        }
    }
  @FXML
	private void handleResetCredentials() {
	    try {
	        Stage dialog = new Stage();
	        dialog.setTitle("Reset User Credentials");
	        dialog.initModality(Modality.APPLICATION_MODAL);
	        
	        VBox root = new VBox(20);
	        root.setStyle("-fx-padding: 25; -fx-background-color: white;");
	        root.setPrefWidth(500); // Increased width for better search
	        
	        Label titleLabel = new Label("🔑 Reset User Credentials");
	        titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
	        
	        // Search and user selection section
	        VBox searchSection = new VBox(10);
	        searchSection.setStyle("-fx-padding: 10; -fx-background-color: #f8f9fa; -fx-background-radius: 5;");
	        
	        // Search field for filtering users
	        TextField txtSearchUser = new TextField();
	        txtSearchUser.setPromptText("Search by name, username, or ID...");
	        txtSearchUser.setPrefWidth(300);
	        
	        // User selection ComboBox with improved filtering
	        ComboBox<User> cmbUsers = new ComboBox<>();
	        cmbUsers.setPrefWidth(400);
	        cmbUsers.setPromptText("Select or search for a user...");
	        
	        // Custom cell factory to display user information
	        cmbUsers.setCellFactory(param -> new ListCell<User>() {
	            @Override
	            protected void updateItem(User user, boolean empty) {
	                super.updateItem(user, empty);
	                if (empty || user == null) {
	                    setText(null);
	                } else {
	                    String userType = user.getUserType() != null ? 
	                        " (" + user.getUserType() + ")" : "";
	                    setText(user.getUserId() + " - " + 
	                           user.getFirstName() + " " + user.getLastName() + 
	                           " - " + user.getUsername() + userType);
	                }
	            }
	        });
	        
	        // Custom button cell to show selected user
	        cmbUsers.setButtonCell(new ListCell<User>() {
	            @Override
	            protected void updateItem(User user, boolean empty) {
	                super.updateItem(user, empty);
	                if (empty || user == null) {
	                    setText("Select or search for a user...");
	                } else {
	                    setText(user.getFirstName() + " " + user.getLastName() + 
	                           " (" + user.getUsername() + ")");
	                }
	            }
	        });
	        
	        // Load users
	        ObservableList<User> allUsersList = FXCollections.observableArrayList();
	        loadAllUsersForReset(allUsersList);
	        cmbUsers.setItems(allUsersList);
	        
	        // Add search functionality
	        txtSearchUser.textProperty().addListener((observable, oldValue, newValue) -> {
	            if (newValue == null || newValue.isEmpty()) {
	                cmbUsers.setItems(allUsersList);
	            } else {
	                String searchTerm = newValue.toLowerCase();
	                ObservableList<User> filteredUsers = FXCollections.observableArrayList();
	                
	                for (User user : allUsersList) {
	                    boolean matches = false;
	                    
	                    // Search in user ID
	                    if (String.valueOf(user.getUserId()).contains(searchTerm)) {
	                        matches = true;
	                    }
	                    
	                    // Search in username
	                    if (user.getUsername() != null && 
	                        user.getUsername().toLowerCase().contains(searchTerm)) {
	                        matches = true;
	                    }
	                    
	                    // Search in first name
	                    if (user.getFirstName() != null && 
	                        user.getFirstName().toLowerCase().contains(searchTerm)) {
	                        matches = true;
	                    }
	                    
	                    // Search in last name
	                    if (user.getLastName() != null && 
	                        user.getLastName().toLowerCase().contains(searchTerm)) {
	                        matches = true;
	                    }
	                    
	                    // Search in full name
	                    String fullName = user.getFirstName() + " " + user.getLastName();
	                    if (fullName.toLowerCase().contains(searchTerm)) {
	                        matches = true;
	                    }
	                    
	                    if (matches) {
	                        filteredUsers.add(user);
	                    }
	                }
	                
	                cmbUsers.setItems(filteredUsers);
	                if (!filteredUsers.isEmpty()) {
	                    cmbUsers.show(); // Show dropdown when searching
	                }
	            }
	        });
	        
	        // Clear selection when search is cleared
	        txtSearchUser.textProperty().addListener((observable, oldValue, newValue) -> {
	            if (newValue.isEmpty()) {
	                cmbUsers.getSelectionModel().clearSelection();
	            }
	        });
	        
	        searchSection.getChildren().addAll(
	            new Label("Search User:"),
	            txtSearchUser,
	            new Label("Select User:"),
	            cmbUsers
	        );
	        
	        // New credentials section
	        VBox credentialsSection = new VBox(10);
	        credentialsSection.setStyle("-fx-padding: 15; -fx-background-color: white; -fx-border-color: #e0e0e0; -fx-border-radius: 5;");
	        
	        Label credentialsLabel = new Label("🆕 New Credentials");
	        credentialsLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
	        
	        TextField txtNewUsername = new TextField();
	        txtNewUsername.setPromptText("New Username (4-8 characters)");
	        
	        PasswordField txtNewPassword = new PasswordField();
	        txtNewPassword.setPromptText("New Password (4-8 characters)");
	        
	        PasswordField txtConfirmPassword = new PasswordField();
	        txtConfirmPassword.setPromptText("Confirm Password");
	        
	        CheckBox chkGenerateRandom = new CheckBox("Generate Random Credentials");
	        
	        Label lblGenerated = new Label();
	        lblGenerated.setStyle("-fx-text-fill: #2ecc71; -fx-font-weight: bold;");
	        lblGenerated.setVisible(false);
	        
	        credentialsSection.getChildren().addAll(
	            credentialsLabel,
	            new Separator(),
	            new Label("New Username:"),
	            txtNewUsername,
	            new Label("New Password:"),
	            txtNewPassword,
	            new Label("Confirm Password:"),
	            txtConfirmPassword,
	            chkGenerateRandom,
	            lblGenerated
	        );
	        
	        // Buttons
	        HBox buttonBox = new HBox(15);
	        buttonBox.setAlignment(Pos.CENTER_RIGHT);
	        
	        Button btnGenerate = new Button("🎲 Generate");
	        btnGenerate.setStyle("-fx-background-color: #9b59b6; -fx-text-fill: white;");
	        btnGenerate.setOnAction(e -> {
	            String randomUsername = "user" + (int)(Math.random() * 10000);
	            String randomPassword = "pass" + (int)(Math.random() * 1000);
	            txtNewUsername.setText(randomUsername);
	            txtNewPassword.setText(randomPassword);
	            txtConfirmPassword.setText(randomPassword);
	            lblGenerated.setText("Generated: " + randomUsername + " / " + randomPassword);
	            lblGenerated.setVisible(true);
	        });
	        
	        Button btnReset = new Button("🔁 Reset");
	        btnReset.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-weight: bold;");
	        
	        Button btnCancel = new Button("Cancel");
	        btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
	        
	        buttonBox.getChildren().addAll(btnGenerate, btnReset, btnCancel);
	        
	        // Layout
	        root.getChildren().addAll(
	            titleLabel,
	            new Separator(),
	            searchSection,
	            new Separator(),
	            credentialsSection,
	            new Separator(),
	            buttonBox
	        );
	        
	        // Event handlers
	        btnReset.setOnAction(e -> {
	            User selectedUser = cmbUsers.getValue();
	            if (selectedUser == null) {
	                showAlert("Error", "Please select a user!");
	                return;
	            }
	            
	            String username = txtNewUsername.getText().trim();
	            String password = txtNewPassword.getText();
	            String confirm = txtConfirmPassword.getText();
	            
	            // Validation
	            if (username.isEmpty() || password.isEmpty()) {
	                showAlert("Error", "Username and password are required!");
	                return;
	            }
	            
	            if (!password.equals(confirm)) {
	                showAlert("Error", "Passwords do not match!");
	                return;
	            }
	            
	            if (!Validation.isValidUsername(username)) {
	                showAlert("Error", "Username must be 4-8 characters (letters/numbers only)!");
	                return;
	            }
	            
	            if (!Validation.isValidPassword(password)) {
	                showAlert("Error", "Password must be 4-8 characters (letters/numbers only)!");
	                return;
	            }
	            
	            // Reset credentials
	            if (resetUserCredentials(selectedUser, username, password)) {
	                showAlert("Success", "Credentials reset successfully!\n\n" +
	                    "New username: " + username + "\n" +
	                    "New password: " + password + "\n\n" +
	                    "Please inform the user of their new credentials.");
	                dialog.close();
	                loadUserManagement(); // Refresh user list
	            }
	        });
	        
	        btnCancel.setOnAction(e -> dialog.close());
	        
	        // Generate random when checkbox is checked
	        chkGenerateRandom.setOnAction(e -> {
	            if (chkGenerateRandom.isSelected()) {
	                btnGenerate.fire();
	            } else {
	                txtNewUsername.clear();
	                txtNewPassword.clear();
	                txtConfirmPassword.clear();
	                lblGenerated.setVisible(false);
	            }
	        });
	        
	        // Auto-fill username based on selected user
	        cmbUsers.valueProperty().addListener((observable, oldValue, newValue) -> {
	            if (newValue != null && !chkGenerateRandom.isSelected()) {
	                // Suggest a username based on the user's name
	                String suggestedUsername = generateSuggestedUsername(newValue);
	                txtNewUsername.setText(suggestedUsername);
	                txtNewUsername.requestFocus();
	                txtNewUsername.selectAll();
	            }
	        });
	        
	        Scene scene = new Scene(root);
	        dialog.setScene(scene);
	        dialog.showAndWait();
	        
	    } catch (Exception e) {
	        e.printStackTrace();
	        showAlert("Error", "Failed to open reset dialog: " + e.getMessage());
	    }
	}

	// Helper method to generate suggested username
	private String generateSuggestedUsername(User user) {
	    String firstName = user.getFirstName().toLowerCase();
	    String lastName = user.getLastName().toLowerCase();
	    
	    // Take first 3 chars of first name and first 3 chars of last name
	    String suggested = "";
	    if (firstName.length() >= 3 && lastName.length() >= 3) {
	        suggested = firstName.substring(0, 3) + lastName.substring(0, 3);
	    } else if (firstName.length() >= 3) {
	        suggested = firstName.substring(0, 3) + lastName;
	    } else {
	        suggested = firstName + lastName;
	    }
	    
	    // Add random number if needed
	    if (suggested.length() < 4) {
	        suggested += (int)(Math.random() * 100);
	    }
	    
	    // Ensure it's within 4-8 characters
	    if (suggested.length() > 8) {
	        suggested = suggested.substring(0, 8);
	    }
	    
	    return suggested;
	}
	
	// Modified loadAllUsers method for reset credentials
	private void loadAllUsersForReset(ObservableList<User> userList) {
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        String sql = "SELECT * FROM users WHERE is_active = true ORDER BY first_name, last_name";
	        
	        PreparedStatement pstmt = conn.prepareStatement(sql);
	        ResultSet rs = pstmt.executeQuery();
	        
	        while (rs.next()) {
	            User user = new User();
	            user.setUserId(rs.getInt("user_id"));
	            user.setUsername(rs.getString("username"));
	            user.setFirstName(rs.getString("first_name"));
	            user.setLastName(rs.getString("last_name"));
	            user.setUserType(rs.getString("user_type"));
	            user.setEmail(rs.getString("email"));
	            
	            // Load department
	            try {
	                user.setDepartment(rs.getString("department"));
	            } catch (SQLException e) {
	                user.setDepartment("General");
	            }
	            
	            // Load academic year
	            try {
	                user.setAcademicYear(rs.getInt("academic_year"));
	            } catch (SQLException e) {
	                user.setAcademicYear(1);
	            }
	            
	            userList.add(user);
	        }
	        
	    } catch (SQLException e) {
	        e.printStackTrace();
	        showAlert("Error", "Failed to load users: " + e.getMessage());
	    }
	}

   private void loadAllUsers(ComboBox<User> comboBox) {
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        String sql = "SELECT * FROM users WHERE is_active = true ORDER BY username";
	        
	        PreparedStatement pstmt = conn.prepareStatement(sql);
	        ResultSet rs = pstmt.executeQuery();
	        
	        ObservableList<User> users = FXCollections.observableArrayList();
	        
	        while (rs.next()) {
	            User user = new User();
	            user.setUserId(rs.getInt("user_id"));
	            user.setUsername(rs.getString("username"));
	            user.setFirstName(rs.getString("first_name"));
	            user.setLastName(rs.getString("last_name"));
	            user.setUserType(rs.getString("user_type"));
	            
	            // Load academic year
	            try {
	                user.setAcademicYear(rs.getInt("academic_year"));
	            } catch (SQLException e) {
	                user.setAcademicYear(1);
	            }
	            
	            users.add(user);
	        }
	        
	        comboBox.setItems(users);
	        
	    } catch (SQLException e) {
	        e.printStackTrace();
	    }
	}

   private boolean resetUserCredentials(User user, String newUsername, String newPassword) {
       try {
           Connection conn = DatabaseConnection.getConnection();
           
           String checkSql = "SELECT COUNT(*) as count FROM users WHERE username = ? AND user_id != ?";
           PreparedStatement checkStmt = conn.prepareStatement(checkSql);
           checkStmt.setString(1, newUsername);
           checkStmt.setInt(2, user.getUserId());
           ResultSet rs = checkStmt.executeQuery();
           
           if (rs.next() && rs.getInt("count") > 0) {
               showAlert("Error", "Username already exists!");
               return false;
           }
           
           
           String updateSql = "UPDATE users SET username = ?, password = ? WHERE user_id = ?";
           PreparedStatement updateStmt = conn.prepareStatement(updateSql);
           updateStmt.setString(1, newUsername);
           updateStmt.setString(2, newPassword);
           updateStmt.setInt(3, user.getUserId());
           
           int rowsAffected = updateStmt.executeUpdate();
           
           if (rowsAffected > 0) {
               // Log the action
               logAdminAction("Reset credentials for user ID: " + user.getUserId() + 
                             " to username: " + newUsername);
               return true;
           }
           
       } catch (SQLException e) {
           e.printStackTrace();
           showAlert("Error", "Database error: " + e.getMessage());
       }
       
       return false;
   }
   private String getInstructorName(int instructorId) {
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        String sql = "SELECT CONCAT(first_name, ' ', last_name) as name FROM users WHERE user_id = ?";
	        PreparedStatement pstmt = conn.prepareStatement(sql);
	        pstmt.setInt(1, instructorId);
	        ResultSet rs = pstmt.executeQuery();
	        return rs.next() ? rs.getString("name") : "Unknown Instructor";
	    } catch (SQLException e) {
	        e.printStackTrace();
	        return "Error";
	    }
	}
    private Exam getExamDetails(int examId) throws SQLException {
        Connection conn = DatabaseConnection.getConnection();
        String sql = "SELECT e.*, CONCAT(u.first_name, ' ', u.last_name) as instructor_name " +
                    "FROM exams e " +
                    "LEFT JOIN users u ON e.instructor_id = u.user_id " +
                    "WHERE e.exam_id = ?";
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, examId);
        ResultSet rs = pstmt.executeQuery();
        
        if (rs.next()) {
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
            exam.setDepartment(rs.getString("department"));
            return exam;
        }
        return null;
    }

    private String getExamStatus(Exam exam) {
        LocalDateTime now = LocalDateTime.now();
        if (!exam.isPublished()) {
            return "Draft";
        } else if (now.isBefore(exam.getStartDate())) {
            return "Upcoming";
        } else if (now.isAfter(exam.getEndDate())) {
            return "Completed";
        } else {
            return "Active";
        }
    }

    private int getExamQuestionCount(int examId) throws SQLException {
        Connection conn = DatabaseConnection.getConnection();
        String sql = "SELECT COUNT(*) as count FROM questions WHERE exam_id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, examId);
        ResultSet rs = pstmt.executeQuery();
        return rs.next() ? rs.getInt("count") : 0;
    }

    private Map<String, Object> getExamStatistics(int examId) throws SQLException {
        Map<String, Object> stats = new HashMap<>();
        Connection conn = DatabaseConnection.getConnection();
        
        String sql = """
            SELECT 
                COUNT(*) as attempts,
                COALESCE(AVG(percentage), 0) as avg_score,
                COALESCE(MAX(percentage), 0) as highest_score,
                COALESCE(MIN(percentage), 0) as lowest_score,
                COALESCE(AVG(time_taken_seconds), 0) as avg_time_seconds,
                SUM(CASE WHEN status = 'Pass' THEN 1 ELSE 0 END) * 100.0 / NULLIF(COUNT(*), 0) as pass_rate
            FROM results 
            WHERE exam_id = ? AND status IN ('Pass', 'Fail')
            """;
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, examId);
        ResultSet rs = pstmt.executeQuery();
        
        if (rs.next()) {
            stats.put("attempts", rs.getInt("attempts"));
            stats.put("avg_score", String.format("%.1f", rs.getDouble("avg_score")));
            stats.put("highest_score", String.format("%.1f", rs.getDouble("highest_score")));
            stats.put("lowest_score", String.format("%.1f", rs.getDouble("lowest_score")));
            stats.put("pass_rate", String.format("%.1f", rs.getDouble("pass_rate")));
            
            long avgSeconds = rs.getLong("avg_time_seconds");
            String avgTime = avgSeconds < 60 ? avgSeconds + " sec" : 
                            avgSeconds < 3600 ? (avgSeconds / 60) + " min" : 
                            (avgSeconds / 3600) + " hr " + ((avgSeconds % 3600) / 60) + " min";
            stats.put("avg_time", avgTime);
        } else {
            stats.put("attempts", 0);
            stats.put("avg_score", "0.0");
            stats.put("highest_score", "0.0");
            stats.put("lowest_score", "0.0");
            stats.put("pass_rate", "0.0");
            stats.put("avg_time", "N/A");
        }
        
        return stats;
    }

    private void showExamQuestions(int examId) {
		    try {
		        Stage questionsStage = new Stage();
		        questionsStage.setTitle("Exam Questions - Preview");
		        questionsStage.initModality(Modality.APPLICATION_MODAL);
		        
		        VBox root = new VBox(15);
		        root.setStyle("-fx-padding: 20; -fx-background-color: #f5f7fa;");
		        root.setPrefWidth(800);
		        root.setPrefHeight(600);
		        
		        // Header
		        HBox header = new HBox();
		        header.setAlignment(Pos.CENTER_LEFT);
		        
		        Label titleLabel = new Label("📝 Exam Questions Preview");
		        titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
		        
		        // Get exam info
		        Connection conn = DatabaseConnection.getConnection();
		        String examInfoSql = "SELECT exam_title FROM exams WHERE exam_id = ?";
		        PreparedStatement examInfoStmt = conn.prepareStatement(examInfoSql);
		        examInfoStmt.setInt(1, examId);
		        ResultSet examInfoRs = examInfoStmt.executeQuery();
		        
		        String examTitle = "Exam";
		        if (examInfoRs.next()) {
		            examTitle = examInfoRs.getString("exam_title");
		        }
		        
		        Label examTitleLabel = new Label("Exam: " + examTitle);
		        examTitleLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #3498db;");
		        
		        VBox titleBox = new VBox(5);
		        titleBox.getChildren().addAll(titleLabel, examTitleLabel);
		        
		        HBox.setHgrow(titleBox, Priority.ALWAYS);
		        header.getChildren().add(titleBox);
		        
		        // Create scrollable content area
		        ScrollPane scrollPane = new ScrollPane();
		        scrollPane.setFitToWidth(true);
		        scrollPane.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
		        
		        VBox questionsContainer = new VBox(20);
		        questionsContainer.setStyle("-fx-padding: 15;");
		        
		        // Load questions
		        String sql = "SELECT * FROM questions WHERE exam_id = ? ORDER BY question_id";
		        PreparedStatement pstmt = conn.prepareStatement(sql);
		        pstmt.setInt(1, examId);
		        ResultSet rs = pstmt.executeQuery();
		        
		        int questionNumber = 1;
		        
		        while (rs.next()) {
		            // Create question card
		            VBox questionCard = new VBox(10);
		            questionCard.setStyle("-fx-background-color: white; -fx-padding: 20; -fx-background-radius: 10; " +
		                                 "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 10, 0, 0, 0);");
		            
		            // Question header
		            HBox questionHeader = new HBox();
		            questionHeader.setAlignment(Pos.CENTER_LEFT);
		            
		            Label qNumberLabel = new Label("Q" + questionNumber + ".");
		            qNumberLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
		            
		            Label marksLabel = new Label("[" + rs.getInt("marks") + " marks]");
		            marksLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #e74c3c; -fx-font-weight: bold;");
		            
		            HBox.setHgrow(qNumberLabel, Priority.ALWAYS);
		            questionHeader.getChildren().addAll(qNumberLabel, marksLabel);
		            
		            // Question text
		            TextArea questionText = new TextArea(rs.getString("question_text"));
		            questionText.setWrapText(true);
		            questionText.setEditable(false);
		            questionText.setStyle("-fx-font-size: 14px; -fx-background-color: #f8f9fa; " +
		                                 "-fx-border-color: #e0e0e0; -fx-border-radius: 5;");
		            questionText.setPrefRowCount(3);
		            questionText.setPrefHeight(80);
		            
		            // Options section
		            VBox optionsContainer = new VBox(8);
		            Label optionsLabel = new Label("Options:");
		            optionsLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #7f8c8d;");
		            
		            // Create options (A, B, C, D)
		            String[] optionLabels = {"A", "B", "C", "D"};
		            for (int i = 0; i < 4; i++) {
		                HBox optionRow = new HBox(10);
		                optionRow.setAlignment(Pos.CENTER_LEFT);
		                
		                // Option letter
		                Label optionLetter = new Label(optionLabels[i] + ".");
		                optionLetter.setStyle("-fx-font-weight: bold; -fx-min-width: 30;");
		                
		                // Option text (get from database)
		                String optionColumn = "option_" + optionLabels[i].toLowerCase();
		                String optionText = "";
		                try {
		                    optionText = rs.getString(optionColumn);
		                } catch (SQLException e) {
		                    optionText = "Option " + optionLabels[i];
		                }
		                
		                Label optionTextLabel = new Label(optionText);
		                optionTextLabel.setStyle("-fx-font-size: 13px;");
		                optionTextLabel.setWrapText(true);
		                optionTextLabel.setPrefWidth(600);
		                
		                // Mark correct answer
		                char correctAnswer = rs.getString("correct_answer").charAt(0);
		                if (optionLabels[i].charAt(0) == correctAnswer) {
		                    optionRow.setStyle("-fx-background-color: #d4edda; -fx-padding: 5; -fx-border-radius: 5;");
		                    Label correctLabel = new Label("✓ Correct Answer");
		                    correctLabel.setStyle("-fx-text-fill: #28a745; -fx-font-weight: bold; -fx-font-size: 12px;");
		                    optionRow.getChildren().addAll(optionLetter, optionTextLabel, correctLabel);
		                } else {
		                    optionRow.getChildren().addAll(optionLetter, optionTextLabel);
		                }
		                
		                optionsContainer.getChildren().add(optionRow);
		            }
		            
		            // Correct answer indicator
		            HBox answerBox = new HBox(10);
		            answerBox.setAlignment(Pos.CENTER_LEFT);
		            answerBox.setStyle("-fx-background-color: #e8f4fd; -fx-padding: 10; -fx-border-radius: 5;");
		            
		            Label correctAnswerLabel = new Label("Correct Answer: ");
		            correctAnswerLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #3498db;");
		            
		            Label answerValue = new Label(String.valueOf(rs.getString("correct_answer")));
		            answerValue.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2ecc71; -fx-padding: 2 8; " +
		                               "-fx-background-color: white; -fx-background-radius: 3;");
		            
		            answerBox.getChildren().addAll(correctAnswerLabel, answerValue);
		            
		            // Question footer
		            HBox footer = new HBox();
		            footer.setAlignment(Pos.CENTER_RIGHT);
		            
		            Label questionIdLabel = new Label("Question ID: " + rs.getInt("question_id"));
		            questionIdLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #95a5a6;");
		            
		            footer.getChildren().add(questionIdLabel);
		            
		            // Add all components to question card
		            questionCard.getChildren().addAll(
		                questionHeader,
		                questionText,
		                optionsLabel,
		                optionsContainer,
		                answerBox,
		                footer
		            );
		            
		            questionsContainer.getChildren().add(questionCard);
		            questionNumber++;
		        }
		        
		        scrollPane.setContent(questionsContainer);
		        
		        // Footer with statistics and close button
		        HBox footer = new HBox(15);
		        footer.setAlignment(Pos.CENTER_RIGHT);
		        footer.setStyle("-fx-padding: 15 0 0 0;");
		        
		        // Statistics
		        Label statsLabel = new Label("Total Questions: " + (questionNumber - 1));
		        statsLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #7f8c8d;");
		        
		        HBox.setHgrow(statsLabel, Priority.ALWAYS);
		        
		        Button btnClose = new Button("Close");
		        btnClose.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8 20;");
		        btnClose.setOnAction(e -> questionsStage.close());
		        
		        footer.getChildren().addAll(statsLabel, btnClose);
		        
		        // Assemble the main layout
		        root.getChildren().addAll(header, new Separator(), scrollPane, footer);
		        
		        Scene scene = new Scene(root, 850, 650);
		        questionsStage.setScene(scene);
		        questionsStage.showAndWait();
		        
		    } catch (SQLException e) {
		        e.printStackTrace();
		        showAlert("Error", "Failed to load questions: " + e.getMessage());
		    }
		}

    private boolean validateAndSaveExam(Exam exam, String title, String durationStr, 
                                      String totalMarksStr, String passingMarksStr, String department) {
        // Validation
        if (title.isEmpty() || durationStr.isEmpty() || totalMarksStr.isEmpty() || 
            passingMarksStr.isEmpty()) {
            showAlert("Error", "All fields are required!");
            return false;
        }
        
        try {
            int duration = Integer.parseInt(durationStr);
            int totalMarks = Integer.parseInt(totalMarksStr);
            int passingMarks = Integer.parseInt(passingMarksStr);
            
            if (duration < 1 || duration > 180) {
                showAlert("Error", "Duration must be 1-180 minutes");
                return false;
            }
            
            if (totalMarks <= 0) {
                showAlert("Error", "Total marks must be positive");
                return false;
            }
            
            if (passingMarks < 0 || passingMarks > totalMarks) {
                showAlert("Error", "Passing marks must be 0-" + totalMarks);
                return false;
            }
            
            // Update database
            Connection conn = DatabaseConnection.getConnection();
            String sql = "UPDATE exams SET exam_title = ?, duration_minutes = ?, " +
                        "total_marks = ?, passing_marks = ?, department = ? " +
                        "WHERE exam_id = ?";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, title);
            pstmt.setInt(2, duration);
            pstmt.setInt(3, totalMarks);
            pstmt.setInt(4, passingMarks);
            pstmt.setString(5, department);
            pstmt.setInt(6, exam.getExamId());
            
            int rows = pstmt.executeUpdate();
            return rows > 0;
            
        } catch (NumberFormatException e) {
            showAlert("Error", "Please enter valid numbers!");
            return false;
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Database error: " + e.getMessage());
            return false;
        }
    }
   
    private void loadAllExams(TableView<Exam> examsTable) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            // Check if is_deleted column exists
            String checkColumnSql = "SHOW COLUMNS FROM exams LIKE 'is_deleted'";
            boolean hasDeletedColumn = false;
            try {
                Statement checkStmt = conn.createStatement();
                ResultSet checkRs = checkStmt.executeQuery(checkColumnSql);
                hasDeletedColumn = checkRs.next();
                checkStmt.close();
            } catch (SQLException e) {
                hasDeletedColumn = false;
            }
            
            String sql;
            if (hasDeletedColumn) {
                sql = "SELECT e.* FROM exams e WHERE e.is_deleted = false ORDER BY e.created_at DESC";
            } else {
                sql = "SELECT e.* FROM exams e ORDER BY e.created_at DESC";
            }
            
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
                
                // Get department
                try {
                    exam.setDepartment(rs.getString("department"));
                } catch (SQLException e) {
                    exam.setDepartment("General");
                }
                
                // Get is_deleted if column exists
                if (hasDeletedColumn) {
                    try {
                        exam.setDeleted(rs.getBoolean("is_deleted"));
                    } catch (SQLException e) {
                        exam.setDeleted(false);
                    }
                } else {
                    exam.setDeleted(false);
                }
                
                allExams.add(exam);
            }
            
            examsTable.setItems(allExams);
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Database Error", "Failed to load exams: " + e.getMessage());
        }
    }

    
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

    
    private void searchExams(String keyword, String statusFilter, String instructorFilter,String yearFilter) {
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
            if (statusFilter != null && !"All Status".equals(statusFilter)) {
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
            
            if (yearFilter != null && !"All Years".equals(yearFilter)) {
                try {
                    int year = Integer.parseInt(yearFilter.replace("st", "").replace("nd", "")
                                                         .replace("rd", "").replace("th", "")
                                                         .replace(" Year", "").trim());
                    sql.append(" AND e.academic_year = ?");
                    params.add(year);
                } catch (NumberFormatException ex) {
                	ex.printStackTrace();
                    showAlert("Search Error", "Failed to search exams: " + ex.getMessage());
                
                }
            }

            
            sql.append(" ORDER BY e.created_at DESC");
            
            PreparedStatement pstmt = conn.prepareStatement(sql.toString());
            for (int i = 0; i < params.size(); i++) {
                Object param = params.get(i);
                if (param instanceof LocalDateTime) {
                    pstmt.setTimestamp(i + 1, Timestamp.valueOf((LocalDateTime) param));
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
            
            // Update UI table
            TableView<Exam> examsTable = findExamsTableView();
            if (examsTable != null) {
                examsTable.setItems(allExams);
                examsTable.refresh();
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Search Error", "Failed to search exams: " + e.getMessage());
        }
    }

    
    private TableView<Exam> findExamsTableView() {
        Node content = contentArea.getChildren().get(0);
        if (content instanceof ScrollPane) {
            ScrollPane scrollPane = (ScrollPane) content;
            Node scrollContent = scrollPane.getContent();
            if (scrollContent instanceof VBox) {
                VBox mainContent = (VBox) scrollContent;
                for (Node node : mainContent.getChildren()) {
                    if (node instanceof TableView) {
                        TableView<?> tableView = (TableView<?>) node;
                        if (tableView.getItems() != null && !tableView.getItems().isEmpty()) {
                            Object firstItem = tableView.getItems().get(0);
                            if (firstItem instanceof Exam) {
                                return (TableView<Exam>) tableView;
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    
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
                FROM (SELECT COUNT(*) as question_count FROM questions GROUP BY exam_id) as counts
                """;
            Statement avgQuestionsStmt = conn.createStatement();
            rs = avgQuestionsStmt.executeQuery(avgQuestionsSql);
            if (rs.next()) {
                updateExamStatCard(avgQuestionsCard, String.format("%.1f", rs.getDouble("avg_questions")));
            }
            
            // Average score
            String avgScoreSql = """
                SELECT COALESCE(AVG(percentage), 0) as avg_score 
                FROM results WHERE percentage IS NOT NULL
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

    
    private void updateExamStatCard(VBox card, String newValue) {
        if (card.getChildren().size() >= 2) {
            Label valueLabel = (Label) card.getChildren().get(1);
            valueLabel.setText(newValue);
        }
    }

    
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

    private void showAllExamQuestions(int examId) {
        try {
            Stage questionsStage = new Stage();
            questionsStage.setTitle("Exam Questions - All Questions with Answers");
            questionsStage.initModality(Modality.APPLICATION_MODAL);
            
            VBox root = new VBox(15);
            root.setStyle("-fx-padding: 20; -fx-background-color: #f5f7fa;");
            root.setPrefWidth(900);
            root.setPrefHeight(700);
            
            // Header with exam info
            Connection conn = DatabaseConnection.getConnection();
            String examInfoSql = "SELECT exam_title, duration_minutes, total_marks FROM exams WHERE exam_id = ?";
            PreparedStatement examInfoStmt = conn.prepareStatement(examInfoSql);
            examInfoStmt.setInt(1, examId);
            ResultSet examInfoRs = examInfoStmt.executeQuery();
            
            String examTitle = "Exam";
            int duration = 0;
            int totalMarks = 0;
            
            if (examInfoRs.next()) {
                examTitle = examInfoRs.getString("exam_title");
                duration = examInfoRs.getInt("duration_minutes");
                totalMarks = examInfoRs.getInt("total_marks");
            }
            
            // Header section
            VBox headerBox = new VBox(10);
            headerBox.setStyle("-fx-padding: 15; -fx-background-color: white; -fx-background-radius: 10;");
            
            Label titleLabel = new Label("📚 " + examTitle);
            titleLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            HBox examInfoBox = new HBox(20);
            examInfoBox.setAlignment(Pos.CENTER_LEFT);
            
            Label durationLabel = new Label("⏱️ Duration: " + duration + " minutes");
            durationLabel.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 14px;");
            
            Label marksLabel = new Label("📊 Total Marks: " + totalMarks);
            marksLabel.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 14px;");
            
            examInfoBox.getChildren().addAll(durationLabel, marksLabel);
            
            headerBox.getChildren().addAll(titleLabel, examInfoBox);
            
            // Create scrollable content area
            ScrollPane scrollPane = new ScrollPane();
            scrollPane.setFitToWidth(true);
            scrollPane.setStyle("-fx-background: transparent; -fx-background-color: transparent; -fx-padding: 10;");
            
            VBox questionsContainer = new VBox(15);
            questionsContainer.setStyle("-fx-padding: 10;");
            
            // Load all questions
            String sql = """
                SELECT q.*, 
                       q.option_a, q.option_b, q.option_c, q.option_d,
                       q.correct_answer, q.marks
                FROM questions q 
                WHERE q.exam_id = ? 
                ORDER BY q.question_id
                """;
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, examId);
            ResultSet rs = pstmt.executeQuery();
            
            int questionNumber = 1;
            int totalQuestions = 0;
            int totalQuestionMarks = 0;
            
            while (rs.next()) {
                // Create question card
                VBox questionCard = new VBox(15);
                questionCard.setStyle("-fx-background-color: white; -fx-padding: 20; -fx-background-radius: 10; " +
                                     "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 10, 0, 0, 0);");
                
                // Question header
                HBox questionHeader = new HBox();
                questionHeader.setAlignment(Pos.CENTER_LEFT);
                
                Label qNumberLabel = new Label("Question " + questionNumber);
                qNumberLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
                
                Label marksLabelQ = new Label("[" + rs.getInt("marks") + " marks]");
                marksLabelQ.setStyle("-fx-font-size: 14px; -fx-text-fill: #e74c3c; -fx-font-weight: bold;");
                
                HBox.setHgrow(qNumberLabel, Priority.ALWAYS);
                questionHeader.getChildren().addAll(qNumberLabel, marksLabelQ);
                
                // Question text
                TextArea questionText = new TextArea(rs.getString("question_text"));
                questionText.setWrapText(true);
                questionText.setEditable(false);
                questionText.setStyle("-fx-font-size: 14px; -fx-background-color: #f8f9fa; " +
                                     "-fx-border-color: #e0e0e0; -fx-border-radius: 5;");
                questionText.setPrefRowCount(2);
                questionText.setPrefHeight(60);
                
                // Options section
                VBox optionsContainer = new VBox(10);
                Label optionsLabel = new Label("Choices:");
                optionsLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #7f8c8d;");
                
                // Create options (A, B, C, D) with their text
                String[] optionLetters = {"A", "B", "C", "D"};
                String[] optionColumns = {"option_a", "option_b", "option_c", "option_d"};
                
                for (int i = 0; i < 4; i++) {
                    HBox optionRow = new HBox(10);
                    optionRow.setAlignment(Pos.CENTER_LEFT);
                    
                    // Option letter in a colored box
                    Label optionLetter = new Label(optionLetters[i]);
                    optionLetter.setStyle("-fx-font-weight: bold; -fx-text-fill: white; -fx-min-width: 25; " +
                                         "-fx-min-height: 25; -fx-alignment: center; " +
                                         "-fx-background-color: #3498db; -fx-background-radius: 3;");
                    
                    // Option text
                    String optionText = rs.getString(optionColumns[i]);
                    if (optionText == null) optionText = "";
                    
                    TextArea optionTextArea = new TextArea(optionText);
                    optionTextArea.setWrapText(true);
                    optionTextArea.setEditable(false);
                    optionTextArea.setStyle("-fx-font-size: 13px; -fx-background-color: #f8f9fa; " +
                                           "-fx-border-color: #e0e0e0; -fx-border-radius: 5;");
                    optionTextArea.setPrefRowCount(1);
                    optionTextArea.setPrefHeight(40);
                    optionTextArea.setPrefWidth(650);
                    
                    // Check if this is the correct answer
                    String correctAnswer = rs.getString("correct_answer");
                    boolean isCorrect = optionLetters[i].equals(correctAnswer);
                    
                    if (isCorrect) {
                        optionRow.setStyle("-fx-background-color: #d4edda; -fx-padding: 8; -fx-border-radius: 5; " +
                                         "-fx-border-color: #28a745; -fx-border-width: 1;");
                        
                        Label correctLabel = new Label("✓ Correct Answer");
                        correctLabel.setStyle("-fx-text-fill: #28a745; -fx-font-weight: bold; -fx-font-size: 12px;");
                        
                        HBox correctBox = new HBox(5);
                        correctBox.setAlignment(Pos.CENTER_RIGHT);
                        correctBox.getChildren().add(correctLabel);
                        
                        HBox.setHgrow(optionTextArea, Priority.ALWAYS);
                        optionRow.getChildren().addAll(optionLetter, optionTextArea, correctBox);
                    } else {
                        optionRow.getChildren().addAll(optionLetter, optionTextArea);
                    }
                    
                    optionsContainer.getChildren().add(optionRow);
                }
                
                // Correct answer summary
                HBox answerSummary = new HBox(10);
                answerSummary.setAlignment(Pos.CENTER_LEFT);
                answerSummary.setStyle("-fx-background-color: #e8f4fd; -fx-padding: 12; -fx-border-radius: 5;");
                
                Label correctAnswerLabel = new Label("Correct Answer: ");
                correctAnswerLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #3498db;");
                
                Label answerValue = new Label(rs.getString("correct_answer"));
                answerValue.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2ecc71; " +
                                   "-fx-padding: 5 15; -fx-background-color: white; -fx-background-radius: 5;");
                
                Label answerTextLabel = new Label();
                // Get the text of the correct answer
                String correctOptionColumn = "option_" + rs.getString("correct_answer").toLowerCase();
                String correctAnswerText = rs.getString(correctOptionColumn);
                if (correctAnswerText != null) {
                    answerTextLabel.setText("- " + correctAnswerText);
                    answerTextLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #2c3e50;");
                }
                
                answerSummary.getChildren().addAll(correctAnswerLabel, answerValue, answerTextLabel);
                
                // Add all components to question card
                questionCard.getChildren().addAll(
                    questionHeader,
                    questionText,
                    optionsLabel,
                    optionsContainer,
                    answerSummary
                );
                
                questionsContainer.getChildren().add(questionCard);
                questionNumber++;
                totalQuestions++;
                totalQuestionMarks += rs.getInt("marks");
            }
            
            scrollPane.setContent(questionsContainer);
            
            // Statistics footer
            HBox statsFooter = new HBox(15);
            statsFooter.setAlignment(Pos.CENTER_LEFT);
            statsFooter.setStyle("-fx-padding: 15; -fx-background-color: white; -fx-background-radius: 10;");
            
            Label totalQuestionsLabel = new Label("📋 Total Questions: " + totalQuestions);
            totalQuestionsLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
            
            Label totalMarksLabel = new Label("📊 Total Marks in Questions: " + totalQuestionMarks);
            totalMarksLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
            
            Label examMarksLabel = new Label("🎯 Exam Total Marks: " + totalMarks);
            examMarksLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
            
            statsFooter.getChildren().addAll(totalQuestionsLabel, totalMarksLabel, examMarksLabel);
            
            // Action buttons
            HBox buttonBox = new HBox(15);
            buttonBox.setAlignment(Pos.CENTER_RIGHT);
            buttonBox.setStyle("-fx-padding: 15 0 0 0;");
            
            Button btnPrint = new Button("🖨️ Print Questions");
            btnPrint.setStyle("-fx-background-color: #9b59b6; -fx-text-fill: white; -fx-font-weight: bold;");
            Button btnExport = new Button("📁 Export as PDF");
            btnExport.setStyle("-fx-background-color: #34495e; -fx-text-fill: white; -fx-font-weight: bold;");

            // Use a local variable reference that's effectively final
            String finalExamTitle = examTitle;
            VBox finalQuestionsContainer = questionsContainer;

            btnPrint.setOnAction(e -> printQuestions(finalQuestionsContainer, finalExamTitle));
            btnExport.setOnAction(e -> exportQuestionsToPDF(finalQuestionsContainer, finalExamTitle));
            // Assemble the main layout
            root.getChildren().addAll(headerBox, scrollPane, statsFooter, buttonBox);
            
            Scene scene = new Scene(root, 900, 700);
            questionsStage.setScene(scene);
            questionsStage.showAndWait();
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load questions: " + e.getMessage());
        }
    }

    // Helper method for printing (placeholder)
    private void printQuestions(VBox questionsContainer, String examTitle) {
        showAlert("Info", "Print functionality would open print dialog for: " + examTitle);
    }

    // Helper method for PDF export (placeholder)
    private void exportQuestionsToPDF(VBox questionsContainer, String examTitle) {
        showAlert("Info", "PDF export functionality would save: " + examTitle + " questions as PDF");
    }
 
	private void exportExamsToImage() {
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        String sql = """
	            SELECT 
	                e.exam_id,
	                e.exam_title,
	                CONCAT(u.first_name, ' ', u.last_name) as instructor,
	                e.department,
	                e.academic_year,
	                e.duration_minutes,
	                e.total_marks,
	                e.passing_marks,
	                e.start_date,
	                e.end_date,
	                CASE 
	                    WHEN e.is_published = false THEN 'Draft'
	                    WHEN e.start_date > NOW() THEN 'Upcoming'
	                    WHEN e.end_date < NOW() THEN 'Completed'
	                    ELSE 'Active'
	                END as status,
	                (SELECT COUNT(*) FROM questions q WHERE q.exam_id = e.exam_id) as question_count,
	                COALESCE((SELECT COUNT(*) FROM results r WHERE r.exam_id = e.exam_id), 0) as attempt_count,
	                COALESCE((SELECT AVG(percentage) FROM results r WHERE r.exam_id = e.exam_id), 0) as avg_score
	            FROM exams e
	            LEFT JOIN users u ON e.instructor_id = u.user_id
	            WHERE e.is_deleted = false
	            ORDER BY e.created_at DESC
	            """;
	        
	        PreparedStatement pstmt = conn.prepareStatement(sql);
	        ResultSet rs = pstmt.executeQuery();
	        
	        VBox imageContent = new VBox(20);
	        imageContent.setStyle("-fx-padding: 40; -fx-background-color: white;");
	        imageContent.setPrefWidth(1000);
	        
	        HBox headerBox = new HBox();
	        headerBox.setStyle("-fx-padding: 0 0 20 0; -fx-border-color: #3498db; -fx-border-width: 0 0 2 0;");
	        
	        VBox headerText = new VBox(5);
	        Label title = new Label("📊 Exam Report - Detailed Summary");
	        title.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
	        
	        Label subtitle = new Label("Generated on: " + LocalDateTime.now().format(
	            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
	        subtitle.setStyle("-fx-font-size: 12px; -fx-text-fill: #7f8c8d;");
	        
	        headerText.getChildren().addAll(title, subtitle);
	        headerBox.getChildren().add(headerText);
	        
	        String summarySql = """
	            SELECT 
	                COUNT(*) as total_exams,
	                SUM(CASE WHEN is_published = true THEN 1 ELSE 0 END) as published,
	                SUM(CASE WHEN is_published = false THEN 1 ELSE 0 END) as draft,
	                COALESCE(AVG(duration_minutes), 0) as avg_duration,
	                COALESCE(AVG(total_marks), 0) as avg_total_marks
	            FROM exams WHERE is_deleted = false
	            """;
	        
	        PreparedStatement summaryStmt = conn.prepareStatement(summarySql);
	        ResultSet summaryRs = summaryStmt.executeQuery();
	        
	        if (summaryRs.next()) {
	            HBox summaryBox = new HBox(20);
	            summaryBox.setStyle("-fx-padding: 15; -fx-background-color: #f8f9fa; -fx-border-radius: 5;");
	            
	            VBox totalExams = createSummaryCard("📚 Total Exams", 
	                String.valueOf(summaryRs.getInt("total_exams")), "#3498db");
	            VBox publishedExams = createSummaryCard("✅ Published", 
	                String.valueOf(summaryRs.getInt("published")), "#2ecc71");
	            VBox draftExams = createSummaryCard("📝 Draft", 
	                String.valueOf(summaryRs.getInt("draft")), "#f39c12");
	            VBox avgDuration = createSummaryCard("⏱️ Avg Duration", 
	                String.format("%.0f min", summaryRs.getDouble("avg_duration")), "#9b59b6");
	            VBox avgMarks = createSummaryCard("📊 Avg Total Marks", 
	                String.format("%.0f", summaryRs.getDouble("avg_total_marks")), "#e74c3c");
	            
	            summaryBox.getChildren().addAll(totalExams, publishedExams, draftExams, avgDuration, avgMarks);
	            imageContent.getChildren().addAll(headerBox, summaryBox);
	        }
	        
	        GridPane table = new GridPane();
	        table.setStyle("-fx-background-color: white; -fx-border-color: #dee2e6; -fx-border-width: 1;");
	        table.setHgap(1);
	        table.setVgap(1);
	        
	        String[] headers = {"ID", "Exam Title", "Instructor", "Dept", "Year", "Duration", 
	                           "Total Marks", "Passing", "Start Date", "End Date", "Status", 
	                           "Questions", "Attempts", "Avg Score"};
	        double[] columnWidths = {40, 180, 100, 50, 50, 70, 70, 70, 120, 120, 80, 70, 70, 80};
	        
	        for (int i = 0; i < headers.length; i++) {
	            Label headerCell = new Label(headers[i]);
	            headerCell.setStyle("-fx-font-weight: bold; -fx-text-fill: white; -fx-font-size: 11px;");
	            headerCell.setAlignment(Pos.CENTER);
	            headerCell.setPrefWidth(columnWidths[i]);
	            headerCell.setMinHeight(30);
	            headerCell.setMaxHeight(30);
	            
	            StackPane headerContainer = new StackPane(headerCell);
	            headerContainer.setStyle("-fx-background-color: #2c3e50; -fx-padding: 5;");
	            headerContainer.setPrefWidth(columnWidths[i]);
	            
	            table.add(headerContainer, i, 0);
	        }
	        
	        int rowIndex = 1;
	        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("MM/dd/yy HH:mm");
	        
	        while (rs.next()) {
	            String rowColor = (rowIndex % 2 == 0) ? "#ffffff" : "#f8f9fa";
	            
	            for (int col = 0; col < headers.length; col++) {
	                String value = getCellValue(rs, col, dateFormatter);
	                Label cell = new Label(value);
	                cell.setStyle("-fx-font-size: 10px; -fx-text-fill: #2c3e50;");
	                cell.setAlignment(Pos.CENTER_LEFT);
	                cell.setWrapText(true);
	                cell.setPrefWidth(columnWidths[col]);
	                cell.setMinHeight(25);
	                cell.setMaxHeight(25);
	                
	                StackPane cellContainer = new StackPane(cell);
	                cellContainer.setStyle("-fx-background-color: " + rowColor + "; -fx-padding: 3; -fx-border-color: #dee2e6; -fx-border-width: 0 0 1 0;");
	                cellContainer.setPrefWidth(columnWidths[col]);
	                
	                table.add(cellContainer, col, rowIndex);
	            }
	            rowIndex++;
	        }
	        
	        VBox tableContainer = new VBox();
	        tableContainer.setStyle("-fx-max-height: 400;");
	        
	        Label tableTitle = new Label("📋 Exam Details (" + (rowIndex - 1) + " exams)");
	        tableTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50; -fx-padding: 10 0 5 0;");
	        
	        tableContainer.getChildren().addAll(tableTitle, table);
	        
	        HBox footerBox = new HBox(20);
	        footerBox.setStyle("-fx-padding: 20 0 0 0; -fx-border-color: #eee; -fx-border-width: 1 0 0 0;");
	        
	        Label footerLabel = new Label("E-Learning System - Admin Report | Generated by: " + 
	            SessionManager.getInstance().getCurrentUser().getFullName());
	        footerLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: #95a5a6;");
	        
	        footerBox.getChildren().add(footerLabel);
	        
	        imageContent.getChildren().addAll(tableContainer, footerBox);
	        
	        FileChooser fileChooser = new FileChooser();
	        fileChooser.setTitle("Save Exam Report as Image");
	        fileChooser.getExtensionFilters().addAll(
	            new FileChooser.ExtensionFilter("PNG Files", "*.png"),
	            new FileChooser.ExtensionFilter("JPG Files", "*.jpg")
	        );
	        fileChooser.setInitialFileName("exam_report_table_" + 
	            LocalDate.now() + ".png");
	        
	        Stage stage = (Stage) contentArea.getScene().getWindow();
	        File file = fileChooser.showSaveDialog(stage);
	        
	        if (file != null) {
	            Scene scene = new Scene(imageContent);
	            WritableImage image = imageContent.snapshot(null, null);
	            BufferedImage bufferedImage = SwingFXUtils.fromFXImage(image, null);
	            
	            String extension = file.getName().substring(file.getName().lastIndexOf(".") + 1);
	            ImageIO.write(bufferedImage, extension, file);
	            
	            showAlert("Success", "Report saved as image: " + file.getName());
	            
	            if (Desktop.isDesktopSupported()) {
	                Desktop.getDesktop().open(file.getParentFile());
	            }
	        }
	        
	    } catch (Exception e) {
	        e.printStackTrace();
	        showAlert("Error", "Failed to export image: " + e.getMessage());
	    }
	}

	private String getCellValue(ResultSet rs, int columnIndex, DateTimeFormatter dateFormatter) throws SQLException {
	    switch (columnIndex) {
	        case 0: return String.valueOf(rs.getInt("exam_id"));
	        case 1: 
	            String title = rs.getString("exam_title");
	            return (title.length() > 25) ? title.substring(0, 22) + "..." : title;
	        case 2: 
	            String instructor = rs.getString("instructor");
	            return (instructor != null && instructor.length() > 12) ? 
	                   instructor.substring(0, 9) + "..." : instructor;
	        case 3: return rs.getString("department");
	        case 4: 
	            int year = rs.getInt("academic_year");
	            return year + getOrdinalSuffix(year);
	        case 5: return rs.getInt("duration_minutes") + " min";
	        case 6: return String.valueOf(rs.getInt("total_marks"));
	        case 7: return String.valueOf(rs.getInt("passing_marks"));
	        case 8: 
	            Timestamp startTs = rs.getTimestamp("start_date");
	            return startTs != null ? startTs.toLocalDateTime().format(dateFormatter) : "";
	        case 9: 
	            Timestamp endTs = rs.getTimestamp("end_date");
	            return endTs != null ? endTs.toLocalDateTime().format(dateFormatter) : "";
	        case 10: return rs.getString("status");
	        case 11: return String.valueOf(rs.getInt("question_count"));
	        case 12: return String.valueOf(rs.getInt("attempt_count"));
	        case 13: 
	            double avgScore = rs.getDouble("avg_score");
	            return String.format("%.1f%%", avgScore);
	        default: return "";
	    }
	}

	private VBox createSummaryCard(String title, String value, String color) {
	    VBox card = new VBox(5);
	    card.setAlignment(Pos.CENTER);
	    card.setStyle("-fx-background-color: white; -fx-padding: 10; -fx-border-radius: 5; " +
	                 "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 5, 0, 0, 0);");
	    card.setPrefWidth(120);
	    
	    Label titleLabel = new Label(title);
	    titleLabel.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 10px; -fx-font-weight: bold;");
	    titleLabel.setAlignment(Pos.CENTER);
	    
	    Label valueLabel = new Label(value);
	    valueLabel.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 18px; -fx-font-weight: bold;");
	    valueLabel.setAlignment(Pos.CENTER);
	    
	    card.getChildren().addAll(titleLabel, valueLabel);
	    return card;
	    }
	
	private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
	

    
    private void handleCreateExam() {
	    Stage dialog = new Stage();
	    dialog.setTitle("Create New Exam");
	    dialog.initModality(Modality.APPLICATION_MODAL);
	    
	    VBox root = new VBox();
	    root.setStyle("-fx-background-color: white;");
	    
	    VBox formContent = new VBox(15);
	    formContent.setStyle("-fx-padding: 25;");
	    
	    Label titleLabel = new Label("📝 Create New Exam");
	    titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
	    
	    VBox titleBox = new VBox(5);
	    Label lblTitle = new Label("Exam Title *");
	    lblTitle.setStyle("-fx-font-weight: bold;");
	    Label lblTitleDesc = new Label("Enter a descriptive title for the exam (required)");
	    lblTitleDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	    TextField txtExamTitle = new TextField();
	    txtExamTitle.setPromptText("e.g., Midterm Exam - Computer Science 101");
	    txtExamTitle.setPrefWidth(400);
	    titleBox.getChildren().addAll(lblTitle, lblTitleDesc, txtExamTitle);
	    VBox instructorBox = new VBox(5);
	    Label lblInstructor = new Label("Instructor *");
	    lblInstructor.setStyle("-fx-font-weight: bold;");
	    Label lblInstructorDesc = new Label("Select the instructor responsible for this exam (required)");
	    lblInstructorDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	    ComboBox<String> cmbInstructor = new ComboBox<>();
	    cmbInstructor.setPromptText("Select instructor");
	    cmbInstructor.setPrefWidth(400);
	    loadInstructors(cmbInstructor);
	    instructorBox.getChildren().addAll(lblInstructor, lblInstructorDesc, cmbInstructor);
	    
	    VBox departmentBox = new VBox(5);
	    Label lblDepartment = new Label("Department *");
	    lblDepartment.setStyle("-fx-font-weight: bold;");
	    Label lblDepartmentDesc = new Label("Select the department this exam belongs to (required)");
	    lblDepartmentDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	    ComboBox<String> cmbDepartment = new ComboBox<>();
	    cmbDepartment.getItems().addAll("IS", "IT", "SE", "CS", "DS");
	    cmbDepartment.setPromptText("Select Department");
	    cmbDepartment.setPrefWidth(200);
	    departmentBox.getChildren().addAll(lblDepartment, lblDepartmentDesc, cmbDepartment);
	   
	    // Academic Year
	    VBox academicYearBox = new VBox(5);
	    Label lblAcademicYear = new Label("Academic Year *");
	    lblAcademicYear.setStyle("-fx-font-weight: bold;");
	    Label lblAcademicYearDesc = new Label("Select the academic year this exam is for (required)");
	    lblAcademicYearDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	    ComboBox<String> cmbAcademicYear = new ComboBox<>();
	    cmbAcademicYear.getItems().addAll("1st Year", "2nd Year", "3rd Year", "4th Year", "5th Year");
	    cmbAcademicYear.setValue("1st Year");
	    cmbAcademicYear.setPrefWidth(150);
	    academicYearBox.getChildren().addAll(lblAcademicYear, lblAcademicYearDesc, cmbAcademicYear);
	    
	    // Duration
	    VBox durationBox = new VBox(5);
	    Label lblDuration = new Label("Duration *");
	    lblDuration.setStyle("-fx-font-weight: bold;");
	    Label lblDurationDesc = new Label("Exam duration in minutes (1-180 minutes)");
	    lblDurationDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	    HBox durationInputBox = new HBox(10);
	    TextField txtDuration = new TextField();
	    txtDuration.setPromptText("e.g., 60");
	    txtDuration.setPrefWidth(100);
	    Label durationLabel = new Label("minutes");
	    durationLabel.setStyle("-fx-text-fill: #7f8c8d;");
	    durationInputBox.getChildren().addAll(txtDuration, durationLabel);
	    durationBox.getChildren().addAll(lblDuration, lblDurationDesc, durationInputBox);
	    
	    // Marks
	    VBox marksBox = new VBox(5);
	    Label lblMarks = new Label("Marks *");
	    lblMarks.setStyle("-fx-font-weight: bold;");
	    Label lblMarksDesc = new Label("Set total marks and passing marks (required)");
	    lblMarksDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	    HBox marksInputBox = new HBox(15);
	    
	    VBox totalMarksBox = new VBox(3);
	    Label lblTotalMarks = new Label("Total Marks");
	    lblTotalMarks.setStyle("-fx-font-size: 12px;");
	    TextField txtTotalMarks = new TextField();
	    txtTotalMarks.setPromptText("e.g., 100");
	    txtTotalMarks.setPrefWidth(120);
	    totalMarksBox.getChildren().addAll(lblTotalMarks, txtTotalMarks);
	    
	    VBox passingMarksBox = new VBox(3);
	    Label lblPassingMarks = new Label("Passing Marks");
	    lblPassingMarks.setStyle("-fx-font-size: 12px;");
	    TextField txtPassingMarks = new TextField();
	    txtPassingMarks.setPromptText("e.g., 40");
	    txtPassingMarks.setPrefWidth(120);
	    passingMarksBox.getChildren().addAll(lblPassingMarks, txtPassingMarks);
	    
	    marksInputBox.getChildren().addAll(totalMarksBox, passingMarksBox);
	    marksBox.getChildren().addAll(lblMarks, lblMarksDesc, marksInputBox);
	    
	    // Date and time controls
	    VBox scheduleBox = new VBox(10);
	    Label lblSchedule = new Label("Exam Schedule *");
	    lblSchedule.setStyle("-fx-font-weight: bold;");
	    Label lblScheduleDesc = new Label("Set start and end date/time for the exam (required) - Use 12-hour format with AM/PM");
	    lblScheduleDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	    
	    
	    VBox startDateTimeBox = new VBox(5);
	    Label lblStartDate = new Label("Start Date & Time");
	    lblStartDate.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
	    HBox startInputBox = new HBox(10);
	    DatePicker dpStartDate = new DatePicker();
	    dpStartDate.setPromptText("Start date");
	    
	    // Create a ComboBox for AM/PM selection for start time
	    HBox startTimeBox = new HBox(5);
	    TextField txtStartTime = new TextField();
	    txtStartTime.setPromptText("HH:MM");
	    txtStartTime.setPrefWidth(80);
	    
	    ComboBox<String> cmbStartAmPm = new ComboBox<>();
	    cmbStartAmPm.getItems().addAll("AM", "PM");
	    cmbStartAmPm.setValue("AM");
	    cmbStartAmPm.setPrefWidth(60);
	    
	    startTimeBox.getChildren().addAll(
	        new VBox(3, new Label("Time:"), txtStartTime),
	        new VBox(3, new Label("AM/PM:"), cmbStartAmPm)
	    );
	    
	    startInputBox.getChildren().addAll(
	        new VBox(3, new Label("Date:"), dpStartDate),
	        startTimeBox
	    );
	    startDateTimeBox.getChildren().addAll(lblStartDate, startInputBox);
	    
	    VBox endDateTimeBox = new VBox(5);
	    Label lblEndDate = new Label("End Date & Time");
	    lblEndDate.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
	    HBox endInputBox = new HBox(10);
	    DatePicker dpEndDate = new DatePicker();
	    dpEndDate.setPromptText("End date");
	    
	    // Create a ComboBox for AM/PM selection for end time
	    HBox endTimeBox = new HBox(5);
	    TextField txtEndTime = new TextField();
	    txtEndTime.setPromptText("HH:MM");
	    txtEndTime.setPrefWidth(80);
	    
	    ComboBox<String> cmbEndAmPm = new ComboBox<>();
	    cmbEndAmPm.getItems().addAll("AM", "PM");
	    cmbEndAmPm.setValue("PM");
	    cmbEndAmPm.setPrefWidth(60);
	    
	    endTimeBox.getChildren().addAll(
	        new VBox(3, new Label("Time:"), txtEndTime),
	        new VBox(3, new Label("AM/PM:"), cmbEndAmPm)
	    );
	    
	    endInputBox.getChildren().addAll(
	        new VBox(3, new Label("Date:"), dpEndDate),
	        endTimeBox
	    );
	    endDateTimeBox.getChildren().addAll(lblEndDate, endInputBox);
	    
	    scheduleBox.getChildren().addAll(lblSchedule, lblScheduleDesc, startDateTimeBox, endDateTimeBox);
	    
	    // Publish option
	    VBox publishBox = new VBox(5);
	    Label lblPublish = new Label("Publication Status");
	    lblPublish.setStyle("-fx-font-weight: bold;");
	    Label lblPublishDesc = new Label("Check to publish exam immediately, uncheck to save as draft");
	    lblPublishDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	    CheckBox chkPublished = new CheckBox("Publish exam immediately");
	    publishBox.getChildren().addAll(lblPublish, lblPublishDesc, chkPublished);
	    
	    // Validation labels
	    Label validationLabel = new Label();
	    validationLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
	    
	    // Required fields note
	    Label lblRequiredNote = new Label("* Required fields");
	    lblRequiredNote.setStyle("-fx-font-size: 11px; -fx-text-fill: #e74c3c; -fx-font-weight: bold;");
	    
	    // Buttons
	    HBox buttonBox = new HBox(15);
	    buttonBox.setAlignment(Pos.CENTER_RIGHT);
	    
	    Button btnCreate = new Button("🚀 Create Exam");
	    btnCreate.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 10 25;");
	    btnCreate.setPrefWidth(150);
	    
	    Button btnCancel = new Button("Cancel");
	    btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white; -fx-padding: 10 25;");
	    btnCancel.setPrefWidth(150);
	    
	    buttonBox.getChildren().addAll(btnCancel, btnCreate);
	    
	    // Add components to formContent
	    formContent.getChildren().addAll(
	        titleLabel,
	        new Separator(),
	        titleBox,
	        instructorBox,
	        departmentBox,
	        academicYearBox,
	        durationBox,
	        marksBox,
	        scheduleBox,
	        publishBox,
	        validationLabel,
	        new Separator(),
	        lblRequiredNote,
	        buttonBox
	    );
	    
	    // Event handlers
	    btnCreate.setOnAction(e -> {
	        if (validateExamForm(txtExamTitle, cmbInstructor, txtDuration, txtTotalMarks, 
	                           txtPassingMarks, dpStartDate, txtStartTime, cmbStartAmPm,
	                           dpEndDate, txtEndTime, cmbEndAmPm,
	                           cmbDepartment, cmbAcademicYear, validationLabel)) {
	            createExam(
	                txtExamTitle.getText(),
	                cmbInstructor.getValue(),
	                Integer.parseInt(txtDuration.getText()),
	                Integer.parseInt(txtTotalMarks.getText()),
	                Integer.parseInt(txtPassingMarks.getText()),
	                dpStartDate.getValue(),
	                txtStartTime.getText(),
	                cmbStartAmPm.getValue(),
	                dpEndDate.getValue(),
	                txtEndTime.getText(),
	                cmbEndAmPm.getValue(),
	                cmbDepartment.getValue(),
	                cmbAcademicYear.getValue(),
	                chkPublished.isSelected()
	            );
	            showAlert("Success", "✅ Exam created successfully!");
	            dialog.close();
	            loadExamManagement();
	        }
	    });
	    
	    btnCancel.setOnAction(e -> dialog.close());
	    
	    // Create scroll pane and add form content
	    ScrollPane scrollPane = new ScrollPane(formContent);
	    scrollPane.setFitToWidth(true);
	    scrollPane.setPrefViewportHeight(600);
	    scrollPane.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
	    scrollPane.setPadding(new Insets(0));
	    
	    // Add scroll pane to root
	    root.getChildren().add(scrollPane);
	    
	    Scene scene = new Scene(root, 600, 650);
	    dialog.setScene(scene);
	    dialog.showAndWait();
	}
	    
    private boolean createExam(String title, String instructorName, int duration, 
                         int totalMarks, int passingMarks, LocalDate startDate, 
                         String startTime, String startAmPm, LocalDate endDate, 
                         String endTime, String endAmPm, 
		                         String department, String academicYear, boolean published) {
		    try {
		        Connection conn = DatabaseConnection.getConnection();
		        
		        int instructorId = getInstructorId(instructorName);
		        if (instructorId == -1) {
		            showAlert("Error", "Instructor not found!");
		            return false;
		        }
		        
		        int year = Integer.parseInt(academicYear.replace("st", "").replace("nd", "")
		                .replace("rd", "").replace("th", "")
		                .replace(" Year", "").trim());
		        
		        // Parse 12-hour time strings
		        LocalTime startLocalTime = parse12HourTime(startTime, startAmPm);
		        LocalTime endLocalTime = parse12HourTime(endTime, endAmPm);
		        
		        LocalDateTime startDateTime = LocalDateTime.of(startDate, startLocalTime);
		        LocalDateTime endDateTime = LocalDateTime.of(endDate, endLocalTime);
		        
		        String sql = "INSERT INTO exams (exam_title, instructor_id, duration_minutes, " +
		                "total_marks, passing_marks, start_date, end_date, department, " +
		                "academic_year, is_published, created_at) " +
		                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())";
		        
		        PreparedStatement pstmt = conn.prepareStatement(sql);
		        pstmt.setString(1, title);
		        pstmt.setInt(2, instructorId);
		        pstmt.setInt(3, duration);
		        pstmt.setInt(4, totalMarks);
		        pstmt.setInt(5, passingMarks);
		        pstmt.setTimestamp(6, Timestamp.valueOf(startDateTime));
		        pstmt.setTimestamp(7, Timestamp.valueOf(endDateTime));
		        pstmt.setString(8, department); 
		        pstmt.setInt(9, year);
		        pstmt.setBoolean(10, published);
		        
		        int rowsAffected = pstmt.executeUpdate();
		        return rowsAffected > 0;
		        
		    } catch (Exception e) {
		        e.printStackTrace();
		        showAlert("Error", "Failed to create exam: " + e.getMessage());
		        return false;
		    }
		}

    private LocalTime parse12HourTime(String timeString, String amPm) {
        try {
            // Remove any whitespace and convert to uppercase
            timeString = timeString.trim().toUpperCase();
            amPm = amPm.trim().toUpperCase();
            
            // Validate format (HH:MM or H:MM)
            if (!timeString.matches("^\\d{1,2}:\\d{2}$")) {
                throw new IllegalArgumentException("Invalid time format. Use HH:MM or H:MM");
            }
            
            String[] parts = timeString.split(":");
            int hour = Integer.parseInt(parts[0]);
            int minute = Integer.parseInt(parts[1]);
            
            // Validate hour range
            if (hour < 1 || hour > 12) {
                throw new IllegalArgumentException("Hour must be between 1 and 12");
            }
            
            // Validate minute range
            if (minute < 0 || minute > 59) {
                throw new IllegalArgumentException("Minute must be between 0 and 59");
            }
            
            // Convert 12-hour to 24-hour format
            if (amPm.equals("AM")) {
                if (hour == 12) {
                    hour = 0; // 12 AM = 0 hours
                }
            } else if (amPm.equals("PM")) {
                if (hour != 12) {
                    hour += 12; // PM hours add 12
                }
            } else {
                throw new IllegalArgumentException("AM/PM must be 'AM' or 'PM'");
            }
            
            return LocalTime.of(hour, minute);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid time format: " + timeString + " " + amPm + 
                                             ". Use format like '09:30 AM' or '2:45 PM'");
        }
    }
    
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

     private boolean validateExamForm(TextField txtTitle, ComboBox<String> cmbInstructor, 
             TextField txtDuration, TextField txtTotalMarks, TextField txtPassingMarks,
             DatePicker dpStartDate, TextField txtStartTime, ComboBox<String> cmbStartAmPm,
             DatePicker dpEndDate, TextField txtEndTime, ComboBox<String> cmbEndAmPm,
             ComboBox<String> cmbDepartment, ComboBox<String> cmbAcademicYear, 
             Label validationLabel) {

    	 			validationLabel.setText("");
        
        if (txtTitle.getText().trim().isEmpty()) {
            validationLabel.setText("Exam title is required");
            txtTitle.requestFocus();
            return false;
        }
        if (cmbAcademicYear.getValue() == null) {
            validationLabel.setText("Please select academic year");
            cmbAcademicYear.requestFocus();
            return false;
        }
        
        if (cmbInstructor.getValue() == null) {
            validationLabel.setText("Please select an instructor");
            cmbInstructor.requestFocus();
            return false;
        }
        if (cmbDepartment.getValue() == null || cmbDepartment.getValue().trim().isEmpty()) {
            validationLabel.setText("Please select a department");
            cmbDepartment.requestFocus();
            return false;
        }
        
       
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
        
         if (dpStartDate.getValue() == null || txtStartTime.getText().trim().isEmpty() || cmbStartAmPm.getValue() == null ||
		        dpEndDate.getValue() == null || txtEndTime.getText().trim().isEmpty() || cmbEndAmPm.getValue() == null) {
		        validationLabel.setText("Please select all date and time fields");
		        return false;
		    }
		    
		    try {
		        // Parse 12-hour time format
		        LocalTime startLocalTime = parse12HourTime(txtStartTime.getText(), cmbStartAmPm.getValue());
		        LocalTime endLocalTime = parse12HourTime(txtEndTime.getText(), cmbEndAmPm.getValue());
		        
		        LocalDateTime startDateTime = LocalDateTime.of(dpStartDate.getValue(), startLocalTime);
		        LocalDateTime endDateTime = LocalDateTime.of(dpEndDate.getValue(), endLocalTime);
		        
		        if (!endDateTime.isAfter(startDateTime)) {
		            validationLabel.setText("End date/time must be after start date/time");
		            return false;
		        }
		        
		        if (startDateTime.isBefore(LocalDateTime.now())) {
		            validationLabel.setText("Start time cannot be in the past");
		            return false;
		        }
		        
		        java.time.Duration duration = java.time.Duration.between(startDateTime, endDateTime);
		        if (duration.toMinutes() < 5) {
		            validationLabel.setText("Exam must be at least 5 minutes long");
		            return false;
        }
        
    } catch (Exception e) {
        validationLabel.setText("Invalid time format. Use HH:MM with AM/PM (e.g., 09:30 AM, 02:45 PM)");
        return false;
    }
    
    return true;
}

   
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
            
            VBox overviewBox = new VBox(15);
            overviewBox.setStyle("-fx-padding: 20; -fx-background-color: white; -fx-background-radius: 10;");
            
            Label overviewLabel = new Label("📈 System Overview");
            overviewLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            GridPane statsGrid = new GridPane();
            statsGrid.setHgap(20);
            statsGrid.setVgap(15);
            statsGrid.setStyle("-fx-padding: 10;");
            
            addStatRow(statsGrid, 0, "Total Users:", String.valueOf(getTotalUsers()));
            addStatRow(statsGrid, 1, "Active Users:", String.valueOf(getActiveUserCount()));
            addStatRow(statsGrid, 2, "Total Exams:", String.valueOf(getTotalExams()));
            addStatRow(statsGrid, 3, "Active Exams:", String.valueOf(getActiveExams()));
            addStatRow(statsGrid, 4, "Total Questions:", String.valueOf(getTotalQuestions()));
            addStatRow(statsGrid, 5, "Total Results:", String.valueOf(getTotalResults()));
            addStatRow(statsGrid, 6, "Average Score:", String.format("%.1f%%", getAverageScore()));
            addStatRow(statsGrid, 7, "Pass Rate:", String.format("%.1f%%", getPassRate()));
            
            overviewBox.getChildren().addAll(overviewLabel, new Separator(), statsGrid);
            
            statsContent.getChildren().addAll(overviewBox);
            
            contentArea.getChildren().setAll(new ScrollPane(statsContent));
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load system statistics: " + e.getMessage());
        }
    }
    
    @FXML
    public void handleGenerateReports() {
        try {
            Stage reportStage = new Stage();
            reportStage.setTitle("📊 Generate System Reports");
            reportStage.initModality(Modality.APPLICATION_MODAL);
            
            VBox root = new VBox(20);
            root.setStyle("-fx-padding: 30; -fx-background-color: white;");
            
            Label titleLabel = new Label("Generate System Reports");
            titleLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
            
            VBox reportOptions = new VBox(15);
            
            ComboBox<String> cmbReportType = new ComboBox<>();
            cmbReportType.getItems().addAll(
                "📋 User Activity Report",
                "📝 Exam Performance Report",
                "📊 System Statistics Report",
                "👥 Department-wise Report",
                "💰 Financial Summary (if applicable)"
            );
            cmbReportType.setValue("📋 User Activity Report");
            
            HBox dateRangeBox = new HBox(10);
            DatePicker dpStartDate = new DatePicker(java.time.LocalDate.now().minusDays(30));
            DatePicker dpEndDate = new DatePicker(java.time.LocalDate.now());
            dateRangeBox.getChildren().addAll (
                new Label("From:"), dpStartDate,
                new Label("To:"), dpEndDate
            );
            ComboBox<String> cmbFormat = new ComboBox<>();
            cmbFormat.getItems().addAll("PDF", "Excel", "CSV", "HTML", "Image (PNG)");
            cmbFormat.setValue("PDF");
            
            CheckBox chkIncludeCharts = new CheckBox("Include Charts/Graphs");
            chkIncludeCharts.setSelected(true);
            
            CheckBox chkDetailedLogs = new CheckBox("Include Detailed Logs");
            
            Button btnGenerate = new Button("Generate Report");
            btnGenerate.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
            btnGenerate.setPrefWidth(150);
            
            Button btnCancel = new Button("Cancel");
            btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
            btnCancel.setPrefWidth(150);
            
            HBox buttonBox = new HBox(15, btnGenerate, btnCancel);
            buttonBox.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
            
            TextArea previewArea = new TextArea();
            previewArea.setPrefRowCount(10);
            previewArea.setEditable(false);
            previewArea.setPromptText("Report preview will appear here...");
            
            reportOptions.getChildren().addAll(
                new Label("Report Type:"),
                cmbReportType,
                new Label("Date Range:"),
                dateRangeBox,
                new Label("Output Format:"),
                cmbFormat,
                chkIncludeCharts,
                chkDetailedLogs,
                new Separator(),
                new Label("Preview:"),
                previewArea
            );
            
            cmbReportType.setOnAction(e -> updateReportPreview(previewArea, cmbReportType.getValue()));
            
            btnGenerate.setOnAction(e -> {
                String reportType = cmbReportType.getValue();
                String format = cmbFormat.getValue();
                boolean includeCharts = chkIncludeCharts.isSelected();
                
                boolean success = generateReport(reportType, dpStartDate.getValue(), 
                                               dpEndDate.getValue(), format, includeCharts);
                
                if (success) {
                    showAlert("Success", "Report generated successfully!");
                    reportStage.close();
                } else {
                    showAlert("Error", "Failed to generate report.");
                }
            });
            
            btnCancel.setOnAction(e -> reportStage.close());
            
            root.getChildren().addAll(
                titleLabel,
                new Separator(),
                reportOptions,
                new Separator(),
                buttonBox
            );
            
            Scene scene = new Scene(root, 500, 600);
            reportStage.setScene(scene);
            reportStage.showAndWait();
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to open report dialog: " + e.getMessage());
        }
    }

    private void updateReportPreview(TextArea previewArea, String reportType) {
        String preview = "";
        
        switch (reportType) {
            case "📋 User Activity Report":
                preview = "User Activity Report\n" +
                         "--------------------\n" +
                         "• Login/Logout timestamps\n" +
                         "• Session duration\n" +
                         "• Exam attempts\n" +
                         "• System usage patterns\n" +
                         "• Department-wise activity";
                break;
            case "📝 Exam Performance Report":
                preview = "Exam Performance Report\n" +
                         "-----------------------\n" +
                         "• Average scores per exam\n" +
                         "• Pass/Fail rates\n" +
                         "• Department performance\n" +
                         "• Time taken analysis\n" +
                         "• Question difficulty analysis";
                break;
            case "📊 System Statistics Report":
                preview = "System Statistics Report\n" +
                         "-----------------------\n" +
                         "• Total users\n" +
                         "• Active exams\n" +
                         "• System uptime\n" +
                         "• Storage usage\n" +
                         "• Performance metrics";
                break;
            case "👥 Department-wise Report":
                preview = "Department-wise Report\n" +
                         "----------------------\n" +
                         "• Student count per dept\n" +
                         "• Performance by dept\n" +
                         "• Instructor distribution\n" +
                         "• Exam participation\n" +
                         "• Success rates";
                break;
        }
        
        previewArea.setText(preview);
    }

    private boolean generateReport(String reportType, java.time.LocalDate startDate, 
            java.time.LocalDate endDate, String format, boolean includeCharts) {
    		try {
			Connection conn = DatabaseConnection.getConnection();
			StringBuilder reportContent = new StringBuilder();
			
			switch (reportType) {
				case "📋 User Activity Report":
					reportContent = generateUserActivityReport(conn, startDate, endDate);
					break;
				case "📝 Exam Performance Report":
				     reportContent = generateSimpleExamReport(conn, startDate, endDate);
					 break;
				case "📊 System Statistics Report":
					reportContent = generateSimpleSystemReport(conn);
					break;
				case "👥 Department-wise Report":
					reportContent = generateSimpleDepartmentReport(conn, startDate, endDate);
					break;
				default:
					reportContent = new StringBuilder("Report type not implemented yet.");
			}
			
			return saveReport(reportContent.toString(), reportType, format, includeCharts);
		
		} catch (Exception e) {
			e.printStackTrace();
			showAlert("Error", "Failed to generate report: " + e.getMessage());
			return false;
		}
    }
   private StringBuilder generateSimpleExamReport(Connection conn, java.time.LocalDate startDate, 
			                           java.time.LocalDate endDate) throws SQLException {
			StringBuilder report = new StringBuilder();
			report.append("EXAM PERFORMANCE REPORT (Simplified)\n");
			report.append("====================================\n");
			report.append("Period: ").append(startDate).append(" to ").append(endDate).append("\n\n");
			
			String sql = """
				SELECT 
				e.exam_title,
				COUNT(r.result_id) as attempts,
				COALESCE(AVG(r.percentage), 0) as avg_score,
				SUM(CASE WHEN r.status = 'Pass' THEN 1 ELSE 0 END) as passed
				FROM exams e
				LEFT JOIN results r ON e.exam_id = r.exam_id 
				AND DATE(r.end_time) BETWEEN ? AND ?
				WHERE e.is_published = true
				GROUP BY e.exam_id, e.exam_title
				ORDER BY avg_score DESC
				""";
			
			PreparedStatement pstmt = conn.prepareStatement(sql);
			pstmt.setDate(1, java.sql.Date.valueOf(startDate));
			pstmt.setDate(2, java.sql.Date.valueOf(endDate));
			
			ResultSet rs = pstmt.executeQuery();
			
			report.append(String.format("%-30s %-10s %-12s %-10s\n", "Exam Title", "Attempts", "Avg Score", "Passed"));
			report.append(String.format("%-30s %-10s %-12s %-10s\n", "----------", "--------", "---------", "------"));
			
			while (rs.next()) {
				String title = rs.getString("exam_title");
				if (title.length() > 28) title = title.substring(0, 25) + "...";
				
				report.append(String.format("%-30s %-10d %-12.1f %-10d\n",
						title, rs.getInt("attempts"), rs.getDouble("avg_score"), rs.getInt("passed")));
			}
			
			return report;
		}

    private StringBuilder generateSimpleSystemReport(Connection conn) throws SQLException {
		StringBuilder report = new StringBuilder();
		report.append("SYSTEM STATISTICS REPORT (Simplified)\n");
		report.append("=====================================\n");
		report.append("Generated: ").append(java.time.LocalDateTime.now()).append("\n\n");
		
		String[] tables = {"users", "exams", "questions", "results"};
		for (String table : tables) {
			String sql = "SELECT COUNT(*) as cnt FROM " + table;
			Statement stmt = conn.createStatement();
			ResultSet rs = stmt.executeQuery(sql);
			if (rs.next()) {
				report.append(table).append(": ").append(rs.getInt("cnt")).append("\n");
			}
			stmt.close();
		}
	
		return report;
	}

	private StringBuilder generateSimpleDepartmentReport(Connection conn, java.time.LocalDate startDate, 
	                                 java.time.LocalDate endDate) throws SQLException {
		StringBuilder report = new StringBuilder();
		report.append("DEPARTMENT REPORT (Simplified)\n");
		report.append("==============================\n");
		report.append("Period: ").append(startDate).append(" to ").append(endDate).append("\n\n");
		
		String sql = """
			SELECT 
			COALESCE(u.department, 'Undefined') as department,
			COUNT(DISTINCT u.user_id) as users,
			COUNT(r.result_id) as attempts,
			COALESCE(AVG(r.percentage), 0) as avg_score
			FROM users u
			LEFT JOIN results r ON u.user_id = r.student_id 
			AND DATE(r.end_time) BETWEEN ? AND ?
			WHERE u.is_active = true
			GROUP BY u.department
			ORDER BY avg_score DESC
			""";
		
		PreparedStatement pstmt = conn.prepareStatement(sql);
		pstmt.setDate(1, java.sql.Date.valueOf(startDate));
		pstmt.setDate(2, java.sql.Date.valueOf(endDate));
		
		ResultSet rs = pstmt.executeQuery();
		
		report.append(String.format("%-15s %-10s %-10s %-12s\n", "Department", "Users", "Attempts", "Avg Score"));
		report.append(String.format("%-15s %-10s %-10s %-12s\n", "----------", "-----", "--------", "---------"));
		
		while (rs.next()) {
			report.append(String.format("%-15s %-10d %-10d %-12.1f\n",
				rs.getString("department"), rs.getInt("users"), 
				rs.getInt("attempts"), rs.getDouble("avg_score")));
			}
		
			return report;
		}

    private StringBuilder generateUserActivityReport(Connection conn, java.time.LocalDate startDate, 
                                                  java.time.LocalDate endDate) throws SQLException {
        StringBuilder report = new StringBuilder();
        report.append("USER ACTIVITY REPORT\n");
        report.append("====================\n");
        report.append("Period: ").append(startDate).append(" to ").append(endDate).append("\n\n");
        
        String sql = """
            SELECT u.user_id, u.username, u.user_type, u.department,
                   COUNT(DISTINCT s.session_id) as login_count,
                   AVG(TIMESTAMPDIFF(SECOND, s.login_time, COALESCE(s.logout_time, NOW()))) as avg_session_seconds,
                   COUNT(r.result_id) as exam_attempts,
                   SUM(CASE WHEN r.status = 'Pass' THEN 1 ELSE 0 END) as passed_exams
            FROM users u
            LEFT JOIN user_sessions s ON u.user_id = s.user_id 
                AND DATE(s.login_time) BETWEEN ? AND ?
            LEFT JOIN results r ON u.user_id = r.student_id 
                AND DATE(r.end_time) BETWEEN ? AND ?
            WHERE u.is_active = true
            GROUP BY u.user_id, u.username, u.user_type, u.department
            ORDER BY u.user_type, u.department
            """;
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setDate(1, java.sql.Date.valueOf(startDate));
        pstmt.setDate(2, java.sql.Date.valueOf(endDate));
        pstmt.setDate(3, java.sql.Date.valueOf(startDate));
        pstmt.setDate(4, java.sql.Date.valueOf(endDate));
        
        ResultSet rs = pstmt.executeQuery();
        
        report.append(String.format("%-10s %-15s %-12s %-10s %-12s %-15s %-15s %-12s\n",
            "User ID", "Username", "User Type", "Department", "Logins", "Avg Session", "Exam Attempts", "Passed"));
        report.append(String.format("%-10s %-15s %-12s %-10s %-12s %-15s %-15s %-12s\n",
            "--------", "--------", "---------", "---------", "------", "----------", "------------", "------"));
        
        int totalLogins = 0, totalAttempts = 0, totalPassed = 0;
        
        while (rs.next()) {
            int userId = rs.getInt("user_id");
            String username = rs.getString("username");
            String userType = rs.getString("user_type");
            String department = rs.getString("department");
            int loginCount = rs.getInt("login_count");
            double avgSession = rs.getDouble("avg_session_seconds") / 60; // Convert to minutes
            int examAttempts = rs.getInt("exam_attempts");
            int passedExams = rs.getInt("passed_exams");
            
            report.append(String.format("%-10d %-15s %-12s %-10s %-12d %-15.1f %-15d %-12d\n",
                userId, username, userType, department, loginCount, avgSession, examAttempts, passedExams));
            
            totalLogins += loginCount;
            totalAttempts += examAttempts;
            totalPassed += passedExams;
        }
        
        report.append("\nSUMMARY:\n");
        report.append("Total Logins: ").append(totalLogins).append("\n");
        report.append("Total Exam Attempts: ").append(totalAttempts).append("\n");
        report.append("Total Passed Exams: ").append(totalPassed).append("\n");
        report.append("Overall Pass Rate: ").append(totalAttempts > 0 ? 
            String.format("%.1f%%", (double) totalPassed / totalAttempts * 100) : "0%").append("\n");
        
        return report;
    }

    private StringBuilder generateExamPerformanceReport(Connection conn, java.time.LocalDate startDate, 
                                                      java.time.LocalDate endDate) throws SQLException {
        StringBuilder report = new StringBuilder();
        report.append("EXAM PERFORMANCE REPORT\n");
        report.append("=======================\n");
        report.append("Period: ").append(startDate).append(" to ").append(endDate).append("\n\n");
        
        String sql = """
            SELECT 
                e.exam_id,
                e.exam_title,
                e.department,
                CONCAT(u.first_name, ' ', u.last_name) as instructor,
                COUNT(r.result_id) as attempts,
                COALESCE(AVG(r.percentage), 0) as avg_score,
                COALESCE(MAX(r.percentage), 0) as highest_score,
                COALESCE(MIN(r.percentage), 0) as lowest_score,
                SUM(CASE WHEN r.status = 'Pass' THEN 1 ELSE 0 END) as passed,
                SUM(CASE WHEN r.status = 'Fail' THEN 1 ELSE 0 END) as failed,
                AVG(r.time_taken_seconds) as avg_time_seconds
            FROM exams e
            LEFT JOIN results r ON e.exam_id = r.exam_id 
                AND DATE(r.end_time) BETWEEN ? AND ?
            LEFT JOIN users u ON e.instructor_id = u.user_id
            WHERE e.is_published = true
            GROUP BY e.exam_id, e.exam_title, e.department, u.first_name, u.last_name
            ORDER BY avg_score DESC
            """;
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setDate(1, java.sql.Date.valueOf(startDate));
        pstmt.setDate(2, java.sql.Date.valueOf(endDate));
        
        ResultSet rs = pstmt.executeQuery();
        
        report.append(String.format("%-8s %-30s %-10s %-20s %-8s %-10s %-12s %-12s %-8s %-8s %-12s\n",
            "Exam ID", "Title", "Dept", "Instructor", "Attempts", "Avg Score", "Highest", "Lowest", "Passed", "Failed", "Avg Time"));
        report.append(String.format("%-8s %-30s %-10s %-20s %-8s %-10s %-12s %-12s %-8s %-8s %-12s\n",
            "-------", "-----", "----", "----------", "--------", "---------", "-------", "------", "------", "------", "--------"));
        
        int totalAttempts = 0, totalPassed = 0, totalFailed = 0;
        double totalAvgScore = 0;
        int examCount = 0;
        
        while (rs.next()) {
            int examId = rs.getInt("exam_id");
            String title = rs.getString("exam_title");
            String dept = rs.getString("department");
            String instructor = rs.getString("instructor");
            int attempts = rs.getInt("attempts");
            double avgScore = rs.getDouble("avg_score");
            double highest = rs.getDouble("highest_score");
            double lowest = rs.getDouble("lowest_score");
            int passed = rs.getInt("passed");
            int failed = rs.getInt("failed");
            long avgTimeSeconds = rs.getLong("avg_time_seconds");
            
            String avgTime = formatDuration(avgTimeSeconds);
            
            if (title.length() > 28) title = title.substring(0, 25) + "...";
            if (instructor != null && instructor.length() > 18) instructor = instructor.substring(0, 15) + "...";
            
            report.append(String.format("%-8d %-30s %-10s %-20s %-8d %-10.1f %-12.1f %-12.1f %-8d %-8d %-12s\n",
                examId, title, dept != null ? dept : "General", 
                instructor != null ? instructor : "Unknown", attempts, avgScore, 
                highest, lowest, passed, failed, avgTime));
            
            totalAttempts += attempts;
            totalPassed += passed;
            totalFailed += failed;
            totalAvgScore += avgScore;
            examCount++;
        }
        
        report.append("\nSUMMARY STATISTICS:\n");
        report.append("===================\n");
        report.append("Total Exams with Attempts: ").append(examCount).append("\n");
        report.append("Total Exam Attempts: ").append(totalAttempts).append("\n");
        report.append("Total Passed: ").append(totalPassed).append(" (").append(totalAttempts > 0 ? 
            String.format("%.1f%%", (double) totalPassed / totalAttempts * 100) : "0%").append(")\n");
        report.append("Total Failed: ").append(totalFailed).append(" (").append(totalAttempts > 0 ? 
            String.format("%.1f%%", (double) totalFailed / totalAttempts * 100) : "0%").append(")\n");
        report.append("Overall Average Score: ").append(examCount > 0 ? 
            String.format("%.1f%%", totalAvgScore / examCount) : "0%").append("\n");
        
        report.append("\nPERFORMANCE ANALYSIS:\n");
        report.append("====================\n");
        
        if (examCount > 0) {
            String topExamsSql = """
                SELECT exam_title, AVG(percentage) as avg_score
                FROM results r
                JOIN exams e ON r.exam_id = e.exam_id
                WHERE DATE(r.end_time) BETWEEN ? AND ?
                GROUP BY e.exam_id, e.exam_title
                ORDER BY avg_score DESC
                LIMIT 5
                """;
            
            PreparedStatement topStmt = conn.prepareStatement(topExamsSql);
            topStmt.setDate(1, java.sql.Date.valueOf(startDate));
            topStmt.setDate(2, java.sql.Date.valueOf(endDate));
            ResultSet topRs = topStmt.executeQuery();
            
            report.append("Top 5 Performing Exams:\n");
            int rank = 1;
            while (topRs.next()) {
                report.append(rank++).append(". ").append(topRs.getString("exam_title"))
                      .append(" - ").append(String.format("%.1f%%", topRs.getDouble("avg_score"))).append("\n");
            }
            
            String weakExamsSql = """
                SELECT exam_title, AVG(percentage) as avg_score
                FROM results r
                JOIN exams e ON r.exam_id = e.exam_id
                WHERE DATE(r.end_time) BETWEEN ? AND ?
                GROUP BY e.exam_id, e.exam_title
                HAVING COUNT(*) >= 5  -- Only include exams with at least 5 attempts
                ORDER BY avg_score ASC
                LIMIT 5
                """;
            
            PreparedStatement weakStmt = conn.prepareStatement(weakExamsSql);
            weakStmt.setDate(1, java.sql.Date.valueOf(startDate));
            weakStmt.setDate(2, java.sql.Date.valueOf(endDate));
            ResultSet weakRs = weakStmt.executeQuery();
            
            report.append("\nExams Needing Improvement (5+ attempts):\n");
            rank = 1;
            while (weakRs.next()) {
                report.append(rank++).append(". ").append(weakRs.getString("exam_title"))
                      .append(" - ").append(String.format("%.1f%%", weakRs.getDouble("avg_score"))).append("\n");
            }
            
            String deptSql = """
                SELECT 
                    u.department,
                    COUNT(DISTINCT r.student_id) as student_count,
                    AVG(r.percentage) as avg_score,
                    SUM(CASE WHEN r.status = 'Pass' THEN 1 ELSE 0 END) * 100.0 / COUNT(*) as pass_rate
                FROM results r
                JOIN users u ON r.student_id = u.user_id
                WHERE DATE(r.end_time) BETWEEN ? AND ?
                AND u.department IS NOT NULL
                GROUP BY u.department
                ORDER BY avg_score DESC
                """;
            
            PreparedStatement deptStmt = conn.prepareStatement(deptSql);
            deptStmt.setDate(1, java.sql.Date.valueOf(startDate));
            deptStmt.setDate(2, java.sql.Date.valueOf(endDate));
            ResultSet deptRs = deptStmt.executeQuery();
            
            report.append("\nDepartment Performance:\n");
            report.append(String.format("%-12s %-15s %-12s %-12s\n", "Department", "Students", "Avg Score", "Pass Rate"));
            report.append(String.format("%-12s %-15s %-12s %-12s\n", "----------", "--------", "---------", "---------"));
            
            while (deptRs.next()) {
                report.append(String.format("%-12s %-15d %-12.1f %-12.1f\n",
                    deptRs.getString("department"),
                    deptRs.getInt("student_count"),
                    deptRs.getDouble("avg_score"),
                    deptRs.getDouble("pass_rate")));
            }
            
            report.append("\nRECOMMENDATIONS:\n");
            report.append("================\n");
            
            if (totalPassed > 0 && totalFailed > 0) {
                double failRate = (double) totalFailed / totalAttempts * 100;
                if (failRate > 30) {
                    report.append("⚠️  High failure rate detected (").append(String.format("%.1f%%", failRate))
                          .append("). Consider:\n");
                    report.append("   • Reviewing exam difficulty\n");
                    report.append("   • Providing study materials\n");
                    report.append("   • Offering practice tests\n");
                }
            }
            
            if (examCount > 0 && totalAvgScore / examCount < 60) {
                report.append("⚠️  Low average score detected (").append(String.format("%.1f%%", totalAvgScore / examCount))
                      .append("). Consider:\n");
                report.append("   • Instructor training on effective teaching methods\n");
                report.append("   • Student support programs\n");
                report.append("   • Curriculum review\n");
            }
        }
        
        return report;
    }

    private StringBuilder generateSystemStatisticsReport(Connection conn) throws SQLException {
        StringBuilder report = new StringBuilder();
        report.append("SYSTEM STATISTICS REPORT\n");
        report.append("========================\n");
        report.append("Generated: ").append(java.time.LocalDateTime.now().format(
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n\n");
        report.append("USER STATISTICS:\n");
        report.append("===============\n");
        
        String userSql = """
            SELECT 
                COUNT(*) as total_users,
                SUM(CASE WHEN is_active = true THEN 1 ELSE 0 END) as active_users,
                SUM(CASE WHEN user_type = 'student' THEN 1 ELSE 0 END) as students,
                SUM(CASE WHEN user_type = 'instructor' THEN 1 ELSE 0 END) as instructors,
                SUM(CASE WHEN user_type = 'admin' THEN 1 ELSE 0 END) as admins,
                COUNT(DISTINCT department) as departments
            FROM users
            """;
        
        PreparedStatement userStmt = conn.prepareStatement(userSql);
        ResultSet userRs = userStmt.executeQuery();
        
        if (userRs.next()) {
            report.append("Total Users: ").append(userRs.getInt("total_users")).append("\n");
            report.append("Active Users: ").append(userRs.getInt("active_users")).append("\n");
            report.append("Students: ").append(userRs.getInt("students")).append("\n");
            report.append("Instructors: ").append(userRs.getInt("instructors")).append("\n");
            report.append("Admins: ").append(userRs.getInt("admins")).append("\n");
            report.append("Departments: ").append(userRs.getInt("departments")).append("\n");
        }
        
        report.append("\nEXAM STATISTICS:\n");
        report.append("================\n");
        
        String examSql = """
            SELECT 
                COUNT(*) as total_exams,
                SUM(CASE WHEN is_published = true THEN 1 ELSE 0 END) as published_exams,
                SUM(CASE WHEN is_published = false THEN 1 ELSE 0 END) as draft_exams,
                SUM(CASE WHEN end_date > NOW() AND start_date <= NOW() AND is_published = true THEN 1 ELSE 0 END) as active_exams,
                SUM(CASE WHEN start_date > NOW() AND is_published = true THEN 1 ELSE 0 END) as upcoming_exams,
                SUM(CASE WHEN end_date < NOW() AND is_published = true THEN 1 ELSE 0 END) as completed_exams
            FROM exams
            """;
        
        PreparedStatement examStmt = conn.prepareStatement(examSql);
        ResultSet examRs = examStmt.executeQuery();
        
        if (examRs.next()) {
            report.append("Total Exams: ").append(examRs.getInt("total_exams")).append("\n");
            report.append("Published Exams: ").append(examRs.getInt("published_exams")).append("\n");
            report.append("Draft Exams: ").append(examRs.getInt("draft_exams")).append("\n");
            report.append("Active Exams: ").append(examRs.getInt("active_exams")).append("\n");
            report.append("Upcoming Exams: ").append(examRs.getInt("upcoming_exams")).append("\n");
            report.append("Completed Exams: ").append(examRs.getInt("completed_exams")).append("\n");
        }
        
        report.append("\nQUESTION STATISTICS:\n");
        report.append("===================\n");
        
        String questionSql = """
            SELECT 
                COUNT(*) as total_questions,
                COUNT(DISTINCT exam_id) as exams_with_questions,
                AVG(marks) as avg_marks_per_question
            FROM questions
            """;
        
        PreparedStatement questionStmt = conn.prepareStatement(questionSql);
        ResultSet questionRs = questionStmt.executeQuery();
        
        if (questionRs.next()) {
            report.append("Total Questions: ").append(questionRs.getInt("total_questions")).append("\n");
            report.append("Exams with Questions: ").append(questionRs.getInt("exams_with_questions")).append("\n");
            report.append("Average Marks per Question: ").append(String.format("%.1f", questionRs.getDouble("avg_marks_per_question"))).append("\n");
        }
        
        report.append("\nRESULT STATISTICS:\n");
        report.append("==================\n");
        
        String resultSql = """
            SELECT 
                COUNT(*) as total_results,
                SUM(CASE WHEN status = 'Pass' THEN 1 ELSE 0 END) as passed_results,
                SUM(CASE WHEN status = 'Fail' THEN 1 ELSE 0 END) as failed_results,
                AVG(percentage) as avg_percentage,
                AVG(time_taken_seconds) as avg_time_seconds,
                COUNT(DISTINCT student_id) as unique_students,
                COUNT(DISTINCT exam_id) as unique_exams
            FROM results
            WHERE status IN ('Pass', 'Fail')
            """;
        
        PreparedStatement resultStmt = conn.prepareStatement(resultSql);
        ResultSet resultRs = resultStmt.executeQuery();
        
        if (resultRs.next()) {
            int totalResults = resultRs.getInt("total_results");
            int passed = resultRs.getInt("passed_results");
            int failed = resultRs.getInt("failed_results");
            
            report.append("Total Results: ").append(totalResults).append("\n");
            report.append("Passed: ").append(passed).append(" (").append(totalResults > 0 ? 
                String.format("%.1f%%", (double) passed / totalResults * 100) : "0%").append(")\n");
            report.append("Failed: ").append(failed).append(" (").append(totalResults > 0 ? 
                String.format("%.1f%%", (double) failed / totalResults * 100) : "0%").append(")\n");
            report.append("Average Score: ").append(String.format("%.1f%%", resultRs.getDouble("avg_percentage"))).append("\n");
            report.append("Average Time Taken: ").append(formatDuration(resultRs.getLong("avg_time_seconds"))).append("\n");
            report.append("Unique Students: ").append(resultRs.getInt("unique_students")).append("\n");
            report.append("Unique Exams Attempted: ").append(resultRs.getInt("unique_exams")).append("\n");
        }
        
        report.append("\nSYSTEM USAGE STATISTICS:\n");
        report.append("========================\n");
        
        String usageSql = """
            SELECT 
                COUNT(*) as total_sessions,
                AVG(TIMESTAMPDIFF(SECOND, login_time, COALESCE(logout_time, NOW()))) as avg_session_seconds,
                COUNT(DISTINCT user_id) as active_users_30d,
                MIN(login_time) as first_login,
                MAX(login_time) as last_login
            FROM user_sessions
            WHERE login_time >= DATE_SUB(NOW(), INTERVAL 30 DAY)
            """;
        
        PreparedStatement usageStmt = conn.prepareStatement(usageSql);
        ResultSet usageRs = usageStmt.executeQuery();
        
        if (usageRs.next()) {
            long avgSessionSeconds = usageRs.getLong("avg_session_seconds");
            report.append("Total Sessions (30 days): ").append(usageRs.getInt("total_sessions")).append("\n");
            report.append("Average Session Duration: ").append(formatDuration(avgSessionSeconds)).append("\n");
            report.append("Active Users (30 days): ").append(usageRs.getInt("active_users_30d")).append("\n");
            report.append("First Login (30 days): ").append(usageRs.getTimestamp("first_login")).append("\n");
            report.append("Last Login: ").append(usageRs.getTimestamp("last_login")).append("\n");
            
            if (usageRs.getInt("total_sessions") > 0) {
                double dailyAvg = usageRs.getInt("total_sessions") / 30.0;
                report.append("Daily Average Sessions: ").append(String.format("%.1f", dailyAvg)).append("\n");
            }
        }
        
        report.append("\nDATABASE STATISTICS:\n");
        report.append("===================\n");
        
        try {
            String[] tables = {"users", "exams", "questions", "results", "user_sessions"};
            report.append(String.format("%-20s %-15s\n", "Table", "Row Count"));
            report.append(String.format("%-20s %-15s\n", "-----", "---------"));
            
            for (String table : tables) {
                String countSql = "SELECT COUNT(*) as cnt FROM " + table;
                Statement countStmt = conn.createStatement();
                ResultSet countRs = countStmt.executeQuery(countSql);
                if (countRs.next()) {
                    report.append(String.format("%-20s %-15d\n", table, countRs.getInt("cnt")));
                }
                countStmt.close();
            }
        } catch (SQLException e) {
            report.append("Unable to retrieve table statistics: ").append(e.getMessage()).append("\n");
        }
        report.append("\nSYSTEM HEALTH ASSESSMENT:\n");
        report.append("=========================\n");
        
        List<String> assessments = new ArrayList<>();
        
        String noQuestionsSql = """
            SELECT COUNT(*) as cnt FROM exams e 
            WHERE e.is_published = true 
            AND NOT EXISTS (SELECT 1 FROM questions q WHERE q.exam_id = e.exam_id)
            """;
        
        Statement noQuestionsStmt = conn.createStatement();
        ResultSet noQuestionsRs = noQuestionsStmt.executeQuery(noQuestionsSql);
        if (noQuestionsRs.next() && noQuestionsRs.getInt("cnt") > 0) {
            assessments.add("⚠️  " + noQuestionsRs.getInt("cnt") + " published exam(s) have no questions");
        }
        
        String inactiveInstructorsSql = """
            SELECT COUNT(*) as cnt FROM users u 
            WHERE u.user_type = 'instructor' 
            AND u.is_active = true
            AND NOT EXISTS (SELECT 1 FROM exams e WHERE e.instructor_id = u.user_id)
            """;
        
        Statement inactiveStmt = conn.createStatement();
        ResultSet inactiveRs = inactiveStmt.executeQuery(inactiveInstructorsSql);
        if (inactiveRs.next() && inactiveRs.getInt("cnt") > 0) {
            assessments.add("ℹ️  " + inactiveRs.getInt("cnt") + " active instructor(s) have not created any exams");
        }
        
        String inactiveStudentsSql = """
            SELECT COUNT(*) as cnt FROM users u 
            WHERE u.user_type = 'student' 
            AND u.is_active = true
            AND NOT EXISTS (SELECT 1 FROM results r WHERE r.student_id = u.user_id)
            """;
        
        Statement studentStmt = conn.createStatement();
        ResultSet studentRs = studentStmt.executeQuery(inactiveStudentsSql);
        if (studentRs.next() && studentRs.getInt("cnt") > 0) {
            assessments.add("ℹ️  " + studentRs.getInt("cnt") + " active student(s) have not taken any exams");
        }
        
        if (assessments.isEmpty()) {
            report.append("✅ System health is good. All checks passed.\n");
        } else {
            for (String assessment : assessments) {
                report.append(assessment).append("\n");
            }
        }
        
        report.append("\nRECOMMENDATIONS:\n");
        report.append("================\n");
        
        if (resultRs != null && resultRs.getInt("total_results") > 0) {
            double passRate = (double) resultRs.getInt("passed_results") / resultRs.getInt("total_results") * 100;
            if (passRate < 70) {
                report.append("1. Consider reviewing exam difficulty as pass rate is below 70%\n");
            }
        }
        
        if (examRs != null && examRs.getInt("active_exams") == 0) {
            report.append("2. No active exams. Consider scheduling new exams or extending existing ones\n");
        }
        
        if (userRs != null && userRs.getInt("active_users") < 10) {
            report.append("3. Low active user count. Consider promotional activities or user onboarding\n");
        }
        
        report.append("\nEND OF REPORT\n");
        report.append("=============\n");
        
        return report;
    }

    private StringBuilder generateDepartmentReport(Connection conn, java.time.LocalDate startDate, 
                                                 java.time.LocalDate endDate) throws SQLException {
        StringBuilder report = new StringBuilder();
        report.append("DEPARTMENT-WISE PERFORMANCE REPORT\n");
        report.append("==================================\n");
        report.append("Period: ").append(startDate).append(" to ").append(endDate).append("\n\n");
         String deptSql = """
            SELECT 
                COALESCE(u.department, 'Undefined') as department,
                COUNT(DISTINCT u.user_id) as total_users,
                SUM(CASE WHEN u.user_type = 'student' THEN 1 ELSE 0 END) as students,
                SUM(CASE WHEN u.user_type = 'instructor' THEN 1 ELSE 0 END) as instructors,
                COUNT(DISTINCT CASE WHEN u.user_type = 'instructor' THEN e.exam_id END) as exams_created,
                COUNT(DISTINCT r.result_id) as exam_attempts,
                COALESCE(AVG(r.percentage), 0) as avg_score,
                SUM(CASE WHEN r.status = 'Pass' THEN 1 ELSE 0 END) as passed_exams,
                SUM(CASE WHEN r.status = 'Fail' THEN 1 ELSE 0 END) as failed_exams,
                AVG(r.time_taken_seconds) as avg_time_seconds
            FROM users u
            LEFT JOIN exams e ON u.user_id = e.instructor_id
            LEFT JOIN results r ON u.user_id = r.student_id 
                AND DATE(r.end_time) BETWEEN ? AND ?
            WHERE u.is_active = true
            GROUP BY u.department
            ORDER BY avg_score DESC
            """;
        
        PreparedStatement deptStmt = conn.prepareStatement(deptSql);
        deptStmt.setDate(1, java.sql.Date.valueOf(startDate));
        deptStmt.setDate(2, java.sql.Date.valueOf(endDate));
        
        ResultSet deptRs = deptStmt.executeQuery();
        
        report.append(String.format("%-12s %-10s %-10s %-12s %-15s %-15s %-12s %-10s %-10s %-12s\n",
            "Department", "Users", "Students", "Instructors", "Exams Created", "Exam Attempts", 
            "Avg Score", "Passed", "Failed", "Avg Time"));
        report.append(String.format("%-12s %-10s %-10s %-12s %-15s %-15s %-12s %-10s %-10s %-12s\n",
            "----------", "-----", "--------", "----------", "------------", "------------", 
            "---------", "------", "------", "--------"));
        
        int totalUsers = 0, totalStudents = 0, totalInstructors = 0;
        int totalExamsCreated = 0, totalAttempts = 0;
        double totalAvgScore = 0;
        int deptCount = 0;
        
        while (deptRs.next()) {
            String dept = deptRs.getString("department");
            int users = deptRs.getInt("total_users");
            int students = deptRs.getInt("students");
            int instructors = deptRs.getInt("instructors");
            int examsCreated = deptRs.getInt("exams_created");
            int attempts = deptRs.getInt("exam_attempts");
            double avgScore = deptRs.getDouble("avg_score");
            int passed = deptRs.getInt("passed_exams");
            int failed = deptRs.getInt("failed_exams");
            long avgTimeSeconds = deptRs.getLong("avg_time_seconds");
            
            String avgTime = formatDuration(avgTimeSeconds);
            
            report.append(String.format("%-12s %-10d %-10d %-12d %-15d %-15d %-12.1f %-10d %-10d %-12s\n",
                dept, users, students, instructors, examsCreated, attempts, 
                avgScore, passed, failed, avgTime));
            
            totalUsers += users;
            totalStudents += students;
            totalInstructors += instructors;
            totalExamsCreated += examsCreated;
            totalAttempts += attempts;
            totalAvgScore += avgScore;
            deptCount++;
        }
        
        report.append("\nSUMMARY:\n");
        report.append("=======\n");
        report.append("Total Departments: ").append(deptCount).append("\n");
        report.append("Total Active Users: ").append(totalUsers).append("\n");
        report.append("Total Students: ").append(totalStudents).append("\n");
        report.append("Total Instructors: ").append(totalInstructors).append("\n");
        report.append("Total Exams Created: ").append(totalExamsCreated).append("\n");
        report.append("Total Exam Attempts: ").append(totalAttempts).append("\n");
        report.append("Overall Average Score: ").append(deptCount > 0 ? 
            String.format("%.1f%%", totalAvgScore / deptCount) : "0%").append("\n");
        
        report.append("\nDEPARTMENT RANKING:\n");
        report.append("==================\n");
        
        String rankingSql = """
            SELECT 
                COALESCE(u.department, 'Undefined') as department,
                AVG(r.percentage) as avg_score,
                COUNT(r.result_id) as attempts,
                RANK() OVER (ORDER BY AVG(r.percentage) DESC) as rank
            FROM users u
            LEFT JOIN results r ON u.user_id = r.student_id 
                AND DATE(r.end_time) BETWEEN ? AND ?
            WHERE u.is_active = true AND u.user_type = 'student'
            GROUP BY u.department
            HAVING COUNT(r.result_id) >= 5
            ORDER BY avg_score DESC
            """;
        
        PreparedStatement rankingStmt = conn.prepareStatement(rankingSql);
        rankingStmt.setDate(1, java.sql.Date.valueOf(startDate));
        rankingStmt.setDate(2, java.sql.Date.valueOf(endDate));
        
        ResultSet rankingRs = rankingStmt.executeQuery();
        
        int rank = 1;
        while (rankingRs.next()) {
            report.append(rank++).append(". ").append(rankingRs.getString("department"))
                  .append(" - ").append(String.format("%.1f%%", rankingRs.getDouble("avg_score")))
                  .append(" (").append(rankingRs.getInt("attempts")).append(" attempts)\n");
        }
        
        report.append("\nTOP PERFORMING STUDENTS BY DEPARTMENT:\n");
        report.append("======================================\n");
        
        String topStudentsSql = """
            SELECT 
                u.department,
                CONCAT(u.first_name, ' ', u.last_name) as student_name,
                AVG(r.percentage) as avg_score,
                COUNT(r.result_id) as exams_taken
            FROM users u
            JOIN results r ON u.user_id = r.student_id 
                AND DATE(r.end_time) BETWEEN ? AND ?
            WHERE u.user_type = 'student' 
                AND u.department IS NOT NULL
                AND r.status IN ('Pass', 'Fail')
            GROUP BY u.user_id, u.department, u.first_name, u.last_name
            HAVING COUNT(r.result_id) >= 3
            ORDER BY u.department, avg_score DESC
            """;
        
        PreparedStatement topStudentsStmt = conn.prepareStatement(topStudentsSql);
        topStudentsStmt.setDate(1, java.sql.Date.valueOf(startDate));
        topStudentsStmt.setDate(2, java.sql.Date.valueOf(endDate));
        
        ResultSet topStudentsRs = topStudentsStmt.executeQuery();
        
        String currentDept = null;
        int studentCount = 0;
        
        while (topStudentsRs.next()) {
            String dept = topStudentsRs.getString("department");
            if (!dept.equals(currentDept)) {
                if (currentDept != null) {
                    report.append("\n");
                }
                currentDept = dept;
                studentCount = 0;
                report.append(dept).append(" Department:\n");
            }
            
            if (studentCount < 3) {
                report.append("  • ").append(topStudentsRs.getString("student_name"))
                      .append(" - ").append(String.format("%.1f%%", topStudentsRs.getDouble("avg_score")))
                      .append(" (").append(topStudentsRs.getInt("exams_taken")).append(" exams)\n");
                studentCount++;
            }
        }
        
        report.append("\nDEPARTMENT COMPARISON:\n");
        report.append("=====================\n");
        
        String comparisonSql = """
            SELECT 
                department,
                COUNT(DISTINCT CASE WHEN user_type = 'student' THEN user_id END) as student_count,
                COUNT(DISTINCT CASE WHEN user_type = 'instructor' THEN user_id END) as instructor_count,
                COUNT(DISTINCT exam_id) as exam_count,
                student_count * 1.0 / NULLIF(instructor_count, 0) as student_instructor_ratio
            FROM (
                SELECT u.department, u.user_id, u.user_type, e.exam_id
                FROM users u
                LEFT JOIN exams e ON u.user_id = e.instructor_id
                WHERE u.is_active = true
            ) as dept_data
            WHERE department IS NOT NULL
            GROUP BY department
            ORDER BY student_count DESC
            """;
        
        PreparedStatement comparisonStmt = conn.prepareStatement(comparisonSql);
        ResultSet comparisonRs = comparisonStmt.executeQuery();
        
        report.append(String.format("%-12s %-15s %-18s %-12s %-25s\n",
            "Department", "Students", "Instructors", "Exams", "Student:Instructor Ratio"));
        report.append(String.format("%-12s %-15s %-18s %-12s %-25s\n",
            "----------", "--------", "-----------", "-----", "----------------------"));
        
        while (comparisonRs.next()) {
            String dept = comparisonRs.getString("department");
            int students = comparisonRs.getInt("student_count");
            int instructors = comparisonRs.getInt("instructor_count");
            int exams = comparisonRs.getInt("exam_count");
            double ratio = comparisonRs.getDouble("student_instructor_ratio");
            
            report.append(String.format("%-12s %-15d %-18d %-12d %-25.1f\n",
                dept, students, instructors, exams, ratio));
        }
        
        report.append("\nRECOMMENDATIONS BY DEPARTMENT:\n");
        report.append("==============================\n");
        
        deptRs.beforeFirst();
        while (deptRs.next()) {
            String dept = deptRs.getString("department");
            int attempts = deptRs.getInt("exam_attempts");
            double avgScore = deptRs.getDouble("avg_score");
            int instructors = deptRs.getInt("instructors");
            int examsCreated = deptRs.getInt("exams_created");
            
            if (attempts > 0) {
                report.append(dept).append(" Department:\n");
                
                if (avgScore < 60) {
                    report.append("  ⚠️  Low average score (").append(String.format("%.1f%%", avgScore))
                          .append("). Consider:\n");
                    report.append("     • Additional tutoring sessions\n");
                    report.append("     • Review of teaching methods\n");
                    report.append("     • Student support programs\n");
                }
                
                if (instructors > 0 && examsCreated == 0) {
                    report.append("  ℹ️  No exams created by instructors. Consider encouraging exam creation\n");
                }
                
                if (attempts < 10) {
                    report.append("  ℹ️  Low exam participation (").append(attempts)
                          .append(" attempts). Consider promotional activities\n");
                }
                
                report.append("\n");
            }
        }
        
        report.append("\nEND OF DEPARTMENT REPORT\n");
        report.append("=======================\n");
        
        return report;
    }
    
    private boolean saveReport(String content, String reportType, String format, boolean includeCharts) {
    try {
        if ("IMAGE (PNG)".equalsIgnoreCase(format) || format.contains("Image")) {
            downloadReportAsImage(reportType, content);
            return true;
        }
        
        String fileName = reportType.replaceAll("[^a-zA-Z0-9]", "_") + 
                         "_" + java.time.LocalDate.now() + 
                         "." + format.toLowerCase();
        
        if (format.equalsIgnoreCase("PDF")) {
            showReportInDialog(content, reportType);
            return true;
        } else if (format.equalsIgnoreCase("CSV") || format.equalsIgnoreCase("EXCEL")) {
            
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Save Report");
            fileChooser.setInitialFileName(fileName);
            
            if (format.equalsIgnoreCase("CSV")) {
                fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("CSV Files", "*.csv")
                );
            } else {
                fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Excel Files", "*.xlsx")
                );
            }
            
            Stage stage = (Stage) contentArea.getScene().getWindow();
            File file = fileChooser.showSaveDialog(stage);
            
            if (file != null) {
                java.nio.file.Files.write(file.toPath(), content.getBytes());
                showAlert("Success", "Report saved to: " + file.getAbsolutePath());
                return true;
            }
        } else if (format.equalsIgnoreCase("HTML")) {
            
            String htmlContent = """
                <!DOCTYPE html>
                <html>
                <head>
                    <title>%s</title>
                    <style>
                        body { font-family: Arial, sans-serif; margin: 40px; }
                        h1 { color: #2c3e50; }
                        .header { border-bottom: 2px solid #3498db; padding-bottom: 10px; }
                        .timestamp { color: #7f8c8d; font-size: 12px; }
                        pre { background: #f8f9fa; padding: 15px; border-radius: 5px; }
                    </style>
                </head>
                <body>
                    <div class="header">
                        <h1>%s</h1>
                        <div class="timestamp">Generated: %s</div>
                    </div>
                    <pre>%s</pre>
                </body>
                </html>
                """.formatted(reportType, reportType, 
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                    content);
            
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Save HTML Report");
            fileChooser.setInitialFileName(fileName.replace(".csv", ".html"));
            fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("HTML Files", "*.html")
            );
            
            Stage stage = (Stage) contentArea.getScene().getWindow();
            File file = fileChooser.showSaveDialog(stage);
            
            if (file != null) {
                java.nio.file.Files.write(file.toPath(), htmlContent.getBytes());
                showAlert("Success", "HTML report saved to: " + file.getAbsolutePath());
                return true;
            }
        }
        
        return false;
        
    } catch (Exception e) {
        e.printStackTrace();
        return false;
    }
}

    private void showReportInDialog(String content, String title) {
        Stage dialog = new Stage();
        dialog.setTitle(title);
        dialog.initModality(Modality.APPLICATION_MODAL);
        
        VBox root = new VBox(10);
        root.setStyle("-fx-padding: 20;");
        
        Label titleLabel = new Label(title);
        titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        
        TextArea textArea = new TextArea(content);
        textArea.setEditable(false);
        textArea.setPrefRowCount(25);
        textArea.setPrefColumnCount(80);
        
        HBox buttonBox = new HBox(10);
        buttonBox.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        
        Button btnCopy = new Button("Copy to Clipboard");
        btnCopy.setOnAction(e -> {
            Clipboard clipboard = Clipboard.getSystemClipboard();
            ClipboardContent clipboardContent = new ClipboardContent();
            clipboardContent.putString(content);
            clipboard.setContent(clipboardContent);
            showAlert("Success", "Report copied to clipboard!");
        });
        
        Button btnClose = new Button("Close");
        btnClose.setOnAction(e -> dialog.close());
        
        buttonBox.getChildren().addAll(btnCopy, btnClose);
        
        root.getChildren().addAll(titleLabel, textArea, buttonBox);
        
        Scene scene = new Scene(root, 800, 600);
        dialog.setScene(scene);
        dialog.showAndWait();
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
        }
    }
    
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
        
        series.getNode().setStyle("-fx-stroke: #9b59b6; -fx-stroke-width: 2px;");
        
        return lineChart;
    }
    
    private TableView<Map<String, Object>> createActivityTable() {
        TableView<Map<String, Object>> table = new TableView<>();
        table.setPrefHeight(200);
        table.setStyle("-fx-background-color: white;");
        
        TableColumn<Map<String, Object>, String> colUser = new TableColumn<>("User");
        colUser.setPrefWidth(150);
        colUser.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                data.getValue().get("username").toString()
            )
        );
        
        TableColumn<Map<String, Object>, String> colActivity = new TableColumn<>("Activity");
        colActivity.setPrefWidth(250);
        colActivity.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                data.getValue().get("activity").toString()
            )
        );
        
        TableColumn<Map<String, Object>, String> colTime = new TableColumn<>("Time");
        colTime.setPrefWidth(150);
        colTime.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                data.getValue().get("time").toString()
            )
        );
        
        TableColumn<Map<String, Object>, String> colIP = new TableColumn<>("IP Address");
        colIP.setPrefWidth(120);
        colIP.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                data.getValue().get("ip_address") != null ? 
                data.getValue().get("ip_address").toString() : "N/A"
            )
        );
        
        table.getColumns().addAll(colUser, colActivity, colTime, colIP);
        
        loadRecentActivity(table);
        
        return table;
    }

    
    private void loadRecentActivity(TableView<Map<String, Object>> table) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            String sql = """
                (SELECT 
                    u.username,
                    'Logged In' as activity,
                    s.login_time as timestamp,
                    s.ip_address
                FROM user_sessions s
                JOIN users u ON s.user_id = u.user_id
                WHERE s.login_time >= DATE_SUB(NOW(), INTERVAL 24 HOUR)
                ORDER BY s.login_time DESC LIMIT 5)
                
                UNION ALL
                
                (SELECT 
                    u.username,
                    'Logged Out' as activity,
                    s.logout_time as timestamp,
                    s.ip_address
                FROM user_sessions s
                JOIN users u ON s.user_id = u.user_id
                WHERE s.logout_time >= DATE_SUB(NOW(), INTERVAL 24 HOUR)
                AND s.logout_time IS NOT NULL
                ORDER BY s.logout_time DESC LIMIT 5)
                
                UNION ALL
                
                (SELECT 
                    u.username,
                    CONCAT('Exam Attempt: ', e.exam_title) as activity,
                    r.end_time as timestamp,
                    NULL as ip_address
                FROM results r
                JOIN users u ON r.student_id = u.user_id
                JOIN exams e ON r.exam_id = e.exam_id
                WHERE r.end_time >= DATE_SUB(NOW(), INTERVAL 24 HOUR)
                AND r.status IN ('Pass', 'Fail')
                ORDER BY r.end_time DESC LIMIT 5)
                
                UNION ALL
                
                (SELECT 
                    u.username,
                    CONCAT('Created Exam: ', e.exam_title) as activity,
                    e.created_at as timestamp,
                    NULL as ip_address
                FROM exams e
                JOIN users u ON e.instructor_id = u.user_id
                WHERE e.created_at >= DATE_SUB(NOW(), INTERVAL 24 HOUR)
                ORDER BY e.created_at DESC LIMIT 5)
                
                ORDER BY timestamp DESC LIMIT 15
                """;
            
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            ObservableList<Map<String, Object>> data = FXCollections.observableArrayList();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/dd HH:mm");
            
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("username", rs.getString("username"));
                row.put("activity", rs.getString("activity"));
                
                Timestamp timestamp = rs.getTimestamp("timestamp");
                if (timestamp != null) {
                    row.put("time", timestamp.toLocalDateTime().format(formatter));
                } else {
                    row.put("time", "N/A");
                }
                
                row.put("ip_address", rs.getString("ip_address"));
                data.add(row);
            }
            if (data.isEmpty()) {
                Map<String, Object> placeholder = new HashMap<>();
                placeholder.put("username", "System");
                placeholder.put("activity", "No recent activity");
                placeholder.put("time", LocalDateTime.now().format(formatter));
                placeholder.put("ip_address", "N/A");
                data.add(placeholder);
            }
            
            table.setItems(data);
            
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Failed to load recent activity: " + e.getMessage());
        }
    }
    
    private void setupUsersTable(TableView<User> table) {
        TableColumn<User, Integer> colId = new TableColumn<>("ID");
        colId.setPrefWidth(60);
        colId.setCellValueFactory(new PropertyValueFactory<>("userId"));
        colId.setStyle("-fx-font-weight: bold;");
        colId.setComparator(Comparator.naturalOrder());
        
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
        colActions.setPrefWidth(350);  // Increased width to accommodate more buttons
        
        colActions.setCellFactory(new Callback<>() {
            @Override
            public TableCell<User, String> call(TableColumn<User, String> param) {
                return new TableCell<>() {
                    final Button btnView = new Button("👁️ View");
                    final Button btnEdit = new Button("✏️ Edit");
                    final Button btnToggle = new Button();
                    final Button btnDelete = new Button("🗑️ Hide/Delete");
                    final HBox buttonBox = new HBox(5, btnView, btnEdit, btnToggle, btnDelete);
                    
                    {
                        btnView.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-size: 11px;");
                        btnEdit.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white; -fx-font-size: 11px;");
                        btnToggle.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-size: 11px;");
                        btnDelete.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-size: 11px;");
                        
                        // View button action - FIXED
                        btnView.setOnAction(event -> {
                            User user = getTableView().getItems().get(getIndex());
                            if (user != null) {
                                viewUserDetails(user);
                            }
                        });
                        
                        // Edit button action
                        btnEdit.setOnAction(event -> {
                            User user = getTableView().getItems().get(getIndex());
                            if (user != null) {
                                editUser(user);
                            }
                        });
                        
                        // Toggle status button
                        btnToggle.setOnAction(event -> {
                            User user = getTableView().getItems().get(getIndex());
                            if (user != null) {
                                toggleUserStatus(user);
                            }
                        });
                        
                        // Delete button action
                        btnDelete.setOnAction(event -> {
                            User user = getTableView().getItems().get(getIndex());
                            if (user != null) {
                                deleteUser(user);
                            }
                        });
                    }
                    
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                            setGraphic(null);
                        } else {
                            User user = getTableView().getItems().get(getIndex());
                            if (user != null) {
                                btnToggle.setText(user.isActive() ? "🔒 Deactivate" : "🔓 Activate");
                                setGraphic(buttonBox);
                            } else {
                                setGraphic(null);
                            }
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
            boolean hasHiddenColumn = false;
            try {
                Statement checkStmt = conn.createStatement();
                ResultSet checkRs = checkStmt.executeQuery(
                    "SHOW COLUMNS FROM users LIKE 'is_hidden'"
                );
                hasHiddenColumn = checkRs.next();
                checkStmt.close();
            } catch (SQLException e) {
                hasHiddenColumn = false;
            }
            
            String sql;
            if (hasHiddenColumn) {
                sql = "SELECT * FROM users WHERE is_hidden = false ORDER BY user_id";
            } else {
                sql = "SELECT * FROM users ORDER BY user_id";
            }
            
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
                
               
                try {
                    user.setAcademicYear(rs.getInt("academic_year"));
                } catch (SQLException e) {
                    user.setAcademicYear(1);
                }
                
                user.setCreatedAt(rs.getTimestamp("created_at") != null ? 
                                 rs.getTimestamp("created_at").toLocalDateTime() : LocalDateTime.now());
                
                allUsers.add(user);
            }
            
            usersTable.setItems(allUsers);
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    
    private TableView<User> findUsersTableView(VBox container) {
        for (Node node : container.getChildren()) {
            if (node instanceof TableView) {
                TableView<?> tableView = (TableView<?>) node;
                if (tableView.getItems() != null && !tableView.getItems().isEmpty()) {
                    Object firstItem = tableView.getItems().get(0);
                    if (firstItem instanceof User) {
                        return (TableView<User>) tableView;
                    }
                }
            }
        }
        return null;
    }
    
    private void loadUsers() {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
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
               
                try {
                    user.setAcademicYear(rs.getInt("academic_year"));
                } catch (SQLException e) {
                    user.setAcademicYear(1); 
                }
                
                user.setCreatedAt(rs.getTimestamp("created_at") != null ? 
                                 rs.getTimestamp("created_at").toLocalDateTime() : LocalDateTime.now());
                
                Map<String, Object> stats = new HashMap<>();
                stats.put("exam_attempts", rs.getInt("exam_attempts"));
                stats.put("exams_created", rs.getInt("exams_created"));
                stats.put("avg_score", rs.getDouble("avg_score"));
                
                SessionManager.getInstance().setSessionData("user_stats_" + user.getUserId(), stats);
                
                allUsers.add(user);
            }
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
	        loadUsers(); 
	        return;
	    }
	    
	    String searchTerm = "%" + keyword.toLowerCase() + "%";
	    
	    try {
	        Connection conn = DatabaseConnection.getConnection();
	        
	        String sql = """
	            SELECT * FROM users 
	            WHERE LOWER(username) LIKE ? 
	               OR LOWER(email) LIKE ? 
	               OR LOWER(first_name) LIKE ? 
	               OR LOWER(last_name) LIKE ?
	               OR LOWER(user_type) LIKE ?
	               OR user_id = ?
	               OR CAST(user_id AS CHAR) LIKE ?
	            ORDER BY user_id
	            """;
	        
	        PreparedStatement pstmt = conn.prepareStatement(sql);
	        pstmt.setString(1, searchTerm);
	        pstmt.setString(2, searchTerm);
	        pstmt.setString(3, searchTerm);
	        pstmt.setString(4, searchTerm);
	        pstmt.setString(5, searchTerm);
	        try {
	            int userId = Integer.parseInt(keyword.trim());
	            pstmt.setInt(6, userId);
	            pstmt.setString(7, "%" + keyword.trim() + "%"); 
	        } catch (NumberFormatException e) {
	            pstmt.setInt(6, -1);
	            pstmt.setString(7, "%" + keyword.trim() + "%");
	        }
	        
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
	            user.setCreatedAt(rs.getTimestamp("created_at") != null ? 
	                             rs.getTimestamp("created_at").toLocalDateTime() : LocalDateTime.now());
	            
	            allUsers.add(user);
	        }
	        
	    } catch (SQLException e) {
	        e.printStackTrace();
	        showAlert("Search Error", "Failed to search users: " + e.getMessage());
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
	        dialog.setTitle(existingUser == null ? "Add New User" : "Edit User: " + existingUser.getUsername());
	        dialog.initModality(Modality.APPLICATION_MODAL);
	        
	        VBox root = new VBox();
	        root.setStyle("-fx-background-color: white;");
	        
	        VBox formContent = new VBox(15);
	        formContent.setStyle("-fx-padding: 25;");
	        
	        Label titleLabel = new Label(existingUser == null ? "➕ Add New User" : "✏️ Edit User");
	        titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
	        
	        VBox firstNameBox = new VBox(5);
	        Label lblFirstName = new Label("First Name *");
	        lblFirstName.setStyle("-fx-font-weight: bold;");
	        Label lblFirstNameDesc = new Label("User's first name (required)");
	        lblFirstNameDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	        TextField txtFirstName = new TextField();
	        txtFirstName.setPromptText("Enter first name");
	        if (existingUser != null) txtFirstName.setText(existingUser.getFirstName());
	        firstNameBox.getChildren().addAll(lblFirstName, lblFirstNameDesc, txtFirstName);
	        txtFirstName.textProperty().addListener((observable, oldValue, newValue) -> {
	            if (!newValue.matches("[a-zA-Z]*")) {
	                txtFirstName.setText(newValue.replaceAll("[^a-zA-Z]", ""));
	            }
	        });
	        
	        VBox lastNameBox = new VBox(5);
	        Label lblLastName = new Label("Last Name *");
	        lblLastName.setStyle("-fx-font-weight: bold;");
	        Label lblLastNameDesc = new Label("User's last name (required)");
	        lblLastNameDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	        TextField txtLastName = new TextField();
	        txtLastName.setPromptText("Enter last name");
	        if (existingUser != null) txtLastName.setText(existingUser.getLastName());
	        lastNameBox.getChildren().addAll(lblLastName, lblLastNameDesc, txtLastName);
	        txtLastName.textProperty().addListener((observable, oldValue, newValue) -> {
	            if (!newValue.matches("[a-zA-Z]*")) {
	                txtLastName.setText(newValue.replaceAll("[^a-zA-Z]", ""));
	            }
	        });
	        
	        VBox usernameBox = new VBox(5);
	        Label lblUsername = new Label("Username *");
	        lblUsername.setStyle("-fx-font-weight: bold;");
	        Label lblUsernameDesc = new Label("4-8 characters, letters/numbers only (required)");
	        lblUsernameDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	        TextField txtUsername = new TextField();
	        txtUsername.setPromptText("Enter username");
	        if (existingUser != null) txtUsername.setText(existingUser.getUsername());
	        usernameBox.getChildren().addAll(lblUsername, lblUsernameDesc, txtUsername);
	        
	        
	        VBox emailBox = new VBox(5);
	        Label lblEmail = new Label("Email *");
	        lblEmail.setStyle("-fx-font-weight: bold;");
	        Label lblEmailDesc = new Label("Valid Gmail address only (required)");
	        lblEmailDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	        TextField txtEmail = new TextField();
	        txtEmail.setPromptText("example@gmail.com");
	        if (existingUser != null) txtEmail.setText(existingUser.getEmail());
	        
	        // Email validation label
	        Label lblEmailError = new Label();
	        lblEmailError.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
	        lblEmailError.setVisible(false);
	        
	        txtEmail.textProperty().addListener((observable, oldValue, newValue) -> {
	            if (newValue == null || newValue.trim().isEmpty()) {
	                lblEmailError.setText("Email is required");
	                lblEmailError.setVisible(true);
	            } else if (!isValidGmail(newValue)) {
	                lblEmailError.setText("Please enter a valid Gmail address (@gmail.com)");
	                lblEmailError.setVisible(true);
	            } else {
	                lblEmailError.setVisible(false);
	            }
	        });
	        
	        emailBox.getChildren().addAll(lblEmail, lblEmailDesc, txtEmail, lblEmailError);
	        
	        VBox passwordBox = new VBox(5);
	        if (existingUser == null) {
	            Label lblPassword = new Label("Password *");
	            lblPassword.setStyle("-fx-font-weight: bold;");
	            Label lblPasswordDesc = new Label("4-8 characters, letters/numbers only (required)");
	            lblPasswordDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	            PasswordField txtPassword = new PasswordField();
	            txtPassword.setPromptText("Enter password");
	            
	            Label lblPasswordError = new Label();
	            lblPasswordError.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
	            lblPasswordError.setVisible(false);
	            
	            txtPassword.textProperty().addListener((observable, oldValue, newValue) -> {
	                if (newValue == null || newValue.trim().isEmpty()) {
	                    lblPasswordError.setText("Password is required");
	                    lblPasswordError.setVisible(true);
	                } else if (newValue.length() < 4) {
	                    lblPasswordError.setText("Password must be at least 4 characters");
	                    lblPasswordError.setVisible(true);
	                } else if (newValue.length() > 8) {
	                    lblPasswordError.setText("Password must be maximum 8 characters");
	                    lblPasswordError.setVisible(true);
	                } else if (!Validation.isValidPassword(newValue)) {
	                    lblPasswordError.setText("Only letters and numbers allowed");
	                    lblPasswordError.setVisible(true);
	                } else {
	                    lblPasswordError.setVisible(false);
	                }
	            });
	            
	            Label lblConfirmPassword = new Label("Confirm Password *");
	            lblConfirmPassword.setStyle("-fx-font-weight: bold;");
	            Label lblConfirmPasswordDesc = new Label("Re-enter password to confirm");
	            lblConfirmPasswordDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	            PasswordField txtConfirmPassword = new PasswordField();
	            txtConfirmPassword.setPromptText("Confirm password");
	            
	            Label lblConfirmPasswordError = new Label();
	            lblConfirmPasswordError.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
	            lblConfirmPasswordError.setVisible(false);
	            
	            txtConfirmPassword.textProperty().addListener((observable, oldValue, newValue) -> {
	                if (newValue == null || newValue.trim().isEmpty()) {
	                    lblConfirmPasswordError.setText("Please confirm password");
	                    lblConfirmPasswordError.setVisible(true);
	                } else if (!txtPassword.getText().equals(newValue)) {
	                    lblConfirmPasswordError.setText("Passwords do not match");
	                    lblConfirmPasswordError.setVisible(true);
	                } else {
	                    lblConfirmPasswordError.setVisible(false);
	                }
	            });
	            
	            passwordBox.getChildren().addAll(
	                lblPassword, lblPasswordDesc, txtPassword, lblPasswordError,
	                lblConfirmPassword, lblConfirmPasswordDesc, txtConfirmPassword, lblConfirmPasswordError
	            );
	        } else {
	            Label lblPasswordNote = new Label("ℹ️  Password Management");
	            lblPasswordNote.setStyle("-fx-font-weight: bold; -fx-text-fill: #3498db;");
	            Label lblPasswordDesc = new Label("To change password, use the 'Reset Credentials' button in user details");
	            lblPasswordDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d; -fx-wrap-text: true;");
	            passwordBox.getChildren().addAll(lblPasswordNote, lblPasswordDesc);
	        }
	        
	        VBox userTypeBox = new VBox(5);
	        Label lblUserType = new Label("User Type *");
	        lblUserType.setStyle("-fx-font-weight: bold;");
	        Label lblUserTypeDesc = new Label("Select user role (required)");
	        lblUserTypeDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	        ComboBox<String> cmbUserType = new ComboBox<>();
	        cmbUserType.getItems().addAll("student", "instructor", "admin");
	        if (existingUser != null) cmbUserType.setValue(existingUser.getUserType());
	        userTypeBox.getChildren().addAll(lblUserType, lblUserTypeDesc, cmbUserType);
	        
	        VBox departmentBox = new VBox(5);
	        Label lblDepartment = new Label("Department *");
	        lblDepartment.setStyle("-fx-font-weight: bold;");
	        Label lblDepartmentDesc = new Label("Select user's department (required)");
	        lblDepartmentDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	        ComboBox<String> cmbDepartment = new ComboBox<>();
	        cmbDepartment.getItems().addAll("CS", "SE", "IT", "IC", "DS", "General");
	        cmbDepartment.setPromptText("Select Department");
	        if (existingUser != null && existingUser.getDepartment() != null) {
	            cmbDepartment.setValue(existingUser.getDepartment());
	        }
	        departmentBox.getChildren().addAll(lblDepartment, lblDepartmentDesc, cmbDepartment);
	        
	        VBox academicYearBox = new VBox(5);
	        Label lblAcademicYear = new Label("Academic Year *");
	        lblAcademicYear.setStyle("-fx-font-weight: bold;");
	        Label lblAcademicYearDesc = new Label("Select academic year (required for students)");
	        lblAcademicYearDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	        ComboBox<String> cmbAcademicYear = new ComboBox<>();
	        cmbAcademicYear.getItems().addAll("1st Year", "2nd Year", "3rd Year", "4th Year", "5th Year");
	        
	        if (existingUser != null) {
	            int year = existingUser.getAcademicYear();
	            String yearStr;
	            switch (year) {
	                case 1: yearStr = "1st Year"; break;
	                case 2: yearStr = "2nd Year"; break;
	                case 3: yearStr = "3rd Year"; break;
	                case 4: yearStr = "4th Year"; break;
	                case 5: yearStr = "5th Year"; break;
	                default: yearStr = "1st Year";
	            }
	            cmbAcademicYear.setValue(yearStr);
	        } else {
	            cmbAcademicYear.setValue("1st Year");
	        }
	        academicYearBox.getChildren().addAll(lblAcademicYear, lblAcademicYearDesc, cmbAcademicYear);
	        
	        VBox activeBox = new VBox(5);
	        Label lblActive = new Label("Account Status");
	        lblActive.setStyle("-fx-font-weight: bold;");
	        Label lblActiveDesc = new Label("Check to activate user account immediately");
	        lblActiveDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");
	        CheckBox chkActive = new CheckBox("Active");
	        if (existingUser != null) chkActive.setSelected(existingUser.isActive());
	        activeBox.getChildren().addAll(lblActive, lblActiveDesc, chkActive);
	        
	        Label lblRequiredNote = new Label("* Required fields");
	        lblRequiredNote.setStyle("-fx-font-size: 11px; -fx-text-fill: #e74c3c; -fx-font-weight: bold;");
	        
	        HBox buttonBox = new HBox(15);
	        buttonBox.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
	        
	        Button btnSave = new Button("💾 Save");
	        btnSave.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8 20;");
	        
	        Button btnCancel = new Button("Cancel");
	        btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white; -fx-padding: 8 20;");
	        
	        buttonBox.getChildren().addAll(btnCancel, btnSave);
	        
	        formContent.getChildren().addAll(
	            titleLabel,
	            new Separator(),
	            firstNameBox,
	            lastNameBox,
	            usernameBox,
	            emailBox,
	            passwordBox,
	            userTypeBox,
	            departmentBox,
	            academicYearBox,
	            activeBox,
	            new Separator(),
	            lblRequiredNote,
	            buttonBox
	        );
	        
	        btnSave.setOnAction(event -> {
	            String password = "";
	            String confirmPassword = "";
	            
	            if (existingUser == null) {
	                for (Node node : passwordBox.getChildren()) {
	                    if (node instanceof PasswordField) {
	                        if (((PasswordField) node).getPromptText().equals("Enter password")) {
	                            password = ((PasswordField) node).getText();
	                        } else if (((PasswordField) node).getPromptText().equals("Confirm password")) {
	                            confirmPassword = ((PasswordField) node).getText();
	                        }
	                    }
	                }
	            }
	            
	            // Validate before saving
	            boolean isValid = true;
	            
	            // Email validation
	            if (txtEmail.getText().isEmpty()) {
	                lblEmailError.setText("Email is required");
	                lblEmailError.setVisible(true);
	                isValid = false;
	            } else if (!isValidGmail(txtEmail.getText())) {
	                lblEmailError.setText("Please enter a valid Gmail address (@gmail.com)");
	                lblEmailError.setVisible(true);
	                isValid = false;
	            }
	            
	            // Password validation for new users
	            if (existingUser == null) {
	                if (password.isEmpty()) {
	                    // Find and show password error
	                    for (Node node : passwordBox.getChildren()) {
	                        if (node instanceof Label && ((Label) node).getText().contains("Password is required")) {
	                            ((Label) node).setVisible(true);
	                        }
	                    }
	                    isValid = false;
	                } else if (password.length() < 4) {
	                    for (Node node : passwordBox.getChildren()) {
	                        if (node instanceof Label && ((Label) node).getText().contains("Password must be at least 4 characters")) {
	                            ((Label) node).setVisible(true);
	                        }
	                    }
	                    isValid = false;
	                }
	                
	                if (!password.equals(confirmPassword)) {
	                    for (Node node : passwordBox.getChildren()) {
	                        if (node instanceof Label && ((Label) node).getText().contains("Passwords do not match")) {
	                            ((Label) node).setVisible(true);
	                        }
	                    }
	                    isValid = false;
	                }
	            }
	            
	            if (isValid && saveUser(existingUser, txtFirstName.getText(), txtLastName.getText(),
	                   txtUsername.getText(), txtEmail.getText(), password,
	                   confirmPassword, cmbUserType.getValue(), 
	                   cmbDepartment.getValue(), cmbAcademicYear.getValue(), 
	                   chkActive.isSelected())) {
	                dialog.close();
	                loadUserManagement();
	            }
	        });
	        
	        btnCancel.setOnAction(event -> dialog.close());
	        
	        ScrollPane scrollPane = new ScrollPane(formContent);
	        scrollPane.setFitToWidth(true);
	        scrollPane.setPrefViewportHeight(550);
	        scrollPane.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
	        scrollPane.setPadding(new Insets(0));
	        
	        root.getChildren().add(scrollPane);
	        
	        Scene scene = new Scene(root, 500, 600);
	        dialog.setScene(scene);
	        dialog.showAndWait();
	        
	    } catch (Exception e) {
	        e.printStackTrace();
	        showAlert("Error", "Failed to open user dialog: " + e.getMessage());
	    }
	}
	    
    private boolean saveUser(User existingUser, String firstName, String lastName,
            String username, String email, String password,
            String confirmPassword, String userType, 
            String department, String academicYearStr, boolean isActive) { 
	
		    	if (firstName.isEmpty() || lastName.isEmpty() || username.isEmpty() || 
		    	        email.isEmpty() || userType == null || department == null || 
		    	        department.isEmpty() || academicYearStr == null || academicYearStr.isEmpty()) {
		    	        showAlert("Error", "Please fill all required fields including academic year!");
		    	        return false;
		    	    }
		    	 if (!firstName.matches("[a-zA-Z]+")) {
		    	        showAlert("Error", "First name can only contain alphabetic characters!");
		    	        return false;
		    	    }
		    	 
		    	 if (!email.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
		    	        showAlert("Error", "Please enter a valid email address!");
		    	        return false;
		    	    }
		    	    
	
	        if (existingUser == null && (password.isEmpty() || confirmPassword.isEmpty())) {
	        showAlert("Error", "Password is required for new users!");
	        return false;
	        }
	        
	        if (!isValidGmail(email)) {
	            showAlert("Error", "Please enter a valid Gmail address (@gmail.com)!");
	            return false;
	        }
	        
	        if (!password.equals(confirmPassword)) {
	        showAlert("Error", "Passwords do not match!");
	        return false;
	        }
	        
	        int academicYear = parseAcademicYear(academicYearStr);
	        
	        try {
	        Connection conn = DatabaseConnection.getConnection();
	        
	        if (existingUser == null) {
	            String insertSql = "INSERT INTO users (username, password, email, first_name, " +
	                              "last_name, user_type, is_active, department, academic_year) " +
	                              "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
	            
	         PreparedStatement pstmt = conn.prepareStatement(insertSql);
	         pstmt.setString(1, username);
	         pstmt.setString(2, password);
	         pstmt.setString(3, email);
	         pstmt.setString(4, firstName);
	         pstmt.setString(5, lastName);
	         pstmt.setString(6, userType);
	         pstmt.setBoolean(7, isActive);
	         pstmt.setString(8, department); 
	         pstmt.setInt(9, academicYear);
	         
	         int rowsAffected = pstmt.executeUpdate();
	         
	         if (rowsAffected > 0) {
	             showAlert("Success", "User created successfully!");
	             return true;
	         }
	         
	        } else {
	         
	        	 String updateSql = "UPDATE users SET username = ?, email = ?, first_name = ?, " +
	                     "last_name = ?, user_type = ?, is_active = ?, " +
	                     "department = ?, academic_year = ? WHERE user_id = ?";
			     
			    PreparedStatement pstmt = conn.prepareStatement(updateSql);
			    pstmt.setString(1, username);
			    pstmt.setString(2, email);
			    pstmt.setString(3, firstName);
			    pstmt.setString(4, lastName);
			    pstmt.setString(5, userType);
			    pstmt.setBoolean(6, isActive);
			    pstmt.setString(7, department);
			    pstmt.setInt(8, academicYear); 
			    pstmt.setInt(9, existingUser.getUserId());
			    
	         int rowsAffected = pstmt.executeUpdate();
	         
	         if (rowsAffected > 0) {
	             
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
    
 
    private void viewUserDetails(User user) {
		    try {
		        Stage detailStage = new Stage();
		        detailStage.setTitle("User Details - " + user.getUsername());
		        detailStage.initModality(Modality.APPLICATION_MODAL);
		        
		        VBox root = new VBox(15);
		        root.setStyle("-fx-padding: 25; -fx-background-color: white;");
		        
		        Label title = new Label("👤 User Details");
		        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
		        
		        Connection conn = DatabaseConnection.getConnection();
		        String sql = """
		            SELECT 
		                u.*,
		                COALESCE((SELECT COUNT(*) FROM results WHERE student_id = u.user_id), 0) as exam_attempts,
		                COALESCE((SELECT COUNT(*) FROM results WHERE student_id = u.user_id AND status = 'Pass'), 0) as passed_exams,
		                COALESCE((SELECT COUNT(*) FROM results WHERE student_id = u.user_id AND status = 'Fail'), 0) as failed_exams,
		                COALESCE((SELECT AVG(percentage) FROM results WHERE student_id = u.user_id), 0) as avg_score,
		                COALESCE((SELECT MAX(percentage) FROM results WHERE student_id = u.user_id), 0) as highest_score,
		                COALESCE((SELECT MIN(percentage) FROM results WHERE student_id = u.user_id AND status IN ('Pass', 'Fail')), 0) as lowest_score,
		                COALESCE((SELECT COUNT(*) FROM exams WHERE instructor_id = u.user_id), 0) as exams_created,
		                COALESCE((SELECT COUNT(*) FROM user_sessions WHERE user_id = u.user_id), 0) as login_count,
		                COALESCE((SELECT MAX(login_time) FROM user_sessions WHERE user_id = u.user_id), NOW()) as last_login
		            FROM users u
		            WHERE u.user_id = ?
		            """;
		        
		        PreparedStatement pstmt = conn.prepareStatement(sql);
		        pstmt.setInt(1, user.getUserId());
		        ResultSet rs = pstmt.executeQuery();
		        
		        GridPane grid = new GridPane();
		        grid.setHgap(15);
		        grid.setVgap(10);
		        grid.setPadding(new Insets(20));
		        
		        if (rs.next()) {
		            int row = 0;
		            addDetailRow(grid, row++, "User ID:", rs.getString("user_id"));
		            addDetailRow(grid, row++, "Username:", rs.getString("username"));
		            addDetailRow(grid, row++, "Full Name:", 
		                rs.getString("first_name") + " " + rs.getString("last_name"));
		            addDetailRow(grid, row++, "Email:", rs.getString("email"));
		            addDetailRow(grid, row++, "User Type:", rs.getString("user_type"));
		            addDetailRow(grid, row++, "Department:", rs.getString("department"));
		            addDetailRow(grid, row++, "Status:", rs.getBoolean("is_active") ? "✅ Active" : "❌ Inactive");
		            
		            // FIXED: Handle null created_at
		            Timestamp createdAt = rs.getTimestamp("created_at");
		            String createdDate = (createdAt != null) ? 
		                createdAt.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) : "Not available";
		            addDetailRow(grid, row++, "Created:", createdDate);
		            
		            Label perfTitle = new Label("📊 Performance Statistics");
		            perfTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
		            grid.add(perfTitle, 0, row++);
		            grid.add(new Separator(), 0, row++, 2, 1);
		            
		            int examAttempts = rs.getInt("exam_attempts");
		            int passedExams = rs.getInt("passed_exams");
		            int failedExams = rs.getInt("failed_exams");
		            double avgScore = rs.getDouble("avg_score");
		            double highestScore = rs.getDouble("highest_score");
		            double lowestScore = rs.getDouble("lowest_score");
		            int examsCreated = rs.getInt("exams_created");
		            int loginCount = rs.getInt("login_count");
		            
		            // FIXED: Handle null last_login
		            Timestamp lastLogin = rs.getTimestamp("last_login");
		            String lastLoginDate = (lastLogin != null) ? 
		                lastLogin.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) : "Never";
		            
		            addDetailRow(grid, row++, "Exam Attempts:", String.valueOf(examAttempts));
		            addDetailRow(grid, row++, "Passed Exams:", passedExams + " (" + 
		                (examAttempts > 0 ? String.format("%.1f%%", (double)passedExams/examAttempts*100) : "0%") + ")");
		            addDetailRow(grid, row++, "Failed Exams:", String.valueOf(failedExams));
		            addDetailRow(grid, row++, "Average Score:", String.format("%.1f%%", avgScore));
		            addDetailRow(grid, row++, "Highest Score:", String.format("%.1f%%", highestScore));
		            addDetailRow(grid, row++, "Lowest Score:", String.format("%.1f%%", lowestScore));
		            addDetailRow(grid, row++, "Exams Created:", String.valueOf(examsCreated));
		            addDetailRow(grid, row++, "Total Logins:", String.valueOf(loginCount));
		            addDetailRow(grid, row++, "Last Login:", lastLoginDate);
		            
		            if ("student".equals(user.getUserType()) && examAttempts > 0) {
		                VBox chartBox = createPerformanceChart(user.getUserId());
		                grid.add(chartBox, 0, row++, 2, 1);
		            }
		        }
		        
		        HBox buttonBox = new HBox(15);
		        buttonBox.setAlignment(Pos.CENTER);
		        
		        Button btnResetPassword = new Button("🔐 Reset Credentials");
		        btnResetPassword.setStyle("-fx-background-color: #3498db; -fx-text-fill: white;");
		        btnResetPassword.setOnAction(e -> resetUserCredentials(user));
		        
		        Button btnViewActivity = new Button("📈 View Activity Log");
		        btnViewActivity.setStyle("-fx-background-color: #9b59b6; -fx-text-fill: white;");
		        btnViewActivity.setOnAction(e -> showUserActivityLog(user));
		        
		        Button btnClose = new Button("Close");
		        btnClose.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
		        btnClose.setOnAction(e -> detailStage.close());
		        
		        buttonBox.getChildren().addAll(btnResetPassword, btnViewActivity, btnClose);
		        
		        root.getChildren().addAll(title, new Separator(), grid, buttonBox);
		        
		        Scene scene = new Scene(root, 600, 700);
		        detailStage.setScene(scene);
		        detailStage.showAndWait();
		        
		    } catch (SQLException e) {
		        e.printStackTrace();
		        showAlert("Error", "Failed to load user details: " + e.getMessage());
		    }
		}

    private VBox createPerformanceChart(int userId) throws SQLException {
        VBox chartBox = new VBox(10);
        chartBox.setStyle("-fx-padding: 15; -fx-background-color: #f8f9fa;");
        
        Label chartTitle = new Label("📈 Performance Trend");
        chartTitle.setStyle("-fx-font-weight: bold;");
        
        Connection conn = DatabaseConnection.getConnection();
        String sql = """
            SELECT e.exam_title, r.percentage, r.end_time
            FROM results r
            JOIN exams e ON r.exam_id = e.exam_id
            WHERE r.student_id = ? AND r.status IN ('Pass', 'Fail')
            ORDER BY r.end_time
            LIMIT 10
            """;
        
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, userId);
        ResultSet rs = pstmt.executeQuery();
        
        VBox dataBox = new VBox(5);
        while (rs.next()) {
            HBox row = new HBox(10);
            Label examLabel = new Label(rs.getString("exam_title"));
            examLabel.setPrefWidth(200);
            examLabel.setStyle("-fx-font-size: 11px;");
            
            Label scoreLabel = new Label(String.format("%.1f%%", rs.getDouble("percentage")));
            scoreLabel.setStyle("-fx-font-weight: bold; " + 
                (rs.getDouble("percentage") >= 60 ? "-fx-text-fill: #27ae60;" : "-fx-text-fill: #e74c3c;"));
            
            Label dateLabel = new Label(rs.getTimestamp("end_time").toLocalDateTime()
                .format(DateTimeFormatter.ofPattern("MM/dd")));
            dateLabel.setStyle("-fx-font-size: 11px;");
            
            row.getChildren().addAll(examLabel, scoreLabel, dateLabel);
            dataBox.getChildren().add(row);
        }
        
        chartBox.getChildren().addAll(chartTitle, new Separator(), dataBox);
        return chartBox;
    }

    private void showUserActivityLog(User user) {
        try {
            Stage logStage = new Stage();
            logStage.setTitle("Activity Log - " + user.getUsername());
            
            VBox root = new VBox(15);
            root.setStyle("-fx-padding: 20;");
            
            TableView<Map<String, Object>> logTable = new TableView<>();
            logTable.setPrefHeight(400);
            
            TableColumn<Map<String, Object>, String> colTime = new TableColumn<>("Time");
            colTime.setCellValueFactory(data -> 
                new SimpleStringProperty(data.getValue().get("time").toString()));
            colTime.setPrefWidth(150);
            
            TableColumn<Map<String, Object>, String> colActivity = new TableColumn<>("Activity");
            colActivity.setCellValueFactory(data -> 
                new SimpleStringProperty(data.getValue().get("activity").toString()));
            colActivity.setPrefWidth(200);
            
            TableColumn<Map<String, Object>, String> colIP = new TableColumn<>("IP Address");
            colIP.setCellValueFactory(data -> 
                new SimpleStringProperty(data.getValue().get("ip").toString()));
            colIP.setPrefWidth(120);
            
            logTable.getColumns().addAll(colTime, colActivity, colIP);
            
            // Load activity log
            ObservableList<Map<String, Object>> logData = FXCollections.observableArrayList();
            Connection conn = DatabaseConnection.getConnection();
            String sql = """
                SELECT login_time, logout_time, ip_address
                FROM user_sessions
                WHERE user_id = ?
                ORDER BY login_time DESC
                LIMIT 50
                """;
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, user.getUserId());
            ResultSet rs = pstmt.executeQuery();
            
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/dd HH:mm");
            
            while (rs.next()) {
                Map<String, Object> login = new HashMap<>();
                login.put("time", rs.getTimestamp("login_time").toLocalDateTime().format(formatter));
                login.put("activity", "Login");
                login.put("ip", rs.getString("ip_address"));
                logData.add(login);
                
                if (rs.getTimestamp("logout_time") != null) {
                    Map<String, Object> logout = new HashMap<>();
                    logout.put("time", rs.getTimestamp("logout_time").toLocalDateTime().format(formatter));
                    logout.put("activity", "Logout");
                    logout.put("ip", rs.getString("ip_address"));
                    logData.add(logout);
                }
            }
            
            logTable.setItems(logData);
            
            Button btnClose = new Button("Close");
            btnClose.setOnAction(e -> logStage.close());
            
            root.getChildren().addAll(
                new Label("Recent Activity for " + user.getUsername()),
                new Separator(),
                logTable,
                btnClose
            );
            
            Scene scene = new Scene(root, 500, 500);
            logStage.setScene(scene);
            logStage.show();
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void addDetailRow(GridPane grid, int row, String label, String value) {
        Label lbl = new Label(label);
        lbl.setStyle("-fx-font-weight: bold; -fx-text-fill: #34495e;");
        
        Label val = new Label(value);
        val.setStyle("-fx-text-fill: #2c3e50;");
        
        grid.add(lbl, 0, row);
        grid.add(val, 1, row);
    }

    private void resetUserCredentials(User user) {
        Dialog<Pair<String, String>> dialog = new Dialog<>();
        dialog.setTitle("Reset User Credentials");
        dialog.setHeaderText("Reset credentials for: " + user.getFullName());
        
        ButtonType resetButton = new ButtonType("Reset", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(resetButton, ButtonType.CANCEL);
        
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20, 150, 10, 10));
        
        TextField newUsername = new TextField(user.getUsername());
        newUsername.setPromptText("New Username (4-8 chars)");
        
        PasswordField newPassword = new PasswordField();
        newPassword.setPromptText("New Password (4-8 chars)");
        
        grid.add(new Label("New Username:"), 0, 0);
        grid.add(newUsername, 1, 0);
        grid.add(new Label("New Password:"), 0, 1);
        grid.add(newPassword, 1, 1);
        
        dialog.getDialogPane().setContent(grid);
        
        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == resetButton) {
                String username = newUsername.getText().trim();
                String password = newPassword.getText();
                
                // Validate username
                if (!Validation.isValidUsername(username)) {
                    showAlert("Error", "Username must be 4-8 characters!");
                    return null;
                }
                
                // Validate password
                if (!Validation.isValidPassword(password)) {
                    showAlert("Error", "Password must be 4-8 characters (letters/numbers only)!");
                    return null;
                }
                
                try {
                    Connection conn = DatabaseConnection.getConnection();
                    String sql = "UPDATE users SET username = ?, password = ? WHERE user_id = ?";
                    PreparedStatement pstmt = conn.prepareStatement(sql);
                    pstmt.setString(1, username);
                    pstmt.setString(2, password);
                    pstmt.setInt(3, user.getUserId());
                    
                    int rows = pstmt.executeUpdate();
                    
                    if (rows > 0) {
                        // Log the reset action
                        logAdminAction("Reset credentials for user: " + user.getUsername() + 
                                     " (ID: " + user.getUserId() + ")");
                        return new Pair<>("Success", "Credentials reset successfully!");
                    }
                } catch (SQLException e) {
                    e.printStackTrace();
                    return new Pair<>("Error", "Database error: " + e.getMessage());
                }
            }
            return null;
        });
        
        Optional<Pair<String, String>> result = dialog.showAndWait();
        result.ifPresent(pair -> showAlert(pair.getKey(), pair.getValue()));
    }

    private void logAdminAction(String action) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "INSERT INTO admin_logs (admin_id, action, timestamp) VALUES (?, ?, NOW())";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, SessionManager.getInstance().getUserId());
            pstmt.setString(2, action);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Failed to log admin action: " + e.getMessage());
        }
    }
    
    private void deleteUser(User user) {
       if (user.isActive()) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Cannot Delete Active User");
            alert.setHeaderText("User Must Be Inactive First");
            alert.setContentText("Please deactivate the user before deleting/hiding them.");
            alert.showAndWait();
            return;
        }
        
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm Hide/Delete User");
        alert.setHeaderText("Hide User: " + user.getUsername());
        alert.setContentText("This will hide the user from the active list.\n" +
                            "User data will be preserved but hidden.\n\n" +
                            "Are you sure?");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                Connection conn = DatabaseConnection.getConnection();
                
                // Soft delete - mark as hidden
                String sql = "UPDATE users SET is_hidden = true, hidden_at = NOW() WHERE user_id = ?";
                
                // First check if column exists, if not, create it
                try {
                    Statement checkStmt = conn.createStatement();
                    ResultSet rs = checkStmt.executeQuery(
                        "SHOW COLUMNS FROM users LIKE 'is_hidden'"
                    );
                    if (!rs.next()) {
                        // Add the column if it doesn't exist
                        Statement alterStmt = conn.createStatement();
                        alterStmt.executeUpdate(
                            "ALTER TABLE users ADD COLUMN is_hidden BOOLEAN DEFAULT FALSE"
                        );
                        alterStmt.executeUpdate(
                            "ALTER TABLE users ADD COLUMN hidden_at TIMESTAMP NULL"
                        );
                    }
                    checkStmt.close();
                } catch (SQLException e) {
                    // Column might already exist
                }
                
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, user.getUserId());
                
                int rowsAffected = pstmt.executeUpdate();
                
                if (rowsAffected > 0) {
                    showAlert("Success", "User hidden successfully!");
                    loadUserManagement();
                }
                
            } catch (SQLException e) {
                e.printStackTrace();
                showAlert("Error", "Failed to hide user!");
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
    
    @FXML
    private void testStatusFilter() {
       
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            String[] statuses = {"Active", "Published", "Draft", "Completed", "Upcoming"};
            for (String status : statuses) {
                System.out.println("\n--- Testing: " + status + " ---");
                
                String sql = "";
                switch (status) {
                    case "Active":
                        sql = "SELECT COUNT(*) as count FROM exams WHERE is_published = true AND start_date <= NOW() AND end_date >= NOW()";
                        break;
                    case "Published":
                        sql = "SELECT COUNT(*) as count FROM exams WHERE is_published = true";
                        break;
                    case "Draft":
                        sql = "SELECT COUNT(*) as count FROM exams WHERE is_published = false";
                        break;
                    case "Completed":
                        sql = "SELECT COUNT(*) as count FROM exams WHERE is_published = true AND end_date < NOW()";
                        break;
                    case "Upcoming":
                        sql = "SELECT COUNT(*) as count FROM exams WHERE is_published = true AND start_date > NOW()";
                        break;
                }
                
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery(sql);
                if (rs.next()) {
                    System.out.println(status + " exams: " + rs.getInt("count"));
                }
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
   
    private void loadDepartments(ComboBox<String> comboBox) {
    try {
        Connection conn = DatabaseConnection.getConnection();
        String sql = "SELECT DISTINCT department FROM users WHERE department IN ('IS', 'IT', 'SE', 'CS', 'DS') AND department IS NOT NULL AND department != '' ORDER BY department";
        
        Statement stmt = conn.createStatement();
        ResultSet rs = stmt.executeQuery(sql);
        
        ObservableList<String> departments = FXCollections.observableArrayList();
        
        
        departments.addAll("IS", "IT", "SE", "CS", "DS");
        
        while (rs.next()) {
            String dept = rs.getString("department");
            if (!departments.contains(dept)) {
                departments.add(dept);
            }
        }
        
        comboBox.setItems(departments);
        
    } catch (SQLException e) {
        e.printStackTrace();
        comboBox.getItems().addAll("IS", "IT", "SE", "CS", "DS");
    }
}

    private void softDeleteExam(Exam exam) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Delete Exam");
        alert.setHeaderText("Delete Exam: " + exam.getExamTitle());
        alert.setContentText("This will hide the exam from the list.\n" +
                            "Existing results will be preserved.\n\n" +
                            "Are you sure?");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                Connection conn = DatabaseConnection.getConnection();
                
                boolean hasDeletedColumn = false;
                try {
                    Statement checkStmt = conn.createStatement();
                    ResultSet checkRs = checkStmt.executeQuery("SHOW COLUMNS FROM exams LIKE 'is_deleted'");
                    hasDeletedColumn = checkRs.next();
                    checkStmt.close();
                } catch (SQLException e) {
                    hasDeletedColumn = false;
                }
                
                String sql;
                if (hasDeletedColumn) {
                    sql = "UPDATE exams SET is_deleted = true, deleted_at = NOW() WHERE exam_id = ?";
                } else {
                    sql = "UPDATE exams SET is_published = false WHERE exam_id = ?";
                }
                
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, exam.getExamId());
                
                int rowsAffected = pstmt.executeUpdate();
                
                if (rowsAffected > 0) {
                    showAlert("Success", "Exam deleted successfully!");
                    TableView<Exam> examsTable = findExamsTableView();
                    if (examsTable != null) {
                        loadAllExams(examsTable);
                    }
                }
                
            } catch (SQLException e) {
                e.printStackTrace();
                showAlert("Error", "Failed to delete exam!");
            }
        }
    }

    private String formatDuration(long seconds) {
        if (seconds < 60) {
            return seconds + " sec";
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
    

    private void downloadReportAsImage(String reportType, String content) {
        try {
            Stage dialog = new Stage();
            dialog.setTitle("Download Report as Image");
            
            VBox root = new VBox(20);
            root.setStyle("-fx-padding: 30; -fx-background-color: white;");
            root.setPrefWidth(500);
            
            Label titleLabel = new Label("📷 Export Report as Image");
            titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
            
            TextArea previewArea = new TextArea(content);
            previewArea.setEditable(false);
            previewArea.setPrefRowCount(10);
            previewArea.setPrefColumnCount(60);
            previewArea.setStyle("-fx-font-family: 'Monospaced'; -fx-font-size: 11px;");
            
            VBox settingsBox = new VBox(10);
            settingsBox.setStyle("-fx-padding: 15; -fx-background-color: #f8f9fa;");
            
            Label settingsLabel = new Label("Image Settings");
            settingsLabel.setStyle("-fx-font-weight: bold;");
            
            ComboBox<String> cmbFormat = new ComboBox<>();
            cmbFormat.getItems().addAll("PNG", "JPG", "GIF");
            cmbFormat.setValue("PNG");
            
            ComboBox<String> cmbQuality = new ComboBox<>();
            cmbQuality.getItems().addAll("High", "Medium", "Low");
            cmbQuality.setValue("High");
            
            CheckBox chkIncludeHeader = new CheckBox("Include header with date/time");
            chkIncludeHeader.setSelected(true);
            
            settingsBox.getChildren().addAll(
                settingsLabel,
                new Separator(),
                new Label("Format:"), cmbFormat,
                new Label("Quality:"), cmbQuality,
                chkIncludeHeader
            );
            
            HBox buttonBox = new HBox(15);
            buttonBox.setAlignment(Pos.CENTER_RIGHT);
            
            Button btnDownload = new Button("📥 Download Image");
            btnDownload.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
            
            Button btnCancel = new Button("Cancel");
            btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
            
            buttonBox.getChildren().addAll(btnCancel, btnDownload);
            
            root.getChildren().addAll(
                titleLabel,
                new Separator(),
                new Label("Report Preview:"),
                previewArea,
                settingsBox,
                buttonBox
            );
            
            btnDownload.setOnAction(e -> {
                saveReportAsImage(content, reportType, cmbFormat.getValue(), 
                                cmbQuality.getValue(), chkIncludeHeader.isSelected());
                dialog.close();
            });
            
            btnCancel.setOnAction(e -> dialog.close());
            
            Scene scene = new Scene(root);
            dialog.setScene(scene);
            dialog.showAndWait();
            
        } catch (Exception ex) {
            ex.printStackTrace();
            showAlert("Error", "Failed to open download dialog: " + ex.getMessage());
        }
    }

    private void saveReportAsImage(String content, String reportType, String format, 
                                  String quality, boolean includeHeader) {
        try {
            VBox imageContent = new VBox(20);
            imageContent.setStyle("-fx-padding: 40; -fx-background-color: white;");
            imageContent.setPrefWidth(800);
            
            if (includeHeader) {
                
                HBox header = new HBox();
                header.setStyle("-fx-padding: 0 0 20 0; -fx-border-color: #3498db; -fx-border-width: 0 0 2 0;");
                
                VBox headerLeft = new VBox(5);
                Label title = new Label("📊 " + reportType);
                title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
                
                Label subtitle = new Label("Generated: " + LocalDateTime.now().format(
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                subtitle.setStyle("-fx-font-size: 12px; -fx-text-fill: #7f8c8d;");
                
                headerLeft.getChildren().addAll(title, subtitle);
                header.getChildren().add(headerLeft);
                imageContent.getChildren().add(header);
            }
            
            TextArea reportText = new TextArea(content);
            reportText.setEditable(false);
            reportText.setWrapText(true);
            reportText.setStyle("-fx-font-family: 'Arial'; -fx-font-size: 12px; " +
                               "-fx-background-color: transparent; -fx-border-color: transparent;");
            
            int lineCount = content.split("\n").length;
            int estimatedHeight = Math.min(Math.max(lineCount * 18, 400), 2000);
            reportText.setPrefHeight(estimatedHeight);
            
            imageContent.getChildren().add(reportText);
            
            if (includeHeader) {
                HBox footer = new HBox();
                footer.setStyle("-fx-padding: 20 0 0 0; -fx-border-color: #eee; -fx-border-width: 1 0 0 0;");
                Label footerLabel = new Label("E-Learning System - Admin Report");
                footerLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: #95a5a6;");
                footer.getChildren().add(footerLabel);
                imageContent.getChildren().add(footer);
            }
            
            Scene scene = new Scene(imageContent);
            
            WritableImage image = imageContent.snapshot(null, null);
            
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Save Report Image");
            fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(format + " Files", "*." + format.toLowerCase())
            );
            
            String fileName = reportType.replaceAll("[^a-zA-Z0-9]", "_") + 
                             "_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + 
                             "." + format.toLowerCase();
            fileChooser.setInitialFileName(fileName);
            
            Stage stage = (Stage) contentArea.getScene().getWindow();
            File file = fileChooser.showSaveDialog(stage);
            
            if (file != null) {
                BufferedImage bufferedImage = SwingFXUtils.fromFXImage(image, null);
                
                if ("JPG".equals(format)) {
                    javax.imageio.ImageWriteParam writeParam = ImageIO.getImageWritersByFormatName("jpg").next().getDefaultWriteParam();
                    if (writeParam.canWriteCompressed()) {
                        writeParam.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
                        switch (quality) {
                            case "High": writeParam.setCompressionQuality(0.9f); break;
                            case "Medium": writeParam.setCompressionQuality(0.7f); break;
                            case "Low": writeParam.setCompressionQuality(0.5f); break;
                        }
                    }
                    
                    javax.imageio.ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
                    try (ImageOutputStream output = ImageIO.createImageOutputStream(file)) {
                        writer.setOutput(output);
                        writer.write(null, new javax.imageio.IIOImage(bufferedImage, null, null), writeParam);
                    }
                    writer.dispose();
                } else {
                    ImageIO.write(bufferedImage, format.toLowerCase(), file);
                }
                
                showAlert("Success", "Report saved as image:\n" + file.getAbsolutePath());
                
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(file.getParentFile());
                }
            }
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to save image: " + e.getMessage());
        }
    }

    private void addUserStatusFilter(HBox header) {
        ComboBox<String> statusFilter = new ComboBox<>();
        statusFilter.getItems().addAll("All", "Active", "Inactive");
        statusFilter.setValue("All");
        statusFilter.setPrefWidth(100);
        
        statusFilter.setOnAction(e -> filterUsersByStatus(statusFilter.getValue()));
        
        
        header.getChildren().add(1, new Label("Status:"));
        header.getChildren().add(2, statusFilter);
    }

    private void filterUsersByStatus(String status) {
        if (status.equals("All")) {
            tblUsers.setItems(allUsers);
        } else {
            ObservableList<User> filteredUsers = FXCollections.observableArrayList();
            boolean activeStatus = status.equals("Active");
            
            for (User user : allUsers) {
                if (user.isActive() == activeStatus) {
                    filteredUsers.add(user);
                }
            }
            tblUsers.setItems(filteredUsers);
        }
    }
    
    private int parseAcademicYear(String academicYearStr) {
        if (academicYearStr == null || academicYearStr.trim().isEmpty()) {
            return 1; 
        }
        
        try {
            
            String yearStr = academicYearStr
                .replace("st", "")
                .replace("nd", "")
                .replace("rd", "")
                .replace("th", "")
                .replace("Year", "")
                .replace("year", "")
                .trim();
            
            return Integer.parseInt(yearStr);
        } catch (NumberFormatException e) {
            return 1; 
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

    private ScrollPane createScrollableForm(VBox formContent, double width, double height) {
        ScrollPane scrollPane = new ScrollPane(formContent);
        scrollPane.setFitToWidth(true);
        scrollPane.setPrefSize(width, height);
        scrollPane.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        scrollPane.setPadding(new Insets(0));
        return scrollPane;
    }

    private void editUserQuick(User user) {
        try {
            Stage dialog = new Stage();
            dialog.setTitle("Quick Edit: " + user.getUsername());
            dialog.initModality(Modality.APPLICATION_MODAL);
            
            VBox root = new VBox(15);
            root.setStyle("-fx-padding: 25; -fx-background-color: white;");
            root.setPrefWidth(400);
            
            Label titleLabel = new Label("✏️ Quick Edit User");
            titleLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
            
            GridPane grid = new GridPane();
            grid.setHgap(15);
            grid.setVgap(10);
            grid.setPadding(new Insets(20));
            
            TextField txtFirstName = new TextField(user.getFirstName());
            txtFirstName.setPromptText("First Name");
            grid.add(new Label("First Name:"), 0, 0);
            grid.add(txtFirstName, 1, 0);
            
            TextField txtLastName = new TextField(user.getLastName());
            txtLastName.setPromptText("Last Name");
            grid.add(new Label("Last Name:"), 0, 1);
            grid.add(txtLastName, 1, 1);
            
            TextField txtEmail = new TextField(user.getEmail());
            txtEmail.setPromptText("Email");
            grid.add(new Label("Email:"), 0, 2);
            grid.add(txtEmail, 1, 2);
            
            ComboBox<String> cmbUserType = new ComboBox<>();
            cmbUserType.getItems().addAll("student", "instructor", "admin");
            cmbUserType.setValue(user.getUserType());
            grid.add(new Label("User Type:"), 0, 3);
            grid.add(cmbUserType, 1, 3);
            
            
            ComboBox<String> cmbDepartment = new ComboBox<>();
            cmbDepartment.getItems().addAll("CS", "SE", "IT", "IC", "DS", "General");
            if (user.getDepartment() != null) {
                cmbDepartment.setValue(user.getDepartment());
            }
            grid.add(new Label("Department:"), 0, 4);
            grid.add(cmbDepartment, 1, 4);
            
            ComboBox<String> cmbAcademicYear = new ComboBox<>();
            cmbAcademicYear.getItems().addAll("1st Year", "2nd Year", "3rd Year", "4th Year", "5th Year");
            int year = user.getAcademicYear();
            String yearStr = switch (year) {
                case 1 -> "1st Year";
                case 2 -> "2nd Year";
                case 3 -> "3rd Year";
                case 4 -> "4th Year";
                case 5 -> "5th Year";
                default -> "1st Year";
            };
            cmbAcademicYear.setValue(yearStr);
            grid.add(new Label("Academic Year:"), 0, 5);
            grid.add(cmbAcademicYear, 1, 5);
            
            CheckBox chkActive = new CheckBox("Active");
            chkActive.setSelected(user.isActive());
            grid.add(new Label("Status:"), 0, 6);
            grid.add(chkActive, 1, 6);
            
            Label lblPasswordNote = new Label("ℹ️  Note: Password can only be changed via 'Reset Credentials'");
            lblPasswordNote.setStyle("-fx-font-size: 11px; -fx-text-fill: #3498db; -fx-wrap-text: true;");
            grid.add(lblPasswordNote, 0, 7, 2, 1);
            
            HBox buttonBox = new HBox(10);
            buttonBox.setAlignment(Pos.CENTER_RIGHT);
            
            Button btnSave = new Button("Save Changes");
            btnSave.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white;");
            
            Button btnCancel = new Button("Cancel");
            btnCancel.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white;");
            
            buttonBox.getChildren().addAll(btnCancel, btnSave);
            
            btnSave.setOnAction(event -> {
                if (saveUser(user, txtFirstName.getText(), txtLastName.getText(),
                           user.getUsername(), txtEmail.getText(), 
                           "", "", cmbUserType.getValue(), 
                           cmbDepartment.getValue(), cmbAcademicYear.getValue(), 
                           chkActive.isSelected())) {
                    dialog.close();
                    loadUserManagement();
                }
            });
            
            btnCancel.setOnAction(event -> dialog.close());
            
            root.getChildren().addAll(
                titleLabel,
                new Separator(),
                grid,
                new Separator(),
                buttonBox
            );
            
            Scene scene = new Scene(root);
            dialog.setScene(scene);
            dialog.showAndWait();
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    } 


    
    private boolean isValidGmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }
        String trimmedEmail = email.trim().toLowerCase();
        
        return trimmedEmail.endsWith("@gmail.com") && 
               trimmedEmail.length() > "@gmail.com".length() &&
               trimmedEmail.indexOf('@') > 0;
    }
}