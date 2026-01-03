package com.elearning;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DatabaseConnection {
    private static final String URL = "jdbc:mysql://localhost:3306/elearning_quiz_dbu";
    private static final String USERNAME = "root";
    private static final String PASSWORD = "d23cs33k";
    
    private static Connection connection = null;
    
    public static Connection getConnection() {
        try {
            if (connection == null || connection.isClosed()) {
                Class.forName("com.mysql.cj.jdbc.Driver");
                connection = DriverManager.getConnection(URL, USERNAME, PASSWORD);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return connection;
    }
    
    public static void closeConnection() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    public static List<String> getAllDepartments() {
        List<String> departments = new ArrayList<>();
        try {
            Connection conn = getConnection();
            String sql = "SELECT DISTINCT department FROM users " +
                        "WHERE department IS NOT NULL AND department != '' " +
                        "AND department != 'Faculty' " +
                        "ORDER BY department";
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            
            while (rs.next()) {
                departments.add(rs.getString("department"));
            }
            
            // Add "General" option
            if (!departments.contains("General")) {
                departments.add(0, "General");
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return departments;
    }
    public static String getStudentDepartment(int studentId) {
        try {
            Connection conn = getConnection();
            String sql = "SELECT department FROM users WHERE user_id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                return rs.getString("department");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "General"; // Default
    }
    
 // In DatabaseConnection.java - Add these methods

    public static boolean isInstructorAllowedForDepartment(int instructorId, String department, int academicYear) {
        try {
            Connection conn = getConnection();
            String sql = "SELECT COUNT(*) FROM users WHERE user_id = ? AND department = ? AND academic_year = ? AND user_type = 'instructor'";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, instructorId);
            pstmt.setString(2, department);
            pstmt.setInt(3, academicYear);
            ResultSet rs = pstmt.executeQuery();
            return rs.next() && rs.getInt(1) > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    
    
}
