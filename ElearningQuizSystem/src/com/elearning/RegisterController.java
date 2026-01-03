package com.elearning;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import java.sql.*;

public class RegisterController {
    
    @FXML private TextField txtFirstName;
    @FXML private TextField txtLastName;
    @FXML private TextField txtUsername;
    @FXML private TextField txtEmail;
    @FXML private PasswordField txtPassword;
    @FXML private PasswordField txtConfirmPassword;
    @FXML private ComboBox<String> cmbUserType;
    @FXML private Button btnRegister;
    @FXML private Button btnBack;
    @FXML private Label lblMessage;
    
    @FXML
    public void initialize() {
        cmbUserType.getItems().addAll("student", "instructor");
    }
    
    @FXML
    private void handleRegister() {
        // Validate inputs
        if (!validateInputs()) {
            return;
        }
        
        try {
            Connection conn = DatabaseConnection.getConnection();
            
            // Check if username exists
            String checkSql = "SELECT COUNT(*) FROM users WHERE username = ? OR email = ?";
            PreparedStatement checkStmt = conn.prepareStatement(checkSql);
            checkStmt.setString(1, txtUsername.getText());
            checkStmt.setString(2, txtEmail.getText());
            ResultSet rs = checkStmt.executeQuery();
            
            if (rs.next() && rs.getInt(1) > 0) {
                lblMessage.setText("Username or email already exists!");
                return;
            }
            
            // Insert new user
            String insertSql = "INSERT INTO users (username, password, email, first_name, last_name, user_type) " +
                              "VALUES (?, ?, ?, ?, ?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(insertSql);
            pstmt.setString(1, txtUsername.getText());
            pstmt.setString(2, txtPassword.getText()); // Hash in production
            pstmt.setString(3, txtEmail.getText());
            pstmt.setString(4, txtFirstName.getText());
            pstmt.setString(5, txtLastName.getText());
            pstmt.setString(6, cmbUserType.getValue());
            
            int rowsAffected = pstmt.executeUpdate();
            
            if (rowsAffected > 0) {
                lblMessage.setText("Registration successful! You can now login.");
                lblMessage.setStyle("-fx-text-fill: green;");
                
                // Clear fields
                clearFields();
                
                // Auto switch to login after 2 seconds
                new Thread(() -> {
                    try {
                        Thread.sleep(2000);
                        javafx.application.Platform.runLater(this::handleBack);
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                }).start();
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
            lblMessage.setText("Registration failed! Database error.");
        }
    }
    
    private boolean validateInputs() {
        String firstName = txtFirstName.getText().trim();
        String lastName = txtLastName.getText().trim();
        String username = txtUsername.getText().trim();
        String email = txtEmail.getText().trim();
        String password = txtPassword.getText();
        String confirmPassword = txtConfirmPassword.getText();
        String userType = cmbUserType.getValue();
        
        // Check empty fields
        if (firstName.isEmpty() || lastName.isEmpty() || username.isEmpty() || 
            email.isEmpty() || password.isEmpty() || userType == null) {
            lblMessage.setText("Please fill all fields!");
            return false;
        }
        
        // Validate email
        if (!Validation.isValidEmail(email)) {
            lblMessage.setText("Invalid email format!");
            return false;
        }
        
        // Validate password strength
        if (!Validation.isStrongPassword(password)) {
            lblMessage.setText("Password must be at least 6 characters with uppercase, lowercase and numbers!");
            return false;
        }
        
        // Check password match
        if (!password.equals(confirmPassword)) {
            lblMessage.setText("Passwords do not match!");
            return false;
        }
        
        // Validate username
        if (username.length() < 3) {
            lblMessage.setText("Username must be at least 3 characters!");
            return false;
        }
        
        return true;
    }
    
    private void clearFields() {
        txtFirstName.clear();
        txtLastName.clear();
        txtUsername.clear();
        txtEmail.clear();
        txtPassword.clear();
        txtConfirmPassword.clear();
        cmbUserType.getSelectionModel().clearSelection();
    }
    
    @FXML
    private void handleBack() {
        try {
            Stage stage = (Stage) btnBack.getScene().getWindow();
            Parent root = FXMLLoader.load(getClass().getResource("/fxml/Login.fxml"));
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle("Login");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}