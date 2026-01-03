package com.elearning;

public class Student extends User {
    private String enrollmentDate;
    
    public Student() {
        super();
    }
    
    public String getEnrollmentDate() { return enrollmentDate; }
    public void setEnrollmentDate(String enrollmentDate) { 
        this.enrollmentDate = enrollmentDate; 
    }
}