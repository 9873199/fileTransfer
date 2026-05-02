package com.filetransfer.network;

public class BroadcastMessage {
    public static final String TYPE_ONLINE = "ONLINE";
    public static final String TYPE_HEARTBEAT = "HEARTBEAT";
    public static final String TYPE_OFFLINE = "OFFLINE";
    public static final String TYPE_RESPONSE = "RESPONSE";

    private String type;
    private String userId;
    private String nickname;
    private String computerName;
    private String ipAddress;
    private int transferPort;
    private long timestamp;

    public BroadcastMessage() {}

    public BroadcastMessage(String type, String userId, String nickname, String computerName, String ipAddress, int transferPort) {
        this.type = type;
        this.userId = userId;
        this.nickname = nickname;
        this.computerName = computerName;
        this.ipAddress = ipAddress;
        this.transferPort = transferPort;
        this.timestamp = System.currentTimeMillis();
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getComputerName() {
        return computerName;
    }

    public void setComputerName(String computerName) {
        this.computerName = computerName;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public int getTransferPort() {
        return transferPort;
    }

    public void setTransferPort(int transferPort) {
        this.transferPort = transferPort;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}
