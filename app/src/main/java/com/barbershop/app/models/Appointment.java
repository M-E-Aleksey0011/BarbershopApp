package com.barbershop.app.models;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

@com.google.firebase.firestore.IgnoreExtraProperties
public class Appointment {
    private static final DateTimeFormatter START =
            DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm", Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT);

    public String clientEmail;
    private String service;
    private String barber;
    private String date;
    private String time;
    @com.google.firebase.firestore.DocumentId public String documentId;

    public Appointment() {}

    public LocalDateTime start() {
        try {
            return LocalDateTime.parse(date + " " + time, START);
        } catch (DateTimeParseException invalid) {
            return null;
        }
    }

    public String getService() {
        return service;
    }

    public String getBarber() {
        return barber;
    }

    public String getDate() {
        return date;
    }

    public String getTime() {
        return time;
    }
}
