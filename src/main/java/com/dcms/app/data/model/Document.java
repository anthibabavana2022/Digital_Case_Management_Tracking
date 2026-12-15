package com.dcms.app.data.model;

import com.google.firebase.Timestamp;

public class Document {
    public String documentId;
    public String caseId;
    public String uploadedBy;
    public String title;
    public String description;
    public String fileName;
    public String fileType;
    public long fileSize;
    public String storagePath;
    public String downloadUrl;
    public Timestamp uploadedAt;

    public Document() {
    }
}
