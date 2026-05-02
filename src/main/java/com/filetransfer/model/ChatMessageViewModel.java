package com.filetransfer.model;

import com.filetransfer.entity.ChatMessage;

import java.time.format.DateTimeFormatter;

public class ChatMessageViewModel {
    private ChatMessage message;
    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm:ss");

    public ChatMessageViewModel(ChatMessage message) {
        this.message = message;
    }

    public String getContent() {
        return message.getContent();
    }

    public String getTimestamp() {
        if (message.getTimestamp() != null) {
            return message.getTimestamp().format(formatter);
        }
        return "";
    }

    public boolean isReceived() {
        return message.isReceived();
    }

    public ChatMessage getMessage() {
        return message;
    }

    @Override
    public String toString() {
        if (message.isReceived()) {
            return "[" + getTimestamp() + "] " + getContent();
        } else {
            return "[" + getTimestamp() + "] 我: " + getContent();
        }
    }
}
