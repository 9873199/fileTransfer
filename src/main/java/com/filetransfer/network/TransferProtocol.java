package com.filetransfer.network;

public class TransferProtocol {
    public static final int HEADER_SIZE = 1024;
    public static final int CHUNK_SIZE = 8192;
    
    public static final String TYPE_REQUEST = "REQUEST";
    public static final String TYPE_RESPONSE = "RESPONSE";
    public static final String TYPE_DATA = "DATA";
    public static final String TYPE_PAUSE = "PAUSE";
    public static final String TYPE_RESUME = "RESUME";
    public static final String TYPE_CANCEL = "CANCEL";
    public static final String TYPE_COMPLETE = "COMPLETE";
    
    public static final String RESPONSE_ACCEPT = "ACCEPT";
    public static final String RESPONSE_DECLINE = "DECLINE";
    public static final String RESPONSE_RESUME = "RESUME";

    private String type;
    private String fileName;
    private long fileSize;
    private long offset;
    private String response;
    private String senderId;
    private String senderName;

    public TransferProtocol() {}

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public long getFileSize() {
        return fileSize;
    }

    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }

    public long getOffset() {
        return offset;
    }

    public void setOffset(long offset) {
        this.offset = offset;
    }

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response;
    }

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
}
