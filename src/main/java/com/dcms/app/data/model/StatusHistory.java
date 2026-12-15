package com.dcms.app.data.model;

import com.google.firebase.Timestamp;

public class StatusHistory {
    public String historyId;
    public String caseId;
    public String previousStatus;
    public String newStatus;
    public String changedBy;
    public String comment;
    public Timestamp changedAt;

    public StatusHistory() {
    }
}
