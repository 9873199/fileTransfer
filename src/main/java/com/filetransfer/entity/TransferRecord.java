package com.filetransfer.entity;

import java.time.LocalDateTime;

public class TransferRecord {
    private Long id;
    private String fileName;
    private String filePath;
    private long fileSize;
    private long transferredBytes;
    private String peerId;
    private String peerName;
    private boolean isSent;
    private TransferStatus status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private double averageSpeed;

    public enum TransferStatus {
        PENDING, TRANSFERRING, PAUSED, COMPLETED, CANCELLED, FAILED
    }

    public TransferRecord() {}

    public TransferRecord(String fileName, String filePath, long fileSize, String peerId, String peerName, boolean isSent) {
        this.fileName = fileName;
        this.filePath = filePath;
        this.fileSize = fileSize;
        this.peerId = peerId;
        this.peerName = peerName;
        this.isSent = isSent;
        this.status = TransferStatus.PENDING;
        this.startTime = LocalDateTime.now();
        this.transferredBytes = 0;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public long getFileSize() {
        return fileSize;
    }

    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }

    public long getTransferredBytes() {
        return transferredBytes;
    }

    public void setTransferredBytes(long transferredBytes) {
        this.transferredBytes = transferredBytes;
    }

    public String getPeerId() {
        return peerId;
    }

    public void setPeerId(String peerId) {
        this.peerId = peerId;
    }

    public String getPeerName() {
        return peerName;
    }

    public void setPeerName(String peerName) {
        this.peerName = peerName;
    }

    public boolean isSent() {
        return isSent;
    }

    public void setSent(boolean sent) {
        isSent = sent;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public void setStatus(TransferStatus status) {
        this.status = status;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public double getAverageSpeed() {
        return averageSpeed;
    }

    public void setAverageSpeed(double averageSpeed) {
        this.averageSpeed = averageSpeed;
    }
}
