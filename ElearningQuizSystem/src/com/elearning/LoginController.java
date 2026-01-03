package com.elearning;

import javafx.fxml.FXML;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import java.sql.*;

public class LoginController {
    
    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private Button btnLogin;
    @FXML private Label lblMessage;
    @FXML private Button btnRegister;
    
    @FXML
    public void initialize() {
        System.out.println("LoginController initialized!");
        
        btnLogin.setOnAction(event -> {
            handleLogin();
        });
    }
    
    @FXML
    private void handleLogin() {
        String username = txtUsername.getText().trim();
        String password = txtPassword.getText();
        
        if (username.isEmpty() || password.isEmpty()) {
            lblMessage.setText("Please enter username and password!");
            lblMessage.setStyle("-fx-text-fill: red;");
            return;
        }
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            String sql = "SELECT * FROM users WHERE username = ? AND password = ? AND is_active = true";
            
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, username);
            pstmt.setString(2, password); // In production, use hashed passwords
            
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                // Create user object
                User user = new User();
                user.setUserId(rs.getInt("user_id"));
                user.setUsername(rs.getString("username"));
                user.setEmail(rs.getString("email"));
                user.setFirstName(rs.getString("first_name"));
                user.setLastName(rs.getString("last_name"));
                user.setUserType(rs.getString("user_type"));
                user.setActive(rs.getBoolean("is_active"));
                
                // Start session
                SessionManager session = SessionManager.getInstance();
                session.startSession(user);
                
                // Log login attempt (optional)
                logLoginAttempt(user.getUserId(), "SUCCESS");
                
                // Navigate to appropriate dashboard based on user type
                navigateToDashboard(user.getUserType());
                
            } else {
                lblMessage.setText("Invalid username or password!");
                lblMessage.setStyle("-fx-text-fill: red;");
                logLoginAttempt(-1, "FAILED - Invalid credentials for: " + username);
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            lblMessage.setText("Database error! Please try again.");
            lblMessage.setStyle("-fx-text-fill: red;");
        }
    }
    
    private void navigateToDashboard(String userType) {
        try {
            String fxmlFile = "";
            String title = "";
            
            switch (userType.toLowerCase()) {
                case "admin":
                    fxmlFile = "AdminDashboard.fxml";
                    title = "Admin Dashboard";
                    break;
                case "instructor":
                    fxmlFile = "InstructorDashboard.fxml";
                    title = "Instructor Dashboard";
                    break;
                case "student":
                    fxmlFile = "StudentDasboard.fxml";
                    title = "Student Dashboard";
                    break;
                default:
                    lblMessage.setText("Unknown user type!");
                    return;
            }
            
            // Load the appropriate dashboard
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlFile));
            Parent root = loader.load();
            
            Stage stage = (Stage) btnLogin.getScene().getWindow();
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle(title);
            stage.centerOnScreen();
            
        } catch (Exception e) {
            e.printStackTrace();
            lblMessage.setText("Error loading dashboard!");
        }
    }
    
    private void logLoginAttempt(int userId, String status) {
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            // Use NULL for userId when authentication fails
            if (userId == -1) {
                String sql = "INSERT INTO login_attempts (user_id, attempt_time, status, ip_address) " +
                            "VALUES (NULL, NOW(), ?, '127.0.0.1')";
                
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setString(1, status);
                pstmt.executeUpdate();
            } else {
                String sql = "INSERT INTO login_attempts (user_id, attempt_time, status, ip_address) " +
                            "VALUES (?, NOW(), ?, '127.0.0.1')";
                
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, userId);
                pstmt.setString(2, status);
                pstmt.executeUpdate();
            }
            
        } catch (SQLException e) {
            System.err.println("Failed to log login attempt: " + e.getMessage());
        }
    }
    
    @FXML
    private void handleRegister() {
        try {
            Stage stage = (Stage) btnLogin.getScene().getWindow();
            Parent root = FXMLLoader.load(getClass().getResource("Register.fxml"));
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle("User Registration");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}