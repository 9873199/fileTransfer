package com.filetransfer.network;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.filetransfer.entity.TransferRecord;

import java.io.*;
import java.net.Socket;
import java.time.LocalDateTime;

public class FileSender implements Runnable {
    private Socket socket;
    private File file;
    private long offset;
    private TransferListener listener;
    private TransferRecord record;
    private ObjectMapper objectMapper;
    
    private volatile boolean paused = false;
    private volatile boolean cancelled = false;
    private volatile boolean running = false;

    public FileSender(Socket socket, File file, long offset, TransferRecord record, TransferListener listener) {
        this.socket = socket;
        this.file = file;
        this.offset = offset;
        this.record = record;
        this.listener = listener;
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public void run() {
        running = true;
        try (FileInputStream fis = new FileInputStream(file);
             DataOutputStream dos = new DataOutputStream(socket.getOutputStream());
             DataInputStream dis = new DataInputStream(socket.getInputStream())) {
            
            if (offset > 0) {
                fis.skip(offset);
            }
            
            long totalBytes = file.length();
            long transferredBytes = offset;
            byte[] buffer = new byte[TransferProtocol.CHUNK_SIZE];
            long lastTime = System.currentTimeMillis();
            long lastTransferred = transferredBytes;
            
            while (running && transferredBytes < totalBytes) {
                if (cancelled) {
                    sendCommand(dos, TransferProtocol.TYPE_CANCEL);
                    if (listener != null) {
                        listener.onStatusChanged(TransferRecord.TransferStatus.CANCELLED);
                    }
                    record.setStatus(TransferRecord.TransferStatus.CANCELLED);
                    record.setTransferredBytes(transferredBytes);
                    break;
                }
                
                if (paused) {
                    synchronized (this) {
                        while (paused && running) {
                            wait(1000);
                        }
                    }
                }
                
                int bytesRead = fis.read(buffer);
                if (bytesRead == -1) {
                    break;
                }
                
                dos.write(buffer, 0, bytesRead);
                dos.flush();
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
                sendCommand(dos, TransferProtocol.TYPE_COMPLETE);
                record.setStatus(TransferRecord.TransferStatus.COMPLETED);
                record.setEndTime(LocalDateTime.now());
                record.setTransferredBytes(transferredBytes);
                
                if (listener != null) {
                    listener.onComplete();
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
    
    private void sendCommand(DataOutputStream dos, String command) throws IOException {
        TransferProtocol cmd = new TransferProtocol();
        cmd.setType(command);
        String json = objectMapper.writeValueAsString(cmd);
        dos.writeUTF(json);
    }

    public synchronized void pause() {
        paused = true;
        if (listener != null) {
            listener.onStatusChanged(TransferRecord.TransferStatus.PAUSED);
        }
    }

    public synchronized void resume() {
        paused = false;
        if (listener != null) {
            listener.onStatusChanged(TransferRecord.TransferStatus.TRANSFERRING);
        }
        notifyAll();
    }

    public void cancel() {
        cancelled = true;
        running = false;
    }

    public TransferRecord getRecord() {
        return record;
    }

    public boolean isPaused() {
        return paused;
    }

    public boolean isRunning() {
        return running;
    }
}
