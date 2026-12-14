package com.barbershop.app.models;

public class Barber {
    @com.google.firebase.firestore.DocumentId public String documentId;
    private String name, specialization;
    private double sum = 5;
    private int count = 1;

    public void addRating(float stars) {
        if (stars >= 1 && stars <= 5) {
            sum += stars;
            count++;
        }
    }

    public Barber() {}

    public Barber(String name, String specialization) {
        this.name = name;
        this.specialization = specialization;
    }

    public String getName() {
        return name;
    }

    public String getSpecialization() {
        return specialization;
    }

    // Начальная пятёрка учитывается один раз, даже когда отзывов нет.

    @com.google.firebase.firestore.Exclude
    public double getRating() {
        return Math.round(sum / count * 10) / 10.0;
    }
}
