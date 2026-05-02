package com.filetransfer.network;

import com.filetransfer.entity.TransferRecord;

public interface TransferListener {
    void onProgress(long transferredBytes, long totalBytes, double speed);
    void onStatusChanged(TransferRecord.TransferStatus status);
    void onComplete();
    void onError(String message);
    void onConfirmationRequest(TransferProtocol request, ConfirmationCallback callback);
    
    interface ConfirmationCallback {
        void accept();
        void decline();
    }
}
