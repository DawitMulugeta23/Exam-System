package com.elearning;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.beans.value.ObservableValue;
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
    @FXML private TextField txtDepartment;
    @FXML private ComboBox<String> cmbAcademicYear;
    
    // Error labels for real-time validation
    @FXML private Label lblEmailError;
    @FXML private Label lblPasswordError;
    
    @FXML
    public void initialize() {
        cmbUserType.getItems().addAll("student", "instructor");
        
        // Initialize academic year combo box
        cmbAcademicYear.getItems().addAll("1st Year", "2nd Year", "3rd Year", "4th Year", "5th Year");
        cmbAcademicYear.setValue("1st Year");
        
        // Initialize error labels
        lblEmailError.setText("");
        lblEmailError.setStyle("-fx-text-fill: red; -fx-font-size: 11px;");
        
        lblPasswordError.setText("");
        lblPasswordError.setStyle("-fx-text-fill: red; -fx-font-size: 11px;");
        
        // Add real-time validation listeners
        setupRealTimeValidation();
    }
    
    private void setupRealTimeValidation() {
        // Email validation on key release
        txtEmail.textProperty().addListener((ObservableValue<? extends String> observable, 
                                           String oldValue, String newValue) -> {
            validateEmailInRealTime(newValue);
        });
        
        // Password validation on key release
        txtPassword.textProperty().addListener((ObservableValue<? extends String> observable, 
                                              String oldValue, String newValue) -> {
            validatePasswordInRealTime(newValue);
        });
        
        // Confirm password validation on key release
        txtConfirmPassword.textProperty().addListener((ObservableValue<? extends String> observable, 
                                                     String oldValue, String newValue) -> {
            validatePasswordMatchInRealTime();
        });
    }
    
    private void validateEmailInRealTime(String email) {
        String trimmedEmail = email.trim();
        
        if (trimmedEmail.isEmpty()) {
            lblEmailError.setText("");
        } else if (!trimmedEmail.toLowerCase().endsWith("@gmail.com")) {
            lblEmailError.setText("Email must end with @gmail.com");
        } else if (!Validation.isValidEmail(trimmedEmail)) {
            lblEmailError.setText("Invalid email format. Must be lowercase and valid.");
        } else {
            lblEmailError.setText("");
        }
        
        // Also check for @gmail.comb typo
        if (trimmedEmail.toLowerCase().endsWith("@gmail.comb")) {
            lblEmailError.setText("Did you mean @gmail.com?");
        }
    }
    
    private void validatePasswordInRealTime(String password) {
        if (password.isEmpty()) {
            lblPasswordError.setText("");
        } else if (password.length() < 4) {
            lblPasswordError.setText("Password must be at least 4 characters");
        } else if (password.length() > 8) {
            lblPasswordError.setText("Password must be 4-8 characters");
        } else if (!Validation.isValidPassword(password)) {
            lblPasswordError.setText("Only letters and numbers allowed");
        } else {
            lblPasswordError.setText("");
        }
    }
    
    private void validatePasswordMatchInRealTime() {
        String password = txtPassword.getText();
        String confirmPassword = txtConfirmPassword.getText();
        
        if (!confirmPassword.isEmpty() && !password.equals(confirmPassword)) {
            lblPasswordError.setText("Passwords do not match");
        } else if (!confirmPassword.isEmpty() && password.equals(confirmPassword)) {
            if (Validation.isValidPassword(password) && password.length() >= 4 && password.length() <= 8) {
                lblPasswordError.setText("");
            }
        }
    }
    
    @FXML
    private void handleRegister() {
        // Clear previous real-time error messages
        lblEmailError.setText("");
        lblPasswordError.setText("");
        
        // Validate inputs
        String department = txtDepartment.getText().trim();
        if (department.isEmpty()) {
            lblMessage.setText("Department is required!");
            return;
        }
        
        // Validate academic year
        if (cmbAcademicYear.getValue() == null) {
            lblMessage.setText("Please select academic year!");
            return;
        }
        
        // Perform final email validation
        String email = txtEmail.getText().trim();
        if (!email.toLowerCase().endsWith("@gmail.com")) {
            lblEmailError.setText("Email must end with @gmail.com");
            lblMessage.setText("Please fix email error!");
            return;
        }
        
        if (!Validation.isValidEmail(email)) {
            lblEmailError.setText("Email must be a valid @gmail.com address!");
            lblMessage.setText("Please fix email error!");
            return;
        }
        
        // Perform final password validation
        String password = txtPassword.getText();
        if (password.length() < 4) {
            lblPasswordError.setText("Password must be at least 4 characters");
            lblMessage.setText("Please fix password error!");
            return;
        }
        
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
            
            // Parse academic year
            String academicYearStr = cmbAcademicYear.getValue();
            int academicYear = parseAcademicYear(academicYearStr);
            
            // Insert new user
            String insertSql = "INSERT INTO users (username, password, email, first_name, last_name, user_type, department, academic_year) " +
                              "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(insertSql);
            pstmt.setString(1, txtUsername.getText());
            pstmt.setString(2, txtPassword.getText()); // Hash in production
            pstmt.setString(3, txtEmail.getText());
            pstmt.setString(4, txtFirstName.getText());
            pstmt.setString(5, txtLastName.getText());
            pstmt.setString(6, cmbUserType.getValue());
            pstmt.setString(7, txtDepartment.getText().trim());
            pstmt.setInt(8, academicYear);  // Add academic year
            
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
        } catch (NumberFormatException e) {
            lblMessage.setText("Invalid academic year format!");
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
        String academicYear = cmbAcademicYear.getValue();
        
        // Check empty fields
        if (firstName.isEmpty() || lastName.isEmpty() || username.isEmpty() || 
            email.isEmpty() || password.isEmpty() || userType == null || 
            academicYear == null) {
            lblMessage.setText("Please fill all fields including academic year!");
            return false;
        }
        
        // Final email validation check
        if (!Validation.isValidEmail(email)) {
            lblEmailError.setText("Email must be @gmail.com and lowercase!");
            lblMessage.setText("Please fix email error!");
            return false;
        }
        
        // Validate username
        if (!Validation.isValidUsername(username)) {
            lblMessage.setText("Username must be 4-8 characters!");
            return false;
        }
        
        // Final password validation check
        if (!Validation.isValidPassword(password)) {
            lblPasswordError.setText("Password must be 4-8 characters (letters/numbers only)!");
            lblMessage.setText("Please fix password error!");
            return false;
        }
        
        // Check password match
        if (!password.equals(confirmPassword)) {
            lblPasswordError.setText("Passwords do not match!");
            lblMessage.setText("Passwords do not match!");
            return false;
        }
        
        return true;
    }
    
    private int parseAcademicYear(String academicYearStr) {
        // Remove ordinal suffix and "Year" text, then parse to integer
        String yearStr = academicYearStr
            .replace("st", "")
            .replace("nd", "")
            .replace("rd", "")
            .replace("th", "")
            .replace(" Year", "")
            .trim();
        return Integer.parseInt(yearStr);
    }
    
    private void clearFields() {
        txtFirstName.clear();
        txtLastName.clear();
        txtUsername.clear();
        txtEmail.clear();
        txtPassword.clear();
        txtConfirmPassword.clear();
        cmbUserType.getSelectionModel().clearSelection();
        txtDepartment.clear();
        cmbAcademicYear.setValue("1st Year");
        
        // Clear error labels
        lblEmailError.setText("");
        lblPasswordError.setText("");
        lblMessage.setText("");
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