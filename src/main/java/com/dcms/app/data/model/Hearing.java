package com.dcms.app.data.model;

import com.google.firebase.Timestamp;

public class Hearing {
    public String hearingId;
    public String caseId;
    public Timestamp hearingDate;
    public String courtName;
    public String courtRoom;
    public String judgeName;
    public String purpose;
    public String notes;
    public String status;
    public Timestamp createdAt;
    public Timestamp updatedAt;

    public Hearing() {
    }
}
