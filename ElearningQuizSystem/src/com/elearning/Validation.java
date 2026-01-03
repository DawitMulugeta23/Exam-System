package com.elearning;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

public class Validation {
    
    // Email validation
    public static boolean isValidEmail(String email) {
        String emailRegex = "^[A-Za-z0-9+_.-]+@(.+)$";
        return Pattern.matches(emailRegex, email);
    }
    
    // Date validation
    public static boolean isValidDate(String dateStr, String format) {
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(format);
            LocalDate.parse(dateStr, formatter);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }
    
    // Date range validation
    public static boolean isValidDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        return endDate.isAfter(startDate);
    }
    
    // Password strength validation
    public static boolean isStrongPassword(String password) {
        if (password.length() < 6) return false;
        
        boolean hasUpperCase = !password.equals(password.toLowerCase());
        boolean hasLowerCase = !password.equals(password.toUpperCase());
        boolean hasDigit = password.matches(".*\\d.*");
        
        return hasUpperCase && hasLowerCase && hasDigit;
    }
    
    // Exam duration validation
    public static boolean isValidExamDuration(int duration) {
        return duration > 0 && duration <= 180; // Max 3 hours
    }
    
    // Marks validation
    public static boolean isValidMarks(int marks, int totalMarks) {
        return marks >= 0 && marks <= totalMarks;
    }
}