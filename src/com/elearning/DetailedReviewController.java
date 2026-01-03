package com.elearning;

import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import java.net.URL;
import java.sql.*;
import java.util.ResourceBundle;

public class DetailedReviewController implements Initializable {
    
    @FXML private Label lblExamTitle;
    @FXML private Label lblTotalQuestions;
    @FXML private VBox questionsContainer;
    @FXML private ScrollPane scrollPane;
    
    private int resultId;
    
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        
    }
    
    public void setResultId(int resultId) {
        this.resultId = resultId;
        loadDetailedReview(); 
    }
    
    private void loadDetailedReview() {
    }
    
    @FXML
    private void handleClose() {
        questionsContainer.getScene().getWindow().hide();
    }
}