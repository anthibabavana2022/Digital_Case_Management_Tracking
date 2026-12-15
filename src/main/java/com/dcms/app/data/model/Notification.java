package com.dcms.app.data.model;

import com.google.firebase.Timestamp;

public class Notification {
    public String notificationId;
    public String recipientId;
    public String type;
    public String title;
    public String message;
    public String caseId;
    public String relatedDocumentId;
    public boolean isRead;
    public Timestamp createdAt;

    public Notification() {
    }
}
