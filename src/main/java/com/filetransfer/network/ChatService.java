package com.filetransfer.network;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.filetransfer.dao.ChatMessageDao;
import com.filetransfer.entity.ChatMessage;
import com.filetransfer.entity.User;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ChatService {
    private int chatPort;
    private String myUserId;
    private String myNickname;
    
    private ServerSocket serverSocket;
    private ExecutorService executorService;
    private ObjectMapper objectMapper;
    private ChatMessageDao messageDao;
    
    private Map<String, MessageReceivedListener> listeners;
    private volatile boolean running = false;

    public interface MessageReceivedListener {
        void onMessageReceived(ChatMessage message);
    }

    public ChatService(int chatPort, String myUserId, String myNickname) {
        this.chatPort = chatPort;
        this.myUserId = myUserId;
        this.myNickname = myNickname;
        this.messageDao = new ChatMessageDao();
        this.listeners = new ConcurrentHashMap<>();
        this.objectMapper = new ObjectMapper();
    }

    public void setMessageListener(String peerId, MessageReceivedListener listener) {
        listeners.put(peerId, listener);
    }

    public void start() throws IOException {
        running = true;
        executorService = Executors.newCachedThreadPool();
        
        try {
            serverSocket = new ServerSocket(chatPort);
        } catch (IOException e) {
            serverSocket = new ServerSocket(0);
        }
        this.chatPort = serverSocket.getLocalPort();
        
        new Thread(this::acceptConnections, "Chat-Server").start();
    }

    public void stop() {
        running = false;
        
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException e) {
                // 忽略
            }
        }
        
        if (executorService != null) {
            executorService.shutdown();
        }
    }

    private void acceptConnections() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                handleIncomingMessage(socket);
            } catch (IOException e) {
                if (running) {
                    e.printStackTrace();
                }
            }
        }
    }

    private void handleIncomingMessage(Socket socket) {
        executorService.submit(() -> {
            try (DataInputStream dis = new DataInputStream(socket.getInputStream())) {
                String json = dis.readUTF();
                ChatMessageProtocol protocol = objectMapper.readValue(json, ChatMessageProtocol.class);
                
                ChatMessage message = new ChatMessage();
                message.setFromUserId(protocol.getSenderId());
                message.setToUserId(myUserId);
                message.setContent(protocol.getContent());
                message.setTimestamp(protocol.getTimestamp() != null ? protocol.getTimestamp() : LocalDateTime.now());
                message.setReceived(true);
                
                messageDao.saveMessage(message);
                
                MessageReceivedListener listener = listeners.get(message.getFromUserId());
                if (listener != null) {
                    listener.onMessageReceived(message);
                }
                
                MessageReceivedListener defaultListener = listeners.get("default");
                if (defaultListener != null && listener == null) {
                    defaultListener.onMessageReceived(message);
                }
                
            } catch (IOException e) {
                e.printStackTrace();
            } finally {
                try {
                    socket.close();
                } catch (IOException e) {
                    // 忽略
                }
            }
        });
    }

    public void sendMessage(User targetUser, String content) throws IOException {
        try (Socket socket = new Socket(targetUser.getIpAddress(), targetUser.getPort() + 1);
             DataOutputStream dos = new DataOutputStream(socket.getOutputStream())) {
            
            ChatMessageProtocol protocol = new ChatMessageProtocol();
            protocol.setSenderId(myUserId);
            protocol.setSenderName(myNickname);
            protocol.setContent(content);
            protocol.setTimestamp(LocalDateTime.now());
            
            dos.writeUTF(objectMapper.writeValueAsString(protocol));
            dos.flush();
            
            ChatMessage message = new ChatMessage();
            message.setFromUserId(myUserId);
            message.setToUserId(targetUser.getId());
            message.setContent(content);
            message.setTimestamp(LocalDateTime.now());
            message.setReceived(false);
            messageDao.saveMessage(message);
            
        }
    }
    
    public int getChatPort() {
        return chatPort;
    }

    public static class ChatMessageProtocol {
        private String senderId;
        private String senderName;
        private String content;
        private LocalDateTime timestamp;

        public String getSenderId() {
            return senderId;
        }

        public void setSenderId(String senderId) {
            this.senderId = senderId;
        }

        public String getSenderName() {
            return senderName;
        }

        public void setSenderName(String senderName) {
            this.senderName = senderName;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public LocalDateTime getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(LocalDateTime timestamp) {
            this.timestamp = timestamp;
        }
    }
}
