package com.dcms.app.data.model;

import com.google.firebase.Timestamp;

public class Case {
    public String caseId;
    public String caseNumber;
    public String title;
    public String description;
    public String clientId;
    public String advocateId;
    public String category;
    public String courtName;
    public String courtPlace;
    public Timestamp filingDate;
    public String status;
    public String priority;
    public String createdBy;
    public Timestamp createdAt;
    public Timestamp updatedAt;

    public Case() {
    }
}
