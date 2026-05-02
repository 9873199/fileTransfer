package com.filetransfer.network;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.filetransfer.dao.TransferRecordDao;
import com.filetransfer.entity.TransferRecord;
import com.filetransfer.entity.User;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class TransferManager {
    private static final long MAX_FILE_SIZE = 4L * 1024 * 1024 * 1024;
    
    private int port;
    private String downloadPath;
    private int maxConcurrentTransfers;
    private String myUserId;
    private String myNickname;
    
    private ServerSocket serverSocket;
    private ExecutorService transferThreadPool;
    private ScheduledExecutorService cleanupScheduler;
    private ObjectMapper objectMapper;
    
    private TransferRecordDao recordDao;
    private Map<String, TransferListener> listeners;
    
    private Map<String, FileSender> activeSenders;
    private Map<String, FileReceiver> activeReceivers;
    private BlockingQueue<PendingTransfer> transferQueue;
    
    private volatile boolean running = false;

    private static class PendingTransfer {
        Socket socket;
        TransferProtocol request;
        String downloadPath;
        long offset;
        TransferRecord record;
        TransferListener listener;
        boolean isSender;
        File file;
        String peerId;
        String peerName;
    }

    public TransferManager(int port, String downloadPath, int maxConcurrentTransfers, 
                          String myUserId, String myNickname) {
        this.port = port;
        this.downloadPath = downloadPath;
        this.maxConcurrentTransfers = maxConcurrentTransfers;
        this.myUserId = myUserId;
        this.myNickname = myNickname;
        this.recordDao = new TransferRecordDao();
        this.listeners = new ConcurrentHashMap<>();
        this.activeSenders = new ConcurrentHashMap<>();
        this.activeReceivers = new ConcurrentHashMap<>();
        this.transferQueue = new LinkedBlockingQueue<>();
        this.objectMapper = new ObjectMapper();
    }

    public void setTransferListener(String key, TransferListener listener) {
        listeners.put(key, listener);
    }

    public void start() throws IOException {
        running = true;
        
        transferThreadPool = Executors.newFixedThreadPool(maxConcurrentTransfers + 1);
        cleanupScheduler = Executors.newScheduledThreadPool(1);
        
        try {
            serverSocket = new ServerSocket(port);
        } catch (IOException e) {
            serverSocket = new ServerSocket(0);
        }
        this.port = serverSocket.getLocalPort();
        
        new Thread(this::acceptConnections, "Transfer-Server").start();
        
        cleanupScheduler.scheduleAtFixedRate(this::cleanupCompleted, 30, 30, TimeUnit.SECONDS);
        
        for (int i = 0; i < maxConcurrentTransfers; i++) {
            transferThreadPool.submit(this::processQueue);
        }
    }

    public void stop() {
        running = false;
        
        activeSenders.values().forEach(FileSender::cancel);
        activeReceivers.values().forEach(FileReceiver::cancel);
        
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException e) {
                // 忽略
            }
        }
        
        if (transferThreadPool != null) {
            transferThreadPool.shutdownNow();
        }
        
        if (cleanupScheduler != null) {
            cleanupScheduler.shutdownNow();
        }
    }

    private void acceptConnections() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                handleIncomingConnection(socket);
            } catch (IOException e) {
                if (running) {
                    e.printStackTrace();
                }
            }
        }
    }

    private void handleIncomingConnection(Socket socket) {
        try {
            DataInputStream dis = new DataInputStream(socket.getInputStream());
            String json = dis.readUTF();
            TransferProtocol request = objectMapper.readValue(json, TransferProtocol.class);
            
            if (TransferProtocol.TYPE_REQUEST.equals(request.getType())) {
                handleFileRequest(socket, request);
            } else if (TransferProtocol.TYPE_RESPONSE.equals(request.getType())) {
                handleResponse(socket, request);
            }
        } catch (IOException e) {
            try {
                socket.close();
            } catch (IOException ex) {
                // 忽略
            }
        }
    }

    private void handleFileRequest(Socket socket, TransferProtocol request) {
        String peerId = request.getSenderId();
        String fileName = request.getFileName();
        
        TransferRecord incomplete = recordDao.getIncompleteTransfer(peerId, fileName);
        long offset = 0;
        TransferRecord record;
        
        if (incomplete != null && incomplete.getTransferredBytes() > 0) {
            offset = incomplete.getTransferredBytes();
            record = incomplete;
            record.setStatus(TransferRecord.TransferStatus.TRANSFERRING);
        } else {
            record = new TransferRecord(
                fileName, null, request.getFileSize(),
                peerId, request.getSenderName(), false
            );
            record.setStatus(TransferRecord.TransferStatus.PENDING);
            recordDao.saveTransferRecord(record);
        }
        
        PendingTransfer pending = new PendingTransfer();
        pending.socket = socket;
        pending.request = request;
        pending.downloadPath = downloadPath;
        pending.offset = offset;
        pending.record = record;
        pending.isSender = false;
        pending.peerId = peerId;
        pending.peerName = request.getSenderName();
        
        TransferListener listener = listeners.get(peerId);
        if (listener == null) {
            listener = listeners.get("default");
        }
        pending.listener = listener;
        
        transferQueue.offer(pending);
    }

    private void handleResponse(Socket socket, TransferProtocol response) {
        // 响应由发送端主动处理
    }

    private void processQueue() {
        while (running) {
            try {
                PendingTransfer pending = transferQueue.poll(1, TimeUnit.SECONDS);
                if (pending == null) continue;
                
                if (pending.isSender) {
                    processSender(pending);
                } else {
                    processReceiver(pending);
                }
                
            } catch (InterruptedException e) {
                if (!running) break;
            }
        }
    }

    private void processSender(PendingTransfer pending) {
        FileSender sender = new FileSender(
            pending.socket, pending.file, pending.offset,
            pending.record, pending.listener
        );
        
        String key = pending.peerId + "_" + pending.record.getId();
        activeSenders.put(key, sender);
        
        transferThreadPool.submit(() -> {
            try {
                sender.run();
            } finally {
                recordDao.updateTransferRecord(sender.getRecord());
                activeSenders.remove(key);
            }
        });
    }

    private void processReceiver(PendingTransfer pending) {
        FileReceiver receiver = new FileReceiver(
            pending.socket, pending.downloadPath, pending.request,
            pending.offset, pending.record, pending.listener
        );
        
        String key = pending.peerId + "_" + pending.record.getId();
        activeReceivers.put(key, receiver);
        
        transferThreadPool.submit(() -> {
            try {
                receiver.run();
            } finally {
                recordDao.updateTransferRecord(receiver.getRecord());
                activeReceivers.remove(key);
            }
        });
    }

    public void sendFile(User targetUser, File file, TransferListener listener) throws IOException {
        if (file.isDirectory()) {
            sendDirectory(targetUser, file, listener);
            return;
        }
        
        if (file.length() > MAX_FILE_SIZE) {
            throw new IOException("文件大小超过4GB限制");
        }
        
        TransferRecord incomplete = recordDao.getIncompleteTransfer(targetUser.getId(), file.getName());
        long offset = 0;
        TransferRecord record;
        
        if (incomplete != null) {
            offset = incomplete.getTransferredBytes();
            record = incomplete;
        } else {
            record = new TransferRecord(
                file.getName(), file.getAbsolutePath(), file.length(),
                targetUser.getId(), targetUser.getNickname(), true
            );
            recordDao.saveTransferRecord(record);
        }
        
        Socket socket = new Socket(targetUser.getIpAddress(), targetUser.getPort());
        DataOutputStream dos = new DataOutputStream(socket.getOutputStream());
        DataInputStream dis = new DataInputStream(socket.getInputStream());
        
        TransferProtocol request = new TransferProtocol();
        request.setType(TransferProtocol.TYPE_REQUEST);
        request.setFileName(file.getName());
        request.setFileSize(file.length());
        request.setOffset(offset);
        request.setSenderId(myUserId);
        request.setSenderName(myNickname);
        
        dos.writeUTF(objectMapper.writeValueAsString(request));
        dos.flush();
        
        String responseJson = dis.readUTF();
        TransferProtocol response = objectMapper.readValue(responseJson, TransferProtocol.class);
        
        if (TransferProtocol.RESPONSE_DECLINE.equals(response.getResponse())) {
            socket.close();
            if (listener != null) {
                listener.onStatusChanged(TransferRecord.TransferStatus.CANCELLED);
            }
            return;
        }
        
        long resumeOffset = response.getOffset();
        
        PendingTransfer pending = new PendingTransfer();
        pending.socket = socket;
        pending.file = file;
        pending.offset = resumeOffset;
        pending.record = record;
        pending.isSender = true;
        pending.peerId = targetUser.getId();
        pending.peerName = targetUser.getNickname();
        pending.listener = listener;
        
        record.setStatus(TransferRecord.TransferStatus.TRANSFERRING);
        if (listener != null) {
            listener.onStatusChanged(TransferRecord.TransferStatus.TRANSFERRING);
        }
        
        transferQueue.offer(pending);
    }

    private void sendDirectory(User targetUser, File directory, TransferListener listener) throws IOException {
        Path tempZip = Files.createTempFile("transfer_", ".zip");
        try {
            zipDirectory(directory, tempZip.toFile());
            
            File zipFile = tempZip.toFile();
            String originalName = directory.getName() + ".zip";
            
            TransferRecord incomplete = recordDao.getIncompleteTransfer(targetUser.getId(), originalName);
            long offset = 0;
            TransferRecord record;
            
            if (incomplete != null) {
                offset = incomplete.getTransferredBytes();
                record = incomplete;
                record.setFilePath(zipFile.getAbsolutePath());
            } else {
                record = new TransferRecord(
                    originalName, zipFile.getAbsolutePath(), zipFile.length(),
                    targetUser.getId(), targetUser.getNickname(), true
                );
                recordDao.saveTransferRecord(record);
            }
            
            Socket socket = new Socket(targetUser.getIpAddress(), targetUser.getPort());
            DataOutputStream dos = new DataOutputStream(socket.getOutputStream());
            DataInputStream dis = new DataInputStream(socket.getInputStream());
            
            TransferProtocol request = new TransferProtocol();
            request.setType(TransferProtocol.TYPE_REQUEST);
            request.setFileName(originalName);
            request.setFileSize(zipFile.length());
            request.setOffset(offset);
            request.setSenderId(myUserId);
            request.setSenderName(myNickname);
            
            dos.writeUTF(objectMapper.writeValueAsString(request));
            dos.flush();
            
            String responseJson = dis.readUTF();
            TransferProtocol response = objectMapper.readValue(responseJson, TransferProtocol.class);
            
            if (TransferProtocol.RESPONSE_DECLINE.equals(response.getResponse())) {
                socket.close();
                if (listener != null) {
                    listener.onStatusChanged(TransferRecord.TransferStatus.CANCELLED);
                }
                return;
            }
            
            long resumeOffset = response.getOffset();
            
            PendingTransfer pending = new PendingTransfer();
            pending.socket = socket;
            pending.file = zipFile;
            pending.offset = resumeOffset;
            pending.record = record;
            pending.isSender = true;
            pending.peerId = targetUser.getId();
            pending.peerName = targetUser.getNickname();
            pending.listener = listener;
            
            record.setStatus(TransferRecord.TransferStatus.TRANSFERRING);
            if (listener != null) {
                listener.onStatusChanged(TransferRecord.TransferStatus.TRANSFERRING);
            }
            
            transferQueue.offer(pending);
            
        } catch (IOException e) {
            Files.deleteIfExists(tempZip);
            throw e;
        }
    }

    private void zipDirectory(File sourceDir, File zipFile) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile))) {
            Path sourcePath = sourceDir.toPath();
            Files.walk(sourcePath)
                .filter(path -> !Files.isDirectory(path))
                .forEach(path -> {
                    ZipEntry zipEntry = new ZipEntry(sourcePath.relativize(path).toString());
                    try {
                        zos.putNextEntry(zipEntry);
                        Files.copy(path, zos);
                        zos.closeEntry();
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                });
        }
    }

    public void pauseTransfer(String transferKey) {
        FileSender sender = activeSenders.get(transferKey);
        if (sender != null) {
            sender.pause();
        }
    }

    public void resumeTransfer(String transferKey) {
        FileSender sender = activeSenders.get(transferKey);
        if (sender != null) {
            sender.resume();
        }
    }

    public void cancelTransfer(String transferKey) {
        FileSender sender = activeSenders.get(transferKey);
        if (sender != null) {
            sender.cancel();
        }
        
        FileReceiver receiver = activeReceivers.get(transferKey);
        if (receiver != null) {
            receiver.cancel();
        }
    }

    private void cleanupCompleted() {
        // 清理已完成的传输记录
    }

    public int getPort() {
        return port;
    }
}
