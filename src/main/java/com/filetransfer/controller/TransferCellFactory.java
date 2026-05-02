package com.filetransfer.controller;

import com.filetransfer.model.TransferViewModel;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Callback;

public class TransferCellFactory implements Callback<ListView<TransferViewModel>, ListCell<TransferViewModel>> {

    @Override
    public ListCell<TransferViewModel> call(ListView<TransferViewModel> param) {
        return new TransferListCell();
    }

    private static class TransferListCell extends ListCell<TransferViewModel> {
        private VBox container;
        private HBox topRow;
        private Label fileNameLabel;
        private Label statusLabel;
        private ProgressBar progressBar;
        private HBox infoRow;
        private Label progressLabel;
        private Label speedLabel;
        private Label remainingLabel;
        private HBox buttonRow;
        private Button pauseResumeBtn;
        private Button cancelBtn;

        public TransferListCell() {
            createUI();
        }

        private void createUI() {
            container = new VBox(5);
            container.setPadding(new Insets(5));
            container.setStyle("-fx-border-color: #e0e0e0; -fx-border-radius: 5; -fx-background-color: #fafafa;");
            
            topRow = new HBox(10);
            topRow.setAlignment(Pos.CENTER_LEFT);
            
            fileNameLabel = new Label();
            fileNameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
            
            statusLabel = new Label();
            statusLabel.setStyle("-fx-font-size: 11px;");
            
            HBox.setHgrow(fileNameLabel, Priority.ALWAYS);
            topRow.getChildren().addAll(fileNameLabel, statusLabel);
            
            progressBar = new ProgressBar(0);
            progressBar.setMaxWidth(Double.MAX_VALUE);
            
            infoRow = new HBox(20);
            infoRow.setAlignment(Pos.CENTER_LEFT);
            
            progressLabel = new Label();
            speedLabel = new Label();
            remainingLabel = new Label();
            
            infoRow.getChildren().addAll(progressLabel, speedLabel, remainingLabel);
            
            buttonRow = new HBox(10);
            buttonRow.setAlignment(Pos.CENTER_RIGHT);
            
            pauseResumeBtn = new Button("暂停");
            cancelBtn = new Button("取消");
            
            buttonRow.getChildren().addAll(pauseResumeBtn, cancelBtn);
            
            container.getChildren().addAll(topRow, progressBar, infoRow, buttonRow);
        }

        @Override
        protected void updateItem(TransferViewModel item, boolean empty) {
            super.updateItem(item, empty);
            
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            
            fileNameLabel.setText(item.getFileName() + " (" + item.getDirection() + ")");
            statusLabel.setText(item.getStatusStr());
            
            double progress = item.getProgress() / 100.0;
            progressBar.setProgress(progress);
            
            progressLabel.setText(String.format("%.1f%%", item.getProgress()));
            speedLabel.setText(item.getSpeedStr());
            remainingLabel.setText("剩余: " + item.getRemainingTime());
            
            updateButtonStates(item);
            
            pauseResumeBtn.setOnAction(e -> {
                if (MainController.getInstance() != null) {
                    MainController.getInstance().togglePauseResume(item);
                }
            });
            
            cancelBtn.setOnAction(e -> {
                if (MainController.getInstance() != null) {
                    MainController.getInstance().cancelTransfer(item);
                }
            });
            
            setGraphic(container);
        }

        private void updateButtonStates(TransferViewModel item) {
            switch (item.getStatus()) {
                case TRANSFERRING:
                    pauseResumeBtn.setText("暂停");
                    pauseResumeBtn.setDisable(false);
                    cancelBtn.setDisable(false);
                    break;
                case PAUSED:
                    pauseResumeBtn.setText("继续");
                    pauseResumeBtn.setDisable(false);
                    cancelBtn.setDisable(false);
                    break;
                case PENDING:
                    pauseResumeBtn.setText("暂停");
                    pauseResumeBtn.setDisable(true);
                    cancelBtn.setDisable(false);
                    break;
                default:
                    pauseResumeBtn.setDisable(true);
                    cancelBtn.setDisable(true);
                    break;
            }
        }
    }
}
