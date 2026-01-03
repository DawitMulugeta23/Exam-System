package com.elearning;

import java.time.LocalDateTime;

public class Result {
    private int resultId;
    private int studentId;
    private int examId;
    private String examTitle;
    private double score;
    private int totalMarks;
    private double percentage;
    private String status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private int timeTakenSeconds;
    
    public Result() {}
    
    public Result(int resultId, String examTitle, double score, double percentage, String status) {
        this.resultId = resultId;
        this.examTitle = examTitle;
        this.score = score;
        this.percentage = percentage;
        this.status = status;
    }
    
    public int getResultId() { 
        return resultId; 
    }
    
    public void setResultId(int resultId) { 
        this.resultId = resultId; 
    }
    
    public int getStudentId() { 
        return studentId; 
    }
    
    public void setStudentId(int studentId) { 
        this.studentId = studentId; 
    }
    
    public int getExamId() { 
        return examId; 
    }
    
    public void setExamId(int examId) { 
        this.examId = examId; 
    }
    
    public String getExamTitle() { 
        return examTitle; 
    }
    
    public void setExamTitle(String examTitle) { 
        this.examTitle = examTitle; 
    }
    
    public double getScore() { 
        return score; 
    }
    
    public void setScore(double score) { 
        this.score = score; 
    }
    
    public int getTotalMarks() { 
        return totalMarks; 
    }
    
    public void setTotalMarks(int totalMarks) { 
        this.totalMarks = totalMarks; 
    }
    
    public double getPercentage() { 
        return percentage; 
    }
    
    public void setPercentage(double percentage) { 
        this.percentage = percentage; 
    }
    
    public String getStatus() { 
        return status; 
    }
    
    public void setStatus(String status) { 
        this.status = status; 
    }
    
    public LocalDateTime getStartTime() { 
        return startTime; 
    }
    
    public void setStartTime(LocalDateTime startTime) { 
        this.startTime = startTime; 
    }
    
    public LocalDateTime getEndTime() { 
        return endTime; 
    }
    
    public void setEndTime(LocalDateTime endTime) { 
        this.endTime = endTime; 
    }
    
    public int getTimeTakenSeconds() { 
        return timeTakenSeconds; 
    }
    
    public void setTimeTakenSeconds(int timeTakenSeconds) { 
        this.timeTakenSeconds = timeTakenSeconds; 
    }
    
    public boolean isPassed() {
        return "Pass".equalsIgnoreCase(status);
    }
    
    public String getFormattedScore() {
        return String.format("%.2f / %d", score, totalMarks);
    }
    
    public String getFormattedPercentage() {
        return String.format("%.2f%%", percentage);
    }
    
    public String getFormattedTimeTaken() {
        if (timeTakenSeconds < 60) {
            return timeTakenSeconds + " seconds";
        } else if (timeTakenSeconds < 3600) {
            int minutes = timeTakenSeconds / 60;
            int seconds = timeTakenSeconds % 60;
            return minutes + " min " + seconds + " sec";
        } else {
            int hours = timeTakenSeconds / 3600;
            int minutes = (timeTakenSeconds % 3600) / 60;
            return hours + " hr " + minutes + " min";
        }
    }
}