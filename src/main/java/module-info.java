module com.example.isp_automation_system {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires mysql.connector.j;
    requires org.kordamp.ikonli.core;
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.ikonli.materialdesign2;

    opens com.example.isp_automation_system to javafx.fxml;
    opens com.isp.db;
    exports com.example.isp_automation_system;
    exports com.isp;
    exports com.isp.model;
    exports com.isp.db;
    exports com.isp.dao;
    exports com.isp.security;
    exports com.isp.service;
    exports com.isp.ui;
    exports com.isp.ui.components;
    exports com.isp.ui.pages;
}
