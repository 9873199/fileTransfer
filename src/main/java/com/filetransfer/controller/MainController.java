package com.filetransfer.controller;

import com.filetransfer.MainApp;
import com.filetransfer.dao.ChatMessageDao;
import com.filetransfer.dao.TransferRecordDao;
import com.filetransfer.entity.ChatMessage;
import com.filetransfer.entity.TransferRecord;
import com.filetransfer.entity.User;
import com.filetransfer.model.ChatMessageViewModel;
import com.filetransfer.model.TransferViewModel;
import com.filetransfer.network.ChatService;
import com.filetransfer.network.DiscoveryService;
import com.filetransfer.network.TransferListener;
import com.filetransfer.network.TransferManager;
import com.filetransfer.network.TransferProtocol;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class MainController {
    private static MainController instance;

    @FXML private Label statusLabel;
    @FXML private Label bottomStatusLabel;
    @FXML private Label nicknameLabel;
    @FXML private Label currentChatUserLabel;
    
    @FXML private ListView<User> userListView;
    @FXML private TextArea chatArea;
    @FXML private TextField chatInputField;
    @FXML private ListView<TransferViewModel> transferListView;
    @FXML private TableView<TransferViewModel> historyTableView;

    private MainApp mainApp;
    private DiscoveryService discoveryService;
    private TransferManager transferManager;
    private ChatService chatService;
    
    private ObservableList<User> userList = FXCollections.observableArrayList();
    private ObservableList<TransferViewModel> activeTransfers = FXCollections.observableArrayList();
    private ObservableList<TransferViewModel> transferHistory = FXCollections.observableArrayList();
    
    private User currentChatUser;
    private Map<String, TransferViewModel> activeTransferMap = new ConcurrentHashMap<>();
    
    private ChatMessageDao chatMessageDao = new ChatMessageDao();
    private TransferRecordDao transferRecordDao = new TransferRecordDao();

    public static MainController getInstance() {
        return instance;
    }

    public void setMainApp(MainApp mainApp) {
        this.mainApp = mainApp;
        this.discoveryService = mainApp.getDiscoveryService();
        this.transferManager = mainApp.getTransferManager();
        this.chatService = mainApp.getChatService();
        
        nicknameLabel.setText("昵称: " + mainApp.getConfig().getNickname());
        statusLabel.setText("就绪 - 正在监听端口: " + mainApp.getConfig().getTransferPort());
        
        setupListeners();
        loadTransferHistory();
    }

    @FXML
    public void initialize() {
        instance = this;
        
        userListView.setItems(userList);
        userListView.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(User item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.getNickname() + " (" + item.getIpAddress() + ")");
                }
            }
        });
        
        ContextMenu userContextMenu = new ContextMenu();
        MenuItem sendFileItem = new MenuItem("发送文件");
        sendFileItem.setOnAction(e -> sendFileToSelected());
        MenuItem sendFolderItem = new MenuItem("发送文件夹");
        sendFolderItem.setOnAction(e -> sendFolderToSelected());
        MenuItem chatItem = new MenuItem("聊天");
        chatItem.setOnAction(e -> openChatWithSelected());
        userContextMenu.getItems().addAll(sendFileItem, sendFolderItem, chatItem);
        
        userListView.setContextMenu(userContextMenu);
        
        userListView.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.SECONDARY) {
                User selected = userListView.getSelectionModel().getSelectedItem();
                if (selected != null) {
                    userContextMenu.show(userListView, event.getScreenX(), event.getScreenY());
                }
            }
        });
        
        userListView.getSelectionModel().selectedItemProperty().addListener(
            (obs, oldVal, newVal) -> {
                if (newVal != null) {
                    setCurrentChatUser(newVal);
                }
            }
        );
        
        transferListView.setItems(activeTransfers);
        transferListView.setCellFactory(new TransferCellFactory());
        
        TableColumn<TransferViewModel, String> fileNameCol = new TableColumn<>("文件名");
        fileNameCol.setPrefWidth(200);
        fileNameCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getFileName()));
        
        TableColumn<TransferViewModel, String> fileSizeCol = new TableColumn<>("大小");
        fileSizeCol.setPrefWidth(100);
        fileSizeCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getFileSizeStr()));
        
        TableColumn<TransferViewModel, String> peerCol = new TableColumn<>("对方");
        peerCol.setPrefWidth(120);
        peerCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getPeerName()));
        
        TableColumn<TransferViewModel, String> directionCol = new TableColumn<>("类型");
        directionCol.setPrefWidth(80);
        directionCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getDirection()));
        
        TableColumn<TransferViewModel, String> statusCol = new TableColumn<>("状态");
        statusCol.setPrefWidth(100);
        statusCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getStatusStr()));
        
        TableColumn<TransferViewModel, String> timeCol = new TableColumn<>("时间");
        timeCol.setPrefWidth(150);
        timeCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getStartTime()));
        
        historyTableView.getColumns().addAll(fileNameCol, fileSizeCol, peerCol, directionCol, statusCol, timeCol);
        historyTableView.setItems(transferHistory);
    }

    private void setupListeners() {
        if (discoveryService != null) {
            discoveryService.setUserDiscoveredListener(user -> {
                Platform.runLater(() -> {
                    if (!userList.contains(user)) {
                        userList.add(user);
                        updateUserCount();
                    }
                });
            });
            
            discoveryService.setUserOfflineListener(user -> {
                Platform.runLater(() -> {
                    userList.removeIf(u -> u.getId().equals(user.getId()));
                    updateUserCount();
                });
            });
        }
        
        if (transferManager != null) {
            transferManager.setTransferListener("default", new TransferListener() {
                @Override
                public void onProgress(long transferredBytes, long totalBytes, double speed) {}

                @Override
                public void onStatusChanged(TransferRecord.TransferStatus status) {}

                @Override
                public void onComplete() {}

                @Override
                public void onError(String message) {
                    Platform.runLater(() -> showAlert("传输错误", message, Alert.AlertType.ERROR));
                }

                @Override
                public void onConfirmationRequest(TransferProtocol request, ConfirmationCallback callback) {
                    Platform.runLater(() -> {
                        boolean accepted = showTransferConfirmation(request);
                        if (accepted) {
                            callback.accept();
                            addActiveTransfer(request);
                        } else {
                            callback.decline();
                        }
                    });
                }
            });
        }
        
        if (chatService != null) {
            chatService.setMessageListener("default", message -> {
                Platform.runLater(() -> {
                    if (currentChatUser != null && currentChatUser.getId().equals(message.getFromUserId())) {
                        appendChatMessage(message);
                    }
                });
            });
        }
    }

    private void addActiveTransfer(TransferProtocol request) {
        TransferRecord record = new TransferRecord(
            request.getFileName(), null, request.getFileSize(),
            request.getSenderId(), request.getSenderName(), false
        );
        record.setStatus(TransferRecord.TransferStatus.TRANSFERRING);
        
        TransferViewModel vm = new TransferViewModel(record);
        activeTransfers.add(vm);
        activeTransferMap.put(record.getPeerId() + "_" + request.getFileName(), vm);
    }

    private void updateUserCount() {
        bottomStatusLabel.setText("在线用户: " + userList.size());
    }

    private void setCurrentChatUser(User user) {
        this.currentChatUser = user;
        currentChatUserLabel.setText(user.getNickname());
        chatArea.clear();
        
        List<ChatMessage> messages = chatMessageDao.getMessagesByPeer(user.getId());
        for (ChatMessage msg : messages) {
            appendChatMessage(msg);
        }
    }

    private void appendChatMessage(ChatMessage message) {
        ChatMessageViewModel vm = new ChatMessageViewModel(message);
        chatArea.appendText(vm + "\n");
    }

    @FXML
    public void sendChatMessage() {
        if (currentChatUser == null) {
            showAlert("提示", "请先选择一个用户", Alert.AlertType.INFORMATION);
            return;
        }
        
        String content = chatInputField.getText().trim();
        if (content.isEmpty()) {
            return;
        }
        
        try {
            chatService.sendMessage(currentChatUser, content);
            ChatMessage message = new ChatMessage(
                mainApp.getMyUserId(), currentChatUser.getId(), content, false
            );
            appendChatMessage(message);
            chatInputField.clear();
        } catch (IOException e) {
            showAlert("发送失败", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    @FXML
    public void refreshUsers() {
        userList.clear();
        if (discoveryService != null) {
            Map<String, User> onlineUsers = discoveryService.getOnlineUsers();
            userList.addAll(onlineUsers.values());
            updateUserCount();
        }
    }

    @FXML
    public void sendFileToSelected() {
        User selected = userListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("提示", "请先选择一个用户", Alert.AlertType.INFORMATION);
            return;
        }
        
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("选择要发送的文件");
        File file = fileChooser.showOpenDialog(userListView.getScene().getWindow());
        
        if (file != null) {
            sendFile(selected, file);
        }
    }

    @FXML
    public void sendFolderToSelected() {
        User selected = userListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("提示", "请先选择一个用户", Alert.AlertType.INFORMATION);
            return;
        }
        
        DirectoryChooser dirChooser = new DirectoryChooser();
        dirChooser.setTitle("选择要发送的文件夹");
        File folder = dirChooser.showDialog(userListView.getScene().getWindow());
        
        if (folder != null) {
            sendFile(selected, folder);
        }
    }

    @FXML
    public void openChatWithSelected() {
        User selected = userListView.getSelectionModel().getSelectedItem();
        if (selected != null) {
            setCurrentChatUser(selected);
        }
    }

    private void sendFile(User target, File file) {
        try {
            TransferRecord record = new TransferRecord(
                file.getName(), file.getAbsolutePath(), file.length(),
                target.getId(), target.getNickname(), true
            );
            transferRecordDao.saveTransferRecord(record);
            
            TransferViewModel vm = new TransferViewModel(record);
            activeTransfers.add(vm);
            activeTransferMap.put(vm.getTransferKey(), vm);
            
            transferManager.sendFile(target, file, new TransferListener() {
                @Override
                public void onProgress(long transferredBytes, long totalBytes, double speed) {
                    Platform.runLater(() -> {
                        vm.setCurrentBytes(transferredBytes);
                        vm.setCurrentSpeed(speed);
                        transferListView.refresh();
                    });
                }

                @Override
                public void onStatusChanged(TransferRecord.TransferStatus status) {
                    Platform.runLater(() -> {
                        vm.setCurrentStatus(status);
                        transferListView.refresh();
                    });
                }

                @Override
                public void onComplete() {
                    Platform.runLater(() -> {
                        vm.setCurrentStatus(TransferRecord.TransferStatus.COMPLETED);
                        transferListView.refresh();
                        loadTransferHistory();
                        showAlert("传输完成", file.getName() + " 传输完成", Alert.AlertType.INFORMATION);
                    });
                }

                @Override
                public void onError(String message) {
                    Platform.runLater(() -> {
                        vm.setCurrentStatus(TransferRecord.TransferStatus.FAILED);
                        transferListView.refresh();
                        loadTransferHistory();
                        showAlert("传输失败", message, Alert.AlertType.ERROR);
                    });
                }

                @Override
                public void onConfirmationRequest(TransferProtocol request, ConfirmationCallback callback) {}
            });
            
        } catch (IOException e) {
            showAlert("发送失败", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    public void togglePauseResume(TransferViewModel vm) {
        if (vm.getStatus() == TransferRecord.TransferStatus.TRANSFERRING) {
            transferManager.pauseTransfer(vm.getTransferKey());
            vm.setCurrentStatus(TransferRecord.TransferStatus.PAUSED);
        } else if (vm.getStatus() == TransferRecord.TransferStatus.PAUSED) {
            transferManager.resumeTransfer(vm.getTransferKey());
            vm.setCurrentStatus(TransferRecord.TransferStatus.TRANSFERRING);
        }
        transferListView.refresh();
    }

    public void cancelTransfer(TransferViewModel vm) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("确认取消");
        alert.setHeaderText("取消文件传输");
        alert.setContentText("确定要取消 " + vm.getFileName() + " 的传输吗？");
        
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            transferManager.cancelTransfer(vm.getTransferKey());
            vm.setCurrentStatus(TransferRecord.TransferStatus.CANCELLED);
            transferListView.refresh();
            loadTransferHistory();
        }
    }

    private boolean showTransferConfirmation(TransferProtocol request) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/transfer_confirm.fxml"));
            Parent root = loader.load();
            
            TransferConfirmController controller = loader.getController();
            controller.setRequest(request);
            
            Stage stage = new Stage();
            stage.setTitle("文件传输请求");
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setScene(new Scene(root, 400, 250));
            stage.setResizable(false);
            stage.showAndWait();
            
            return controller.isAccepted();
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    @FXML
    public void openSettings() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/settings.fxml"));
            Parent root = loader.load();
            
            SettingsController controller = loader.getController();
            controller.setMainApp(mainApp);
            
            Stage stage = new Stage();
            stage.setTitle("设置");
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setScene(new Scene(root, 500, 350));
            stage.setResizable(false);
            stage.showAndWait();
            
            nicknameLabel.setText("昵称: " + mainApp.getConfig().getNickname());
            
        } catch (IOException e) {
            showAlert("错误", "无法打开设置窗口: " + e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    private void loadTransferHistory() {
        List<TransferRecord> records = transferRecordDao.getAllTransferRecords();
        transferHistory.clear();
        for (TransferRecord record : records) {
            transferHistory.add(new TransferViewModel(record));
        }
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
