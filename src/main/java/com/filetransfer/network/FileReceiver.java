package com.filetransfer.network;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.filetransfer.entity.TransferRecord;

import java.io.*;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;

public class FileReceiver implements Runnable {
    private Socket socket;
    private String downloadPath;
    private TransferProtocol request;
    private TransferListener listener;
    private TransferRecord record;
    private ObjectMapper objectMapper;
    private long existingOffset;
    
    private volatile boolean cancelled = false;
    private volatile boolean running = false;
    private volatile boolean confirmed = false;

    public FileReceiver(Socket socket, String downloadPath, TransferProtocol request, 
                        long existingOffset, TransferRecord record, TransferListener listener) {
        this.socket = socket;
        this.downloadPath = downloadPath;
        this.request = request;
        this.existingOffset = existingOffset;
        this.record = record;
        this.listener = listener;
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public void run() {
        running = true;
        try (DataInputStream dis = new DataInputStream(socket.getInputStream());
             DataOutputStream dos = new DataOutputStream(socket.getOutputStream())) {
            
            if (listener != null) {
                listener.onConfirmationRequest(request, new TransferListener.ConfirmationCallback() {
                    @Override
                    public void accept() {
                        confirmed = true;
                        synchronized (FileReceiver.this) {
                            FileReceiver.this.notify();
                        }
                    }
                    
                    @Override
                    public void decline() {
                        cancelled = true;
                        synchronized (FileReceiver.this) {
                            FileReceiver.this.notify();
                        }
                    }
                });
            }
            
            synchronized (this) {
                while (!confirmed && !cancelled) {
                    wait();
                }
            }
            
            if (cancelled) {
                sendResponse(dos, TransferProtocol.RESPONSE_DECLINE, 0);
                if (listener != null) {
                    listener.onStatusChanged(TransferRecord.TransferStatus.CANCELLED);
                }
                record.setStatus(TransferRecord.TransferStatus.CANCELLED);
                return;
            }
            
            Path downloadDir = Paths.get(downloadPath);
            if (!Files.exists(downloadDir)) {
                Files.createDirectories(downloadDir);
            }
            
            String fileName = request.getFileName();
            Path filePath = downloadDir.resolve(fileName);
            
            long totalBytes = request.getFileSize();
            long transferredBytes = existingOffset;
            
            if (existingOffset > 0) {
                sendResponse(dos, TransferProtocol.RESPONSE_RESUME, existingOffset);
            } else {
                sendResponse(dos, TransferProtocol.RESPONSE_ACCEPT, 0);
            }
            
            boolean append = existingOffset > 0;
            try (FileOutputStream fos = new FileOutputStream(filePath.toFile(), append)) {
                
                byte[] buffer = new byte[TransferProtocol.CHUNK_SIZE];
                long lastTime = System.currentTimeMillis();
                long lastTransferred = transferredBytes;
                
                while (running && transferredBytes < totalBytes) {
                    if (cancelled) {
                        if (listener != null) {
                            listener.onStatusChanged(TransferRecord.TransferStatus.CANCELLED);
                        }
                        record.setStatus(TransferRecord.TransferStatus.CANCELLED);
                        record.setTransferredBytes(transferredBytes);
                        break;
                    }
                    
                    int bytesRead = dis.read(buffer);
                    if (bytesRead == -1) {
                        break;
                    }
                    
                    fos.write(buffer, 0, bytesRead);
                    fos.flush();
                    transferredBytes += bytesRead;
                    
                    record.setTransferredBytes(transferredBytes);
                    
                    long currentTime = System.currentTimeMillis();
                    long timeDiff = currentTime - lastTime;
                    if (timeDiff >= 500) {
                        long bytesDiff = transferredBytes - lastTransferred;
                        double speed = (double) bytesDiff / (timeDiff / 1000.0);
                        
                        if (listener != null) {
                            listener.onProgress(transferredBytes, totalBytes, speed);
                        }
                        
                        lastTime = currentTime;
                        lastTransferred = transferredBytes;
                    }
                }
                
                if (transferredBytes >= totalBytes && !cancelled) {
                    record.setStatus(TransferRecord.TransferStatus.COMPLETED);
                    record.setEndTime(LocalDateTime.now());
                    record.setTransferredBytes(transferredBytes);
                    record.setFilePath(filePath.toString());
                    
                    if (listener != null) {
                        listener.onComplete();
                    }
                }
                
            }
            
        } catch (IOException | InterruptedException e) {
            if (listener != null) {
                listener.onError(e.getMessage());
            }
            record.setStatus(TransferRecord.TransferStatus.FAILED);
        } finally {
            running = false;
            try {
                socket.close();
            } catch (IOException e) {
                // 忽略
            }
        }
    }
    
    private void sendResponse(DataOutputStream dos, String response, long offset) throws IOException {
        TransferProtocol resp = new TransferProtocol();
        resp.setType(TransferProtocol.TYPE_RESPONSE);
        resp.setResponse(response);
        resp.setOffset(offset);
        String json = objectMapper.writeValueAsString(resp);
        dos.writeUTF(json);
    }

    public void cancel() {
        cancelled = true;
        running = false;
        synchronized (this) {
            notify();
        }
    }

    public TransferRecord getRecord() {
        return record;
    }

    public boolean isRunning() {
        return running;
    }
}
