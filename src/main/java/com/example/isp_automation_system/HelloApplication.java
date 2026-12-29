package com.example.isp_automation_system;

import com.isp.ui.App;
import javafx.application.Application;
import javafx.stage.Stage;


public class HelloApplication extends Application {

    @Override
    public void start(Stage stage) {
        App.start(stage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
