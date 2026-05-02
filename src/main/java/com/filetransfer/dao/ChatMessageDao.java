package com.filetransfer.dao;

import com.filetransfer.entity.ChatMessage;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ChatMessageDao {

    public void saveMessage(ChatMessage message) {
        String sql = """
            INSERT INTO CHAT_MESSAGE (FROM_USER_ID, TO_USER_ID, CONTENT, TIMESTAMP, IS_RECEIVED)
            VALUES (?, ?, ?, ?, ?)
            """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, message.getFromUserId());
            pstmt.setString(2, message.getToUserId());
            pstmt.setString(3, message.getContent());
            pstmt.setTimestamp(4, Timestamp.valueOf(message.getTimestamp()));
            pstmt.setBoolean(5, message.isReceived());
            pstmt.executeUpdate();
            
            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    message.setId(rs.getLong(1));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public List<ChatMessage> getMessagesByPeer(String peerId) {
        List<ChatMessage> messages = new ArrayList<>();
        String sql = """
            SELECT * FROM CHAT_MESSAGE 
            WHERE (FROM_USER_ID = ? OR TO_USER_ID = ?) 
            ORDER BY TIMESTAMP ASC
            """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, peerId);
            pstmt.setString(2, peerId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    messages.add(extractMessage(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return messages;
    }

    private ChatMessage extractMessage(ResultSet rs) throws SQLException {
        ChatMessage message = new ChatMessage();
        message.setId(rs.getLong("ID"));
        message.setFromUserId(rs.getString("FROM_USER_ID"));
        message.setToUserId(rs.getString("TO_USER_ID"));
        message.setContent(rs.getString("CONTENT"));
        message.setTimestamp(rs.getTimestamp("TIMESTAMP").toLocalDateTime());
        message.setReceived(rs.getBoolean("IS_RECEIVED"));
        return message;
    }
}
