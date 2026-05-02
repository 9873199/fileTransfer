package com.filetransfer.network;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.filetransfer.entity.User;

import java.io.IOException;
import java.net.*;
import java.time.LocalDateTime;
import java.util.Enumeration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class DiscoveryService {
    private static final int HEARTBEAT_INTERVAL = 5;
    private static final int OFFLINE_TIMEOUT = 15;
    private static final int MIN_PORT = 9001;
    private static final int MAX_PORT = 9010;

    private String myUserId;
    private String myNickname;
    private String myComputerName;
    private int myPort;
    private int actualBroadcastPort;
    
    private DatagramSocket broadcastSocket;
    private DatagramSocket receiveSocket;
    private ScheduledExecutorService scheduler;
    private ObjectMapper objectMapper;
    
    private Map<String, User> onlineUsers;
    private UserDiscoveredListener userDiscoveredListener;
    private UserOfflineListener userOfflineListener;
    
    private volatile boolean running = false;

    public interface UserDiscoveredListener {
        void onUserDiscovered(User user);
    }

    public interface UserOfflineListener {
        void onUserOffline(User user);
    }

    public DiscoveryService(String userId, String nickname, int transferPort, int broadcastPort) {
        this.myUserId = userId;
        this.myNickname = nickname;
        this.myComputerName = System.getProperty("user.name");
        this.myPort = transferPort;
        this.actualBroadcastPort = broadcastPort;
        this.onlineUsers = new ConcurrentHashMap<>();
        this.objectMapper = new ObjectMapper();
    }

    public void setUserDiscoveredListener(UserDiscoveredListener listener) {
        this.userDiscoveredListener = listener;
    }

    public void setUserOfflineListener(UserOfflineListener listener) {
        this.userOfflineListener = listener;
    }

    public void start() throws IOException {
        this.running = true;
        
        broadcastSocket = new DatagramSocket();
        broadcastSocket.setBroadcast(true);
        
        actualBroadcastPort = findAvailablePort();
        receiveSocket = new DatagramSocket(null);
        receiveSocket.setReuseAddress(true);
        receiveSocket.bind(new InetSocketAddress(actualBroadcastPort));
        receiveSocket.setSoTimeout(1000);
        
        scheduler = Executors.newScheduledThreadPool(2);
        
        new Thread(this::receiveBroadcasts, "Discovery-Receiver").start();
        
        scheduler.scheduleAtFixedRate(this::sendHeartbeat, 0, HEARTBEAT_INTERVAL, TimeUnit.SECONDS);
        
        scheduler.scheduleAtFixedRate(this::checkOfflineUsers, OFFLINE_TIMEOUT, OFFLINE_TIMEOUT, TimeUnit.SECONDS);
        
        sendOnlineBroadcast();
    }

    private int findAvailablePort() {
        for (int port = MIN_PORT; port <= MAX_PORT; port++) {
            try (DatagramSocket testSocket = new DatagramSocket(null)) {
                testSocket.setReuseAddress(true);
                testSocket.bind(new InetSocketAddress(port));
                return port;
            } catch (IOException e) {
                // 端口被占用，尝试下一个
            }
        }
        try (DatagramSocket testSocket = new DatagramSocket(0)) {
            return testSocket.getLocalPort();
        } catch (IOException e) {
            return MIN_PORT;
        }
    }

    public void stop() {
        this.running = false;
        sendOfflineBroadcast();
        
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
            }
        }
        
        if (broadcastSocket != null) {
            broadcastSocket.close();
        }
        if (receiveSocket != null) {
            receiveSocket.close();
        }
    }

    private void sendOnlineBroadcast() {
        sendBroadcast(BroadcastMessage.TYPE_ONLINE);
    }

    private void sendHeartbeat() {
        sendBroadcast(BroadcastMessage.TYPE_HEARTBEAT);
    }

    private void sendOfflineBroadcast() {
        sendBroadcast(BroadcastMessage.TYPE_OFFLINE);
    }

    private void sendBroadcast(String type) {
        try {
            String localIp = getLocalIpAddress();
            BroadcastMessage message = new BroadcastMessage(
                type, myUserId, myNickname, myComputerName, localIp, myPort
            );
            String json = objectMapper.writeValueAsString(message);
            byte[] buffer = json.getBytes("UTF-8");
            
            broadcastToAllPorts(buffer);
            
        } catch (IOException e) {
            // 忽略广播错误
        }
    }

    private void broadcastToAllPorts(byte[] buffer) {
        try {
            InetAddress localhost = InetAddress.getByName("127.0.0.1");
            for (int port = MIN_PORT; port <= MAX_PORT; port++) {
                if (port != actualBroadcastPort) {
                    try {
                        DatagramPacket packet = new DatagramPacket(
                            buffer, buffer.length, localhost, port
                        );
                        broadcastSocket.send(packet);
                    } catch (Exception e) {
                        // 忽略发送错误
                    }
                }
            }
            
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (ni.isUp() && !ni.isLoopback()) {
                    for (InterfaceAddress addr : ni.getInterfaceAddresses()) {
                        InetAddress broadcast = addr.getBroadcast();
                        if (broadcast != null) {
                            for (int port = MIN_PORT; port <= MAX_PORT; port++) {
                                try {
                                    DatagramPacket packet = new DatagramPacket(
                                        buffer, buffer.length, broadcast, port
                                    );
                                    broadcastSocket.send(packet);
                                } catch (Exception e) {
                                    // 忽略
                                }
                            }
                        }
                    }
                }
            }
            
        } catch (Exception e) {
            // 忽略
        }
    }

    private void receiveBroadcasts() {
        byte[] buffer = new byte[8192];
        while (running) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                receiveSocket.receive(packet);
                
                String json = new String(packet.getData(), 0, packet.getLength(), "UTF-8");
                BroadcastMessage message = objectMapper.readValue(json, BroadcastMessage.class);
                
                if (!message.getUserId().equals(myUserId)) {
                    handleBroadcastMessage(message);
                }
            } catch (SocketTimeoutException e) {
                // 超时继续循环
            } catch (IOException e) {
                if (running) {
                    e.printStackTrace();
                }
            }
        }
    }

    private void handleBroadcastMessage(BroadcastMessage message) {
        String type = message.getType();
        String userId = message.getUserId();
        
        switch (type) {
            case BroadcastMessage.TYPE_ONLINE:
            case BroadcastMessage.TYPE_HEARTBEAT:
                User user = onlineUsers.get(userId);
                if (user == null) {
                    user = new User(
                        userId, message.getNickname(), message.getIpAddress(),
                        message.getComputerName(), message.getTransferPort()
                    );
                    onlineUsers.put(userId, user);
                    
                    if (userDiscoveredListener != null) {
                        userDiscoveredListener.onUserDiscovered(user);
                    }
                    
                    sendResponseBroadcast(message.getIpAddress());
                } else {
                    user.setLastSeen(LocalDateTime.now());
                    user.setOnline(true);
                }
                break;
                
            case BroadcastMessage.TYPE_RESPONSE:
                if (!onlineUsers.containsKey(userId)) {
                    User newUser = new User(
                        userId, message.getNickname(), message.getIpAddress(),
                        message.getComputerName(), message.getTransferPort()
                    );
                    onlineUsers.put(userId, newUser);
                    
                    if (userDiscoveredListener != null) {
                        userDiscoveredListener.onUserDiscovered(newUser);
                    }
                }
                break;
                
            case BroadcastMessage.TYPE_OFFLINE:
                User offlineUser = onlineUsers.remove(userId);
                if (offlineUser != null && userOfflineListener != null) {
                    offlineUser.setOnline(false);
                    userOfflineListener.onUserOffline(offlineUser);
                }
                break;
        }
    }

    private void sendResponseBroadcast(String targetIp) {
        try {
            String localIp = getLocalIpAddress();
            BroadcastMessage message = new BroadcastMessage(
                BroadcastMessage.TYPE_RESPONSE, myUserId, myNickname, myComputerName, localIp, myPort
            );
            String json = objectMapper.writeValueAsString(message);
            byte[] buffer = json.getBytes("UTF-8");
            
            for (int port = MIN_PORT; port <= MAX_PORT; port++) {
                try {
                    InetAddress address = InetAddress.getByName(targetIp);
                    DatagramPacket packet = new DatagramPacket(
                        buffer, buffer.length, address, port
                    );
                    broadcastSocket.send(packet);
                    
                    if (!"127.0.0.1".equals(targetIp)) {
                        InetAddress localhost = InetAddress.getByName("127.0.0.1");
                        DatagramPacket localPacket = new DatagramPacket(
                            buffer, buffer.length, localhost, port
                        );
                        broadcastSocket.send(localPacket);
                    }
                } catch (Exception e) {
                    // 忽略
                }
            }
            
        } catch (IOException e) {
            // 忽略
        }
    }

    private void checkOfflineUsers() {
        LocalDateTime now = LocalDateTime.now();
        onlineUsers.entrySet().removeIf(entry -> {
            User user = entry.getValue();
            if (user.getLastSeen().plusSeconds(OFFLINE_TIMEOUT).isBefore(now)) {
                user.setOnline(false);
                if (userOfflineListener != null) {
                    userOfflineListener.onUserOffline(user);
                }
                return true;
            }
            return false;
        });
    }

    private String getLocalIpAddress() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (ni.isUp() && !ni.isLoopback() && !ni.isVirtual()) {
                    for (InterfaceAddress addr : ni.getInterfaceAddresses()) {
                        InetAddress ip = addr.getAddress();
                        if (ip.isSiteLocalAddress() && !ip.getHostAddress().startsWith("127.")) {
                            return ip.getHostAddress();
                        }
                    }
                }
            }
        } catch (Exception e) {
            // 忽略
        }
        return "127.0.0.1";
    }

    public Map<String, User> getOnlineUsers() {
        return onlineUsers;
    }
}
