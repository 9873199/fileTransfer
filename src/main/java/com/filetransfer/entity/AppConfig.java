package com.filetransfer.entity;

public class AppConfig {
    private Long id;
    private String nickname;
    private int transferPort;
    private int broadcastPort;
    private String downloadPath;
    private int maxConcurrentTransfers;

    public AppConfig() {}

    public AppConfig(String nickname, int transferPort, int broadcastPort, String downloadPath, int maxConcurrentTransfers) {
        this.nickname = nickname;
        this.transferPort = transferPort;
        this.broadcastPort = broadcastPort;
        this.downloadPath = downloadPath;
        this.maxConcurrentTransfers = maxConcurrentTransfers;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public int getTransferPort() {
        return transferPort;
    }

    public void setTransferPort(int transferPort) {
        this.transferPort = transferPort;
    }

    public int getBroadcastPort() {
        return broadcastPort;
    }

    public void setBroadcastPort(int broadcastPort) {
        this.broadcastPort = broadcastPort;
    }

    public String getDownloadPath() {
        return downloadPath;
    }

    public void setDownloadPath(String downloadPath) {
        this.downloadPath = downloadPath;
    }

    public int getMaxConcurrentTransfers() {
        return maxConcurrentTransfers;
    }

    public void setMaxConcurrentTransfers(int maxConcurrentTransfers) {
        this.maxConcurrentTransfers = maxConcurrentTransfers;
    }
}
