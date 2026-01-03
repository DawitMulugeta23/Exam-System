package com.elearning;

public class AnswerEvaluation {
    private int questionId;
    private Character studentAnswer;
    private char correctAnswer;
    private int marks;
    private int earnedMarks;
    private boolean isCorrect;
    
    public int getQuestionId() { return questionId; }
    public void setQuestionId(int questionId) { this.questionId = questionId; }
    
    public Character getStudentAnswer() { return studentAnswer; }
    public void setStudentAnswer(Character studentAnswer) { this.studentAnswer = studentAnswer; }
    
    public char getCorrectAnswer() { return correctAnswer; }
    public void setCorrectAnswer(char correctAnswer) { this.correctAnswer = correctAnswer; }
    
    public int getMarks() { return marks; }
    public void setMarks(int marks) { this.marks = marks; }
    
    public int getEarnedMarks() { return earnedMarks; }
    public void setEarnedMarks(int earnedMarks) { this.earnedMarks = earnedMarks; }
    
    public boolean isCorrect() { return isCorrect; }
    public void setCorrect(boolean correct) { isCorrect = correct; }
}