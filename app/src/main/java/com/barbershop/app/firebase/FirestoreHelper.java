package com.barbershop.app.firebase;

import com.barbershop.app.models.*;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class FirestoreHelper {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public Task<List<Service>> getServices() {
        return db.collection("services")
                .get()
                .continueWith(
                        task -> {
                            List<Service> services = task.getResult().toObjects(Service.class);
                            services.removeIf(
                                    service ->
                                            service.getName() == null
                                                    || service.getName().trim().isEmpty());
                            // Резервный учебный каталог не записывается в облако.
                            if (services.isEmpty()) {
                                services.add(new Service("Мужская стрижка", 800, ""));
                                services.add(new Service("Борода и стайлинг", 500, ""));
                                services.add(new Service("Комплексная услуга", 1200, ""));
                            }
                            return services;
                        });
    }

    public Task<List<Barber>> getBarbers(boolean withRating) {
        return db.collection("barbers")
                .get()
                .continueWithTask(
                        task -> {
                            List<Barber> barbers = task.getResult().toObjects(Barber.class);
                            barbers.removeIf(
                                    barber ->
                                            barber.getName() == null
                                                    || barber.getName().trim().isEmpty());
                            if (barbers.isEmpty()) {
                                for (String name : new String[] {"Александр", "Иван", "Максим"}) {
                                    Barber barber = new Barber(name, "Мастер барбершопа");
                                    barber.documentId = "demo-" + name;
                                    barbers.add(barber);
                                }
                            }
                            // Для выбора мастера отзывы не нужны.
                            if (!withRating)
                                return Tasks.forResult(barbers);
                            return db.collection("ratings").get()
                                    .continueWith(
                                            ratings -> {
                                                Map<String, Barber> byId = new HashMap<>();
                                                for (Barber barber : barbers)
                                                    byId.put(barber.documentId, barber);
                                                for (DocumentSnapshot score : ratings.getResult()) {
                                                    Barber barber = byId.get(score.getString("barberId"));
                                                    Double rating = score.getDouble("rating");
                                                    if (barber != null && rating != null)
                                                        barber.addRating(rating.floatValue());
                                                }
                                                return barbers;
                                            });
                        });
    }

    public Task<List<Review>> getReviews() {
        return db.collection("reviews")
                .get()
                .continueWith(task -> task.getResult().toObjects(Review.class));
    }

    public Task<List<Appointment>> getAppointments(FirebaseUser user, boolean all) {
        Query query = db.collection("appointments");
        // Для клиента фильтр применяется до загрузки документов.
        if (!all) query = query.whereEqualTo("ownerId", user.getUid());
        return query.get()
                .continueWith(
                        task -> {
                            List<Appointment> visits =
                                    task.getResult().toObjects(Appointment.class);
                            if (all) {
                                var now = LocalDateTime.now(SALON);
                                visits.removeIf(visit -> {
                                    LocalDateTime start = visit.start();
                                    return start == null || start.isBefore(now);
                                });
                                visits.sort(Comparator.comparing(Appointment::start));
                            }
                            return visits;
                        });
    }

    public Task<Void> deleteAppointment(String id) {
        DocumentReference visit = db.collection("appointments").document(id);
        if (!id.contains(":")) return visit.delete(); // Старые UUID без слота
        return db.batch().delete(visit).delete(db.collection("slots").document(id)).commit();
    }

    public Task<Void> deleteReview(String id) {
        return db.batch()
                .delete(db.collection("reviews").document(id))
                .delete(db.collection("ratings").document(id))
                .commit();
    }

    public Task<?> addService(Service service) {
        return db.collection("services").add(service);
    }

    public Task<?> addBarber(Barber barber) {
        return db.collection("barbers").add(barber);
    }

    public Task<Void> deleteService(String id) {
        return db.collection("services").document(id).delete();
    }

    public Task<Void> deleteBarber(String id) {
        return db.collection("barbers").document(id).delete();
    }

    public static final ZoneId SALON = ZoneId.of("Asia/Yekaterinburg");
    public static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT);

    private String slotId(String barberId, LocalDate day, LocalTime time) {
        return day.format(DATE) + "_" + time + "_" + barberId;
    }

    public Task<List<LocalTime>> availableTimes(String barberId, LocalDate day) {
        Map<LocalTime, Task<DocumentSnapshot>> reads = new LinkedHashMap<>();
        LocalDateTime now = LocalDateTime.now(SALON);
        for (int hour = 10; hour <= 18; hour += 2) {
            LocalTime time = LocalTime.of(hour, 0);
            if (day.atTime(time).isAfter(now)) {
                reads.put(time, db.collection("slots").document(slotId(barberId, day, time))
                        .get(Source.SERVER));
            }
        }
        return Tasks.whenAll(reads.values()).continueWith(task -> {
            task.getResult();
            List<LocalTime> free = new ArrayList<>();
            reads.forEach((time, read) -> {
                if (!read.getResult().exists() && day.atTime(time).isAfter(LocalDateTime.now(SALON)))
                    free.add(time);
            });
            return free;
        });
    }

    public Task<Void> addAppointment(FirebaseUser user, String service, String barber,
            String barberId, LocalDate day, LocalTime time) {
        String id = slotId(barberId, day, time);
        Map<String, Object> data = new HashMap<>();
        data.put("service", service);
        data.put("barber", barber);
        data.put("barberId", barberId);
        data.put("date", day.format(DATE));
        data.put("time", time.toString());
        data.put("startAt", Date.from(day.atTime(time).atZone(SALON).toInstant()));
        data.put("ownerId", user.getUid());
        data.put("clientEmail", user.getEmail());
        DocumentReference slot = db.collection("slots").document(id);
        return db.runTransaction(transaction -> {
            if (transaction.get(slot).exists())
                throw new FirebaseFirestoreException("Время занято",
                        FirebaseFirestoreException.Code.ALREADY_EXISTS);
            transaction.set(slot, Collections.singletonMap("busy", true));
            transaction.set(db.collection("appointments").document(id), data);
            return null;
        });
    }

    public Task<Void> addReview(
            String id, FirebaseUser user, String barberId, String name, String text, float rating) {
        Map<String, Object> data = new HashMap<>();
        data.put("userName", user.getEmail());
        data.put("comment", text);
        data.put("rating", rating);
        data.put("barberId", barberId);
        data.put("barberName", name);
        data.put("ownerId", user.getUid());
        data.put("createdAt", FieldValue.serverTimestamp());
        Map<String, Object> score = new HashMap<>();
        score.put("barberId", barberId);
        score.put("rating", rating);
        return db.batch()
                .set(db.collection("reviews").document(id), data)
                .set(db.collection("ratings").document(id), score)
                .commit();
    }
}
