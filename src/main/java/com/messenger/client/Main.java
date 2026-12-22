package com.messenger.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.io.IOException;

public class Main extends Application {

    @Override
    public void start(Stage stage) throws IOException {

        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/fxml/auth-view.fxml")
        );

        Parent root = loader.load();

        Scene scene = new Scene(root, 900, 600);

        scene.getStylesheets().addAll(
                getClass().getResource("/css/common.css").toExternalForm(),
                getClass().getResource("/css/window-chrome.css").toExternalForm(),
                getClass().getResource("/css/auth.css").toExternalForm()
        );

        stage.initStyle(StageStyle.UNDECORATED);
        stage.setTitle("ACS Messenger");
        stage.setScene(scene);

        stage.setMinWidth(700);
        stage.setMinHeight(500);

        stage.show();
        stage.centerOnScreen();
    }

    public static void main(String[] args) {
        launch(args);
    }
}