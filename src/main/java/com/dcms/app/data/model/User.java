package com.dcms.app.data.model;

import com.google.firebase.Timestamp;

public class User {
    public String uid;
    public String name;
    public String email;
    public String phone;
    public String role;
    public String profileImageUrl;
    public boolean isActive;
    public String status;
    public Timestamp createdAt;
    public Timestamp updatedAt;

    public User() {
    }
}
