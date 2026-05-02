package com.filetransfer.model;

import com.filetransfer.entity.TransferRecord;

import java.time.format.DateTimeFormatter;

public class TransferViewModel {
    private TransferRecord record;
    private long currentBytes;
    private double currentSpeed;
    private TransferRecord.TransferStatus currentStatus;
    
    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public TransferViewModel(TransferRecord record) {
        this.record = record;
        this.currentBytes = record.getTransferredBytes();
        this.currentStatus = record.getStatus();
        this.currentSpeed = 0;
    }

    public String getFileName() {
        return record.getFileName();
    }

    public long getFileSize() {
        return record.getFileSize();
    }

    public String getFileSizeStr() {
        return formatFileSize(record.getFileSize());
    }

    public String getPeerName() {
        return record.getPeerName();
    }

    public String getDirection() {
        return record.isSent() ? "发送" : "接收";
    }

    public TransferRecord.TransferStatus getStatus() {
        return currentStatus != null ? currentStatus : record.getStatus();
    }

    public String getStatusStr() {
        TransferRecord.TransferStatus s = currentStatus != null ? currentStatus : record.getStatus();
        switch (s) {
            case PENDING: return "等待中";
            case TRANSFERRING: return "传输中";
            case PAUSED: return "已暂停";
            case COMPLETED: return "已完成";
            case CANCELLED: return "已取消";
            case FAILED: return "失败";
            default: return s.name();
        }
    }

    public String getStartTime() {
        if (record.getStartTime() != null) {
            return record.getStartTime().format(formatter);
        }
        return "";
    }

    public String getEndTime() {
        if (record.getEndTime() != null) {
            return record.getEndTime().format(formatter);
        }
        return "";
    }

    public double getProgress() {
        if (record.getFileSize() == 0) return 0;
        return (double) currentBytes / record.getFileSize() * 100;
    }

    public long getCurrentBytes() {
        return currentBytes;
    }

    public void setCurrentBytes(long currentBytes) {
        this.currentBytes = currentBytes;
    }

    public double getCurrentSpeed() {
        return currentSpeed;
    }

    public void setCurrentSpeed(double currentSpeed) {
        this.currentSpeed = currentSpeed;
    }

    public String getSpeedStr() {
        return formatSpeed(currentSpeed);
    }

    public String getRemainingTime() {
        if (currentSpeed <= 0 || record.getFileSize() <= currentBytes) {
            return "--:--";
        }
        long remaining = record.getFileSize() - currentBytes;
        long seconds = (long) (remaining / currentSpeed);
        return formatTime(seconds);
    }

    public void setCurrentStatus(TransferRecord.TransferStatus currentStatus) {
        this.currentStatus = currentStatus;
    }

    public TransferRecord getRecord() {
        return record;
    }

    public String getTransferKey() {
        return record.getPeerId() + "_" + record.getId();
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.2f KB", (double) bytes / 1024);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2f MB", (double) bytes / (1024 * 1024));
        return String.format("%.2f GB", (double) bytes / (1024 * 1024 * 1024));
    }

    private String formatSpeed(double bytesPerSecond) {
        if (bytesPerSecond < 1024) return String.format("%.0f B/s", bytesPerSecond);
        if (bytesPerSecond < 1024 * 1024) return String.format("%.2f KB/s", bytesPerSecond / 1024);
        if (bytesPerSecond < 1024 * 1024 * 1024) return String.format("%.2f MB/s", bytesPerSecond / (1024 * 1024));
        return String.format("%.2f GB/s", bytesPerSecond / (1024 * 1024 * 1024));
    }

    private String formatTime(long seconds) {
        if (seconds < 60) return String.format("00:%02d", seconds);
        if (seconds < 3600) return String.format("%02d:%02d", seconds / 60, seconds % 60);
        return String.format("%d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60);
    }
}
