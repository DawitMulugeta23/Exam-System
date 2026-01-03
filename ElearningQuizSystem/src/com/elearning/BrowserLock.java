package com.elearning;

import javafx.stage.Stage;
import javafx.stage.Modality;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.geometry.Pos;

public class BrowserLock {
    
    public static void lockExamWindow(Stage primaryStage) {
        // Set window to always on top during exam
        primaryStage.setAlwaysOnTop(true);
        
        // Prevent minimizing
        primaryStage.iconifiedProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal) {
                primaryStage.setIconified(false);
                showWarning("Exam is in progress! You cannot minimize the window.");
            }
        });
        
        // Track focus loss
        primaryStage.focusedProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal && SessionManager.getInstance().getSessionData("examInProgress") != null) {
                showWarning("Stay on exam window! Switching applications may be reported.");
                primaryStage.requestFocus();
            }
        });
    }
    
    public static void unlockExamWindow(Stage primaryStage) {
        primaryStage.setAlwaysOnTop(false);
    }
    
    private static void showWarning(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Exam Warning");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    
    public static void showFullScreenLock(Stage stage) {
        Stage lockStage = new Stage();
        lockStage.initModality(Modality.APPLICATION_MODAL);
        lockStage.setFullScreen(true);
        lockStage.setFullScreenExitHint("");
        lockStage.setTitle("Exam in Progress");
        
        Label warningLabel = new Label("EXAM IN PROGRESS\nDo not switch windows or tabs\nReturn to exam immediately!");
        warningLabel.setStyle("-fx-font-size: 24px; -fx-text-fill: red; -fx-font-weight: bold;");
        warningLabel.setAlignment(Pos.CENTER);
        
        VBox root = new VBox(warningLabel);
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: black;");
        
        Scene scene = new Scene(root, 800, 600);
        lockStage.setScene(scene);
        lockStage.show();
    }
}