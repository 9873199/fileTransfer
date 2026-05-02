package com.filetransfer.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {
    private static final String DB_URL = "jdbc:h2:./data/filetransfer;AUTO_SERVER=TRUE";
    private static final String DB_USER = "sa";
    private static final String DB_PASSWORD = "";
    
    private static Connection connection;

    public static Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
        }
        return connection;
    }

    public static void initializeDatabase() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            
            String createConfigTable = """
                CREATE TABLE IF NOT EXISTS APP_CONFIG (
                    ID BIGINT AUTO_INCREMENT PRIMARY KEY,
                    NICKNAME VARCHAR(100) NOT NULL,
                    TRANSFER_PORT INT DEFAULT 9000,
                    BROADCAST_PORT INT DEFAULT 9001,
                    DOWNLOAD_PATH VARCHAR(500),
                    MAX_CONCURRENT_TRANSFERS INT DEFAULT 2
                )
                """;
            stmt.execute(createConfigTable);

            String createChatTable = """
                CREATE TABLE IF NOT EXISTS CHAT_MESSAGE (
                    ID BIGINT AUTO_INCREMENT PRIMARY KEY,
                    FROM_USER_ID VARCHAR(100) NOT NULL,
                    TO_USER_ID VARCHAR(100) NOT NULL,
                    CONTENT VARCHAR(2000),
                    TIMESTAMP TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    IS_RECEIVED BOOLEAN DEFAULT FALSE
                )
                """;
            stmt.execute(createChatTable);

            String createTransferTable = """
                CREATE TABLE IF NOT EXISTS TRANSFER_RECORD (
                    ID BIGINT AUTO_INCREMENT PRIMARY KEY,
                    FILE_NAME VARCHAR(500) NOT NULL,
                    FILE_PATH VARCHAR(1000),
                    FILE_SIZE BIGINT,
                    TRANSFERRED_BYTES BIGINT DEFAULT 0,
                    PEER_ID VARCHAR(100),
                    PEER_NAME VARCHAR(100),
                    IS_SENT BOOLEAN DEFAULT FALSE,
                    STATUS VARCHAR(20),
                    START_TIME TIMESTAMP,
                    END_TIME TIMESTAMP,
                    AVERAGE_SPEED DOUBLE
                )
                """;
            stmt.execute(createTransferTable);

            String checkConfig = "SELECT COUNT(*) FROM APP_CONFIG";
            var rs = stmt.executeQuery(checkConfig);
            if (rs.next() && rs.getInt(1) == 0) {
                String defaultNickname = "User_" + System.getProperty("user.name");
                String defaultDownloadPath = System.getProperty("user.home") + "/Downloads/FileTransfer";
                String insertDefaultConfig = String.format(
                    "INSERT INTO APP_CONFIG (NICKNAME, TRANSFER_PORT, BROADCAST_PORT, DOWNLOAD_PATH, MAX_CONCURRENT_TRANSFERS) " +
                    "VALUES ('%s', 9000, 9001, '%s', 2)",
                    defaultNickname, defaultDownloadPath
                );
                stmt.execute(insertDefaultConfig);
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static void closeConnection() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
