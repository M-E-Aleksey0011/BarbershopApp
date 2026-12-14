package com.barbershop.app.models;

import com.google.firebase.Timestamp;

@com.google.firebase.firestore.IgnoreExtraProperties
public class Review {
    @com.google.firebase.firestore.DocumentId public String documentId;
    private String userName, comment;
    private float rating;
    public String barberName;
    private Timestamp createdAt;

    public Review() {}

    public String getUserName() {
        return userName;
    }

    public String getComment() {
        return comment;
    }

    public float getRating() {
        return rating;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }
}
