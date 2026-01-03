package com.elearning;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

public class Validation {
    
    public static boolean isValidEmail(String email) {
        if (email == null || email.trim().isEmpty()) return false;
        
         if (!email.toLowerCase().endsWith("@gmail.com")) {
            return false;
        }
        
        String localPart = email.substring(0, email.indexOf('@'));
        return localPart.equals(localPart.toLowerCase());
    }
     public static boolean isValidEmailOld(String email) {
        String emailRegex = "^[A-Za-z0-9+_.-]+@(.+)$";
        return Pattern.matches(emailRegex, email);
    }
    
   
    public static boolean isValidUsername(String username) {
        if (username == null) return false;
        int length = username.trim().length();
        return length >= 4 && length <= 8;
    }
    
    public static boolean isValidPassword(String password) {
        if (password == null) return false;
        
         int length = password.length();
        if (length < 4 || length > 8) {
            return false;
        }
        
        return password.matches("^[a-zA-Z0-9]+$");
    }
    
     public static boolean isStrongPasswordOld(String password) {
        if (password.length() < 6) return false;
        
        boolean hasUpperCase = !password.equals(password.toLowerCase());
        boolean hasLowerCase = !password.equals(password.toUpperCase());
        boolean hasDigit = password.matches(".*\\d.*");
        
        return hasUpperCase && hasLowerCase && hasDigit;
    }
    
     public static boolean isStrongPassword(String password) {
        return isValidPassword(password);
    }
    
    public static boolean isValidDate(String dateStr, String format) {
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(format);
            LocalDate.parse(dateStr, formatter);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }
     public static boolean isValidDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        return endDate.isAfter(startDate);
    }
    
     public static boolean isValidExamDuration(int duration) {
        return duration > 0 && duration <= 180; 
    }
      public static boolean isValidMarks(int marks, int totalMarks) {
        return marks >= 0 && marks <= totalMarks;
    }
    
 public static boolean isValidGmailEmail(String email) {
     if (email == null || email.trim().isEmpty()) return false;
     
     String emailLower = email.toLowerCase();
     return emailLower.endsWith("@gmail.com") && 
            emailLower.matches("^[a-z0-9._%+-]+@gmail\\.com$");
 }

 public static boolean isValidAcademicYear(int year) {
     return year >= 1 && year <= 6; 
 }

 public static boolean isValidLevel(String level) {
     return level != null && (level.equals("Undergraduate") || 
                            level.equals("Graduate") || 
                            level.equals("PhD"));
 }
}