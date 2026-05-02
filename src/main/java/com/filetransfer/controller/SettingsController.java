package com.filetransfer.controller;

import com.filetransfer.MainApp;
import com.filetransfer.dao.AppConfigDao;
import com.filetransfer.entity.AppConfig;

import javafx.fxml.FXML;
import javafx.scene.control.TextField;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;

import java.io.File;

public class SettingsController {
    @FXML private TextField nicknameField;
    @FXML private TextField transferPortField;
    @FXML private TextField broadcastPortField;
    @FXML private TextField downloadPathField;
    @FXML private TextField maxConcurrentField;

    private MainApp mainApp;
    private AppConfigDao configDao = new AppConfigDao();
    private boolean saved = false;

    public void setMainApp(MainApp mainApp) {
        this.mainApp = mainApp;
        AppConfig config = mainApp.getConfig();
        
        nicknameField.setText(config.getNickname());
        transferPortField.setText(String.valueOf(config.getTransferPort()));
        broadcastPortField.setText(String.valueOf(config.getBroadcastPort()));
        downloadPathField.setText(config.getDownloadPath());
        maxConcurrentField.setText(String.valueOf(config.getMaxConcurrentTransfers()));
    }

    @FXML
    public void browseDownloadPath() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("选择下载路径");
        File current = new File(downloadPathField.getText());
        if (current.exists()) {
            chooser.setInitialDirectory(current);
        }
        
        File selected = chooser.showDialog(downloadPathField.getScene().getWindow());
        if (selected != null) {
            downloadPathField.setText(selected.getAbsolutePath());
        }
    }

    @FXML
    public void save() {
        try {
            AppConfig config = mainApp.getConfig();
            config.setNickname(nicknameField.getText().trim());
            config.setTransferPort(Integer.parseInt(transferPortField.getText().trim()));
            config.setBroadcastPort(Integer.parseInt(broadcastPortField.getText().trim()));
            config.setDownloadPath(downloadPathField.getText().trim());
            config.setMaxConcurrentTransfers(Integer.parseInt(maxConcurrentField.getText().trim()));
            
            configDao.updateConfig(config);
            saved = true;
            
            close();
        } catch (NumberFormatException e) {
            showError("端口号和并发数必须是有效的数字");
        }
    }

    @FXML
    public void cancel() {
        close();
    }

    private void close() {
        Stage stage = (Stage) nicknameField.getScene().getWindow();
        stage.close();
    }

    private void showError(String message) {
        javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
        alert.setTitle("错误");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public boolean isSaved() {
        return saved;
    }
}
