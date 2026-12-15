package com.dcms.app.data.model;

import com.google.firebase.Timestamp;
import java.util.List;

public class Advocate {
    public String uid;
    public String name;
    public String email;
    public String phone;
    public String barCouncilNumber;
    public List<String> specializations;
    public int experienceYears;
    public String officeAddress;
    public String profileImageUrl;
    public boolean isVerified;
    public boolean isAvailable;
    public String status;
    public Timestamp createdAt;
    public Timestamp updatedAt;

    public Advocate() {
    }
}
