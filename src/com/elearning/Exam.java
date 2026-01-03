package com.elearning;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Exam {
    private int examId;
    private String examTitle;
    private int instructorId;
    private int durationMinutes;
    private int totalMarks;
    private int passingMarks;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private boolean isPublished;
    private LocalDateTime createdAt;
    private String department;
    private List<String> departments;
    private boolean isDeleted;
    private boolean isActive;
    private int academicYear = 1;
    private List<String> assignedDepartments = new ArrayList<>();
    
    public Exam() {}
    
    public List<String> getAssignedDepartments() {
        return assignedDepartments;
    }
    public void setAssignedDepartments(List<String> assignedDepartments) {
        this.assignedDepartments = assignedDepartments;
    }

    public String getAssignedDepartmentsDisplay() {
        if (assignedDepartments == null || assignedDepartments.isEmpty()) {
            return "General";}return String.join(", ", assignedDepartments);
    }
    public int getAcademicYear() {return academicYear;}
    
    public void setAcademicYear(int academicYear) {
        this.academicYear = academicYear;
    }
    
    public int getExamId() { return examId; }
    public void setExamId(int examId) { this.examId = examId; }
    
    public String getExamTitle() { return examTitle; }
    public void setExamTitle(String examTitle) { this.examTitle = examTitle; }
    
    public int getInstructorId() { return instructorId; }
    public void setInstructorId(int instructorId) { this.instructorId = instructorId; }
    
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    
    public int getTotalMarks() { return totalMarks; }
    public void setTotalMarks(int totalMarks) { this.totalMarks = totalMarks; }
    
    public int getPassingMarks() { return passingMarks; }
    public void setPassingMarks(int passingMarks) { this.passingMarks = passingMarks; }
    
    public boolean isActive() {
        return isActive;
    }
    
    public void setActive(boolean active) {
        isActive = active;
    }
    
    public boolean isDeleted() { return isDeleted; }
    public void setDeleted(boolean deleted) { isDeleted = deleted; }
    
    
    public LocalDateTime getStartDate() { return startDate; }
    public void setStartDate(LocalDateTime startDate) { this.startDate = startDate; }
    
    public LocalDateTime getEndDate() { return endDate; }
    public void setEndDate(LocalDateTime endDate) { this.endDate = endDate; }
    
    public boolean isPublished() { return isPublished; }
    public void setPublished(boolean published) { isPublished = published; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    
    public List<String> getDepartments() { return departments; }
    public void setDepartments(List<String> departments) { this.departments = departments; }
    
}