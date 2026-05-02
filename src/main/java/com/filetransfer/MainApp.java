package com.filetransfer;

import com.filetransfer.dao.AppConfigDao;
import com.filetransfer.dao.DatabaseManager;
import com.filetransfer.entity.AppConfig;
import com.filetransfer.network.ChatService;
import com.filetransfer.network.DiscoveryService;
import com.filetransfer.network.TransferManager;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.UUID;

public class MainApp extends Application {
    private static MainApp instance;
    
    private String myUserId;
    private AppConfig config;
    
    private DiscoveryService discoveryService;
    private TransferManager transferManager;
    private ChatService chatService;
    
    private Stage primaryStage;

    public MainApp() {
        instance = this;
    }

    public static MainApp getInstance() {
        return instance;
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        this.primaryStage = primaryStage;
        
        initialize();
        loadMainScene();
        
        primaryStage.setTitle("局域网文件传输助手");
        primaryStage.setMinWidth(900);
        primaryStage.setMinHeight(600);
        primaryStage.show();
        
        startServices();
    }

    private void initialize() {
        myUserId = generateUserId();
        
        DatabaseManager.initializeDatabase();
        
        AppConfigDao configDao = new AppConfigDao();
        config = configDao.getConfig();
        
        if (config == null) {
            config = new AppConfig(
                "User_" + System.getProperty("user.name"),
                9010, 9011,
                System.getProperty("user.home") + "/Downloads/FileTransfer",
                2
            );
        }
    }

    private void loadMainScene() throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main.fxml"));
        Parent root = loader.load();
        
        com.filetransfer.controller.MainController controller = loader.getController();
        controller.setMainApp(this);
        
        Scene scene = new Scene(root, 1000, 700);
        primaryStage.setScene(scene);
    }

    private void startServices() {
        try {
            transferManager = new TransferManager(
                config.getTransferPort(), config.getDownloadPath(),
                config.getMaxConcurrentTransfers(), myUserId, config.getNickname()
            );
            transferManager.start();
            
            int actualTransferPort = transferManager.getPort();
            
            chatService = new ChatService(
                actualTransferPort + 1, myUserId, config.getNickname()
            );
            chatService.start();
            
            discoveryService = new DiscoveryService(
                myUserId, config.getNickname(),
                actualTransferPort, config.getBroadcastPort()
            );
            discoveryService.start();
            
        } catch (Exception e) {
            e.printStackTrace();
            showError("启动服务失败", e.getMessage());
        }
    }

    private void stopServices() {
        if (discoveryService != null) {
            discoveryService.stop();
        }
        if (transferManager != null) {
            transferManager.stop();
        }
        if (chatService != null) {
            chatService.stop();
        }
    }

    @Override
    public void stop() throws Exception {
        stopServices();
        DatabaseManager.closeConnection();
        super.stop();
    }

    private String generateUserId() {
        return UUID.randomUUID().toString().substring(0, 8) + "_" + System.nanoTime() % 10000;
    }

    private void showError(String title, String message) {
        javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public String getMyUserId() {
        return myUserId;
    }

    public AppConfig getConfig() {
        return config;
    }

    public DiscoveryService getDiscoveryService() {
        return discoveryService;
    }

    public TransferManager getTransferManager() {
        return transferManager;
    }

    public ChatService getChatService() {
        return chatService;
    }

    public Stage getPrimaryStage() {
        return primaryStage;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
