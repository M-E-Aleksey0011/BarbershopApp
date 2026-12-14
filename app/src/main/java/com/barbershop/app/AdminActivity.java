package com.barbershop.app;

import android.os.Bundle;
import android.widget.*;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.barbershop.app.firebase.FirestoreHelper;
import com.barbershop.app.models.*;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;

import java.util.*;

public class AdminActivity extends AppCompatActivity {
    private final FirestoreHelper db = new FirestoreHelper();

    // Определяет меню. Права на данные должны проверяться правилами Firestore по UID.
    static boolean isAdmin() {
        var user = FirebaseAuth.getInstance().getCurrentUser();
        return user != null && "5RgNxmWHdFaOm2kygklVCPx7Eoc2".equals(user.getUid());
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!isAdmin()) {
            finish();
            return;
        }
        setContentView(R.layout.activity_admin);
        findViewById(R.id.adminBarbers).setOnClickListener(v -> manageCatalog(true));
        findViewById(R.id.adminServices).setOnClickListener(v -> manageCatalog(false));
        findViewById(R.id.adminAppointments).setOnClickListener(v -> showAppointments());
        findViewById(R.id.adminReviews).setOnClickListener(v -> showReviews());
        findViewById(R.id.adminLogout).setOnClickListener(v -> HomeActivity.logout(this));
    }

    private boolean ready(Task<?> task) {
        if (isFinishing() || isDestroyed() || !isAdmin()) return false;
        if (task.isSuccessful()) return true;
        toast("Не удалось выполнить запрос. Проверьте сеть и права доступа");
        return false;
    }

    private void manageCatalog(boolean masters) {
        Task<? extends List<?>> query = masters ? db.getBarbers(true) : db.getServices();
        query.addOnCompleteListener(
                task -> {
                    if (!ready(task)) return;
                    var rows = task.getResult();
                    String[] labels = new String[rows.size() + 1];
                    labels[0] = masters ? "＋ Добавить мастера" : "＋ Добавить услугу";
                    for (int i = 0; i < rows.size(); i++) {
                        if (rows.get(i) instanceof Barber barber)
                            labels[i + 1] =
                                    String.format(
                                            Locale.US,
                                            "%s — рейтинг %.1f",
                                            barber.getName(),
                                            barber.getRating());
                        else {
                            Service service = (Service) rows.get(i);
                            labels[i + 1] = service.getName() + " — " + service.getPrice() + " ₽";
                        }
                    }
                    new AlertDialog.Builder(this)
                            .setTitle(masters ? R.string.barbers : R.string.services)
                            .setItems(
                                    labels,
                                    (dialog, index) -> {
                                        if (index == 0) {
                                            addItem(masters);
                                            return;
                                        }
                                        Object row = rows.get(index - 1);
                                        String id =
                                                masters
                                                        ? ((Barber) row).documentId
                                                        : ((Service) row).documentId;
                                        if (id == null || id.startsWith("demo-")) {
                                            toast(
                                                    "Учебный пример. Добавьте свой каталог через"
                                                            + " плюс.");
                                            return;
                                        }
                                        confirmDelete(
                                                masters ? "Удалить мастера?" : "Удалить услугу?",
                                                () ->
                                                        masters
                                                                ? db.deleteBarber(id)
                                                                : db.deleteService(id),
                                                () -> manageCatalog(masters));
                                    })
                            .show();
                });
    }

    private void addItem(boolean masters) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(24, 12, 24, 12);
        EditText name = new EditText(this);
        name.setHint(masters ? "Имя мастера" : "Название");
        EditText details = new EditText(this);
        details.setHint(masters ? "Специализация" : "Стоимость");
        form.addView(name);
        form.addView(details);
        EditText description = masters ? null : new EditText(this);
        if (description != null) {
            details.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            description.setHint("Описание");
            form.addView(description);
        }
        AlertDialog dialog =
                new AlertDialog.Builder(this)
                        .setTitle(masters ? "Новый мастер" : "Новая услуга")
                        .setView(form)
                        .setPositiveButton("Добавить", null)
                        .setNegativeButton("Отмена", null)
                        .show();
        Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        save.setOnClickListener(
                v -> {
                    String title = name.getText().toString().trim();
                    String value = details.getText().toString().trim();
                    if (title.isEmpty()) {
                        name.setError("Заполните поле");
                        return;
                    }
                    Task<?> operation;
                    if (description == null) operation = db.addBarber(new Barber(title, value));
                    else {
                        int price;
                        try {
                            price = Integer.parseInt(value);
                        } catch (NumberFormatException invalid) {
                            price = 0;
                        }
                        if (price <= 0) {
                            details.setError("Введите положительную стоимость");
                            return;
                        }
                        operation =
                                db.addService(
                                        new Service(
                                                title,
                                                price,
                                                description.getText().toString().trim()));
                    }
                    save.setEnabled(false);
                    operation.addOnCompleteListener(
                            task -> {
                                save.setEnabled(true);
                                if (ready(task) && dialog.isShowing()) {
                                    dialog.dismiss();
                                    toast(masters ? "Мастер добавлен" : "Услуга добавлена");
                                    manageCatalog(masters);
                                }
                            });
                });
    }

    private void showAppointments() {
        var user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        db.getAppointments(user, true)
                .addOnCompleteListener(
                        task -> {
                            if (!ready(task)) return;
                            StringBuilder summary = new StringBuilder();
                            for (Appointment visit : task.getResult()) {
                                if (visit.clientEmail != null)
                                    summary.append(visit.clientEmail).append("\n");
                                summary.append(
                                                getString(
                                                        R.string.visit,
                                                        visit.getService(),
                                                        visit.getBarber(),
                                                        visit.getDate(),
                                                        visit.getTime()))
                                        .append("\n\n");
                            }
                            new AlertDialog.Builder(this)
                                    .setTitle(R.string.upcoming)
                                    .setMessage(summary.length() == 0 ? "Записей нет" : summary)
                                    .setPositiveButton("Закрыть", null)
                                    .show();
                        });
    }

    private void showReviews() {
        db.getReviews()
                .addOnCompleteListener(
                        task -> {
                            if (!ready(task)) return;
                            var reviews = task.getResult();
                            if (reviews.isEmpty()) {
                                toast("Отзывов пока нет");
                                return;
                            }
                            String[] labels = new String[reviews.size()];
                            for (int i = 0; i < reviews.size(); i++) {
                                Review review = reviews.get(i);
                                String master =
                                        review.barberName == null
                                                ? "Мастер не указан"
                                                : review.barberName;
                                String author =
                                        review.getUserName() == null
                                                ? "Клиент"
                                                : review.getUserName();
                                String date =
                                        review.getCreatedAt() == null
                                                ? ""
                                                : java.text.DateFormat.getDateInstance()
                                                        .format(review.getCreatedAt().toDate());
                                labels[i] =
                                        master
                                                + " • "
                                                + author
                                                + " • "
                                                + date
                                                + " • "
                                                + review.getRating()
                                                + " ★\n"
                                                + review.getComment();
                            }
                            new AlertDialog.Builder(this)
                                    .setTitle(R.string.reviews)
                                    .setAdapter(
                                            new ArrayAdapter<>(
                                                    this,
                                                    android.R.layout.simple_list_item_1,
                                                    labels),
                                            (dialog, index) ->
                                                    confirmDelete(
                                                            "Удалить отзыв?",
                                                            () ->
                                                                    db.deleteReview(
                                                                            reviews.get(index)
                                                                                    .documentId),
                                                            this::showReviews))
                                    .setPositiveButton("Закрыть", null)
                                    .show();
                        });
    }

    private void confirmDelete(
            String title, java.util.function.Supplier<Task<Void>> delete, Runnable reload) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setPositiveButton(
                        "Удалить",
                        (dialog, index) ->
                                delete.get()
                                        .addOnCompleteListener(
                                                task -> {
                                                    if (ready(task)) {
                                                        toast("Удалено");
                                                        reload.run();
                                                    }
                                                }))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
