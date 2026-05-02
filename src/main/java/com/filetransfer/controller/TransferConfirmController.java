package com.filetransfer.controller;

import com.filetransfer.network.TransferProtocol;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.stage.Stage;

public class TransferConfirmController {
    @FXML private Label senderLabel;
    @FXML private Label fileNameLabel;
    @FXML private Label fileSizeLabel;

    private TransferProtocol request;
    private boolean accepted = false;

    public void setRequest(TransferProtocol request) {
        this.request = request;
        senderLabel.setText(request.getSenderName() + " (" + request.getSenderId() + ")");
        fileNameLabel.setText(request.getFileName());
        fileSizeLabel.setText(formatFileSize(request.getFileSize()));
    }

    @FXML
    public void accept() {
        accepted = true;
        close();
    }

    @FXML
    public void decline() {
        accepted = false;
        close();
    }

    private void close() {
        Stage stage = (Stage) senderLabel.getScene().getWindow();
        stage.close();
    }

    public boolean isAccepted() {
        return accepted;
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.2f KB", (double) bytes / 1024);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2f MB", (double) bytes / (1024 * 1024));
        return String.format("%.2f GB", (double) bytes / (1024 * 1024 * 1024));
    }
}
