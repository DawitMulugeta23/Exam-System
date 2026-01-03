package com.elearning;

import java.time.LocalDateTime;

public class User {
    private int userId;
    private String username;
    private String password;
    private String email;
    private String firstName;
    private String lastName;
    private String userType;
    private LocalDateTime createdAt;
    private boolean isActive;
    private String department;
    private int academicYear;
    
    // Constructor, Getters and Setters
    public User() {}
    
    public User(int userId, String username, String email, String firstName, 
            String lastName, String userType, String department) {
    this.userId = userId;
    this.username = username;
    this.email = email;
    this.firstName = firstName;
    this.lastName = lastName;
    this.userType = userType;
    this.department = department;
    
    }

    
    // Add all getters and setters here...
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    public int getAcademicYear() { return academicYear;}
    public void setAcademicYear(int academicYear) {this.academicYear = academicYear;}
    
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    
    public String getUserType() { return userType; }
    public void setUserType(String userType) { this.userType = userType; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public String getDepartment() {return department;}
    public void setDepartment(String department) {this.department = department;}
    
    
    
    public String getFullName() {
        if (firstName != null && lastName != null) {
            return firstName + " " + lastName;
        } else if (firstName != null) {
            return firstName;
        } else if (lastName != null) {
            return lastName;
        } else {
            return username != null ? username : "Unknown User";
        }
    }
}