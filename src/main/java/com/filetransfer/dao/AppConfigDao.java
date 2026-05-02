package com.filetransfer.dao;

import com.filetransfer.entity.AppConfig;

import java.sql.*;

public class AppConfigDao {

    public AppConfig getConfig() {
        String sql = "SELECT * FROM APP_CONFIG";
        try (Connection conn = DatabaseManager.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                AppConfig config = new AppConfig();
                config.setId(rs.getLong("ID"));
                config.setNickname(rs.getString("NICKNAME"));
                config.setTransferPort(rs.getInt("TRANSFER_PORT"));
                config.setBroadcastPort(rs.getInt("BROADCAST_PORT"));
                config.setDownloadPath(rs.getString("DOWNLOAD_PATH"));
                config.setMaxConcurrentTransfers(rs.getInt("MAX_CONCURRENT_TRANSFERS"));
                return config;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public void updateConfig(AppConfig config) {
        String sql = """
            UPDATE APP_CONFIG SET 
            NICKNAME = ?, TRANSFER_PORT = ?, BROADCAST_PORT = ?, 
            DOWNLOAD_PATH = ?, MAX_CONCURRENT_TRANSFERS = ?
            WHERE ID = ?
            """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, config.getNickname());
            pstmt.setInt(2, config.getTransferPort());
            pstmt.setInt(3, config.getBroadcastPort());
            pstmt.setString(4, config.getDownloadPath());
            pstmt.setInt(5, config.getMaxConcurrentTransfers());
            pstmt.setLong(6, config.getId());
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
