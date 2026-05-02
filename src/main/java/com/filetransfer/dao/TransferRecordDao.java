package com.filetransfer.dao;

import com.filetransfer.entity.TransferRecord;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TransferRecordDao {

    public void saveTransferRecord(TransferRecord record) {
        String sql = """
            INSERT INTO TRANSFER_RECORD 
            (FILE_NAME, FILE_PATH, FILE_SIZE, TRANSFERRED_BYTES, PEER_ID, PEER_NAME, 
             IS_SENT, STATUS, START_TIME, END_TIME, AVERAGE_SPEED)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, record.getFileName());
            pstmt.setString(2, record.getFilePath());
            pstmt.setLong(3, record.getFileSize());
            pstmt.setLong(4, record.getTransferredBytes());
            pstmt.setString(5, record.getPeerId());
            pstmt.setString(6, record.getPeerName());
            pstmt.setBoolean(7, record.isSent());
            pstmt.setString(8, record.getStatus().name());
            pstmt.setTimestamp(9, record.getStartTime() != null ? Timestamp.valueOf(record.getStartTime()) : null);
            pstmt.setTimestamp(10, record.getEndTime() != null ? Timestamp.valueOf(record.getEndTime()) : null);
            pstmt.setDouble(11, record.getAverageSpeed());
            pstmt.executeUpdate();
            
            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    record.setId(rs.getLong(1));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void updateTransferRecord(TransferRecord record) {
        String sql = """
            UPDATE TRANSFER_RECORD SET 
            TRANSFERRED_BYTES = ?, STATUS = ?, END_TIME = ?, AVERAGE_SPEED = ?
            WHERE ID = ?
            """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, record.getTransferredBytes());
            pstmt.setString(2, record.getStatus().name());
            pstmt.setTimestamp(3, record.getEndTime() != null ? Timestamp.valueOf(record.getEndTime()) : null);
            pstmt.setDouble(4, record.getAverageSpeed());
            pstmt.setLong(5, record.getId());
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public List<TransferRecord> getAllTransferRecords() {
        List<TransferRecord> records = new ArrayList<>();
        String sql = "SELECT * FROM TRANSFER_RECORD ORDER BY START_TIME DESC";
        try (Connection conn = DatabaseManager.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                records.add(extractRecord(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return records;
    }

    public TransferRecord getIncompleteTransfer(String peerId, String fileName) {
        String sql = """
            SELECT * FROM TRANSFER_RECORD 
            WHERE PEER_ID = ? AND FILE_NAME = ? AND STATUS IN ('PENDING', 'PAUSED', 'FAILED')
            ORDER BY START_TIME DESC LIMIT 1
            """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, peerId);
            pstmt.setString(2, fileName);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return extractRecord(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    private TransferRecord extractRecord(ResultSet rs) throws SQLException {
        TransferRecord record = new TransferRecord();
        record.setId(rs.getLong("ID"));
        record.setFileName(rs.getString("FILE_NAME"));
        record.setFilePath(rs.getString("FILE_PATH"));
        record.setFileSize(rs.getLong("FILE_SIZE"));
        record.setTransferredBytes(rs.getLong("TRANSFERRED_BYTES"));
        record.setPeerId(rs.getString("PEER_ID"));
        record.setPeerName(rs.getString("PEER_NAME"));
        record.setSent(rs.getBoolean("IS_SENT"));
        record.setStatus(TransferRecord.TransferStatus.valueOf(rs.getString("STATUS")));
        record.setStartTime(rs.getTimestamp("START_TIME") != null ? rs.getTimestamp("START_TIME").toLocalDateTime() : null);
        record.setEndTime(rs.getTimestamp("END_TIME") != null ? rs.getTimestamp("END_TIME").toLocalDateTime() : null);
        record.setAverageSpeed(rs.getDouble("AVERAGE_SPEED"));
        return record;
    }
}
