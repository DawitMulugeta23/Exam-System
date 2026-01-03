package com.elearning;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {
    
    @Override
    public void start(Stage primaryStage) {
        try {
            // Load login screen - FIXED PATH
            Parent root = FXMLLoader.load(getClass().getResource("Login.fxml"));
            
            // Set up stage
            primaryStage.setTitle("E-Learning Quiz System");
            primaryStage.setScene(new Scene(root, 600, 600));
            primaryStage.setMinWidth(600);
            primaryStage.setMinHeight(400);
            primaryStage.show();
            
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Error loading FXML: " + e.getMessage());
            
            // Show error dialog
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
                javafx.scene.control.Alert.AlertType.ERROR);
            alert.setTitle("Error");
            alert.setHeaderText("Failed to load application");
            alert.setContentText("Error: " + e.getMessage());
            alert.showAndWait();
        }
    }
    
    public static void main(String[] args) {
        System.out.println("Starting application...");
        launch(args);
    }
}