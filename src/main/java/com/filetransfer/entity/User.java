package com.filetransfer.entity;

import java.time.LocalDateTime;

public class User {
    private String id;
    private String nickname;
    private String ipAddress;
    private String computerName;
    private int port;
    private LocalDateTime lastSeen;
    private boolean online;

    public User() {}

    public User(String id, String nickname, String ipAddress, String computerName, int port) {
        this.id = id;
        this.nickname = nickname;
        this.ipAddress = ipAddress;
        this.computerName = computerName;
        this.port = port;
        this.lastSeen = LocalDateTime.now();
        this.online = true;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getComputerName() {
        return computerName;
    }

    public void setComputerName(String computerName) {
        this.computerName = computerName;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public LocalDateTime getLastSeen() {
        return lastSeen;
    }

    public void setLastSeen(LocalDateTime lastSeen) {
        this.lastSeen = lastSeen;
    }

    public boolean isOnline() {
        return online;
    }

    public void setOnline(boolean online) {
        this.online = online;
    }

    @Override
    public String toString() {
        return nickname + " (" + ipAddress + ")";
    }
}
