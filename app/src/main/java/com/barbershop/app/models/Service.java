package com.barbershop.app.models;

public class Service {
    @com.google.firebase.firestore.DocumentId public String documentId;
    private String name, description;
    private int price;

    public Service() {}

    public Service(String name, int price, String description) {
        this.name = name;
        this.price = price;
        this.description = description;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public int getPrice() {
        return price;
    }
}
