package com.barbershop.app;

import static com.barbershop.app.firebase.FirestoreHelper.SALON;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.*;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.barbershop.app.firebase.FirestoreHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

public class BookingActivity extends AppCompatActivity {
    private final FirestoreHelper helper = new FirestoreHelper();
    private Button barberSelect, confirm, serviceSelect, dateSelect, timeSelect;
    private String barber = "", service = "", time = "";
    private String barberId = "";
    private LocalDate day;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_booking);
        barberSelect = findViewById(R.id.barberSelect);
        confirm = findViewById(R.id.confirm);
        serviceSelect = findViewById(R.id.serviceSelect);
        timeSelect = findViewById(R.id.timeSelect);
        serviceSelect.setOnClickListener(
                v -> {
                    serviceSelect.setEnabled(false);
                    helper.getServices()
                            .addOnCompleteListener(
                                    task -> {
                                        if (isDestroyed() || isFinishing()) return;
                                        serviceSelect.setEnabled(true);
                                        if (!task.isSuccessful()) {
                                            message("Не удалось загрузить услуги");
                                            return;
                                        }
                                        String[] names =
                                                task.getResult().stream()
                                                        .map(item -> item.getName())
                                                        .toArray(String[]::new);
                                        if (names.length == 0) {
                                            Toast.makeText(
                                                            this,
                                                            "Нет доступных услуг",
                                                            Toast.LENGTH_SHORT)
                                                    .show();
                                            return;
                                        }
                                        new AlertDialog.Builder(this)
                                                .setTitle(R.string.choose_service)
                                                .setItems(
                                                        names,
                                                        (dialog, index) -> {
                                                            service = names[index];
                                                            serviceSelect.setText(service);
                                                        })
                                                .show();
                                    });
                });
        dateSelect = findViewById(R.id.dateSelect);
        dateSelect.setOnClickListener(v -> chooseDate());
        timeSelect.setOnClickListener(v -> chooseTime());
        if (state != null) {
            barber = state.getString("barber", barber);
            if (!barber.isEmpty()) barberSelect.setText(barber);

            barberId = state.getString("barberId", "");
            if (state.containsKey("day")) {
                day = LocalDate.ofEpochDay(state.getLong("day"));
                dateSelect.setText(day.format(FirestoreHelper.DATE));
            }
            service = state.getString("service", service);
            if (!service.isEmpty()) serviceSelect.setText(service);
            time = state.getString("time", time);
            if (future()) timeSelect.setText(time);
            else resetTime();
        }
        barberSelect.setOnClickListener(
                v ->
                        HomeActivity.chooseBarber(
                                this,
                                barberSelect,
                                helper,
                                chosen -> {
                                    if (!chosen.documentId.equals(barberId)) resetTime();
                                    barberId = chosen.documentId;
                                    barber = chosen.getName();
                                    barberSelect.setText(barber);
                                }));
        confirm.setOnClickListener(v -> submit());
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("barber", barber);
        state.putString("barberId", barberId);
        if (day != null) state.putLong("day", day.toEpochDay());
        state.putString("service", service);
        state.putString("time", time);
    }

    private void message(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private boolean future() {
        return day != null && !time.isEmpty()
                && day.atTime(LocalTime.parse(time)).isAfter(LocalDateTime.now(SALON));
    }

    private void resetTime() {
        time = "";
        timeSelect.setText(R.string.select_time);
    }

    private void chooseDate() {
        LocalDate today = LocalDate.now(SALON);
        LocalDate initial = day == null || day.isBefore(today) ? today : day;
        var dialog = new DatePickerDialog(this, (picker, y, m, d) -> {
            LocalDate selected = LocalDate.of(y, m + 1, d);
            if (selected.isBefore(LocalDate.now(SALON))) {
                message("Выберите сегодняшний день или более позднюю дату");
                return;
            }
            if (!selected.equals(day)) resetTime();
            day = selected;
            dateSelect.setText(day.format(FirestoreHelper.DATE));
        }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        dialog.getDatePicker().setMinDate(today.atStartOfDay(ZoneId.systemDefault())
                .toInstant().toEpochMilli());
        dialog.show();
    }

    private void busy(boolean value) {
        for (Button b : new Button[]{confirm, serviceSelect, barberSelect, dateSelect, timeSelect})
            b.setEnabled(!value);
    }

    private void chooseTime() {
        if (barberId.isEmpty() || day == null) {
            message("Сначала выберите мастера и дату");
            return;
        }
        resetTime();
        busy(true);
        timeSelect.setText("Проверяем свободное время…");
        helper.availableTimes(barberId, day).addOnCompleteListener(task -> {
            if (isDestroyed() || isFinishing()) return;
            busy(false);
            resetTime();
            if (!task.isSuccessful()) {
                message("Не удалось загрузить расписание. Проверьте подключение");
                return;
            }
            String[] times = task.getResult().stream().map(LocalTime::toString).toArray(String[]::new);
            if (times.length == 0) {
                message("Свободного времени нет. Выберите другую дату или мастера");
                return;
            }
            new AlertDialog.Builder(this).setTitle("Время приёма (Екатеринбург)")
                    .setItems(times, (dialog, index) -> {
                        time = times[index];
                        if (future()) timeSelect.setText(time);
                        else {
                            resetTime();
                            message("Это время уже прошло");
                        }
                    }).show();
        });
    }

    private void submit() {
        var user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        if (service.isEmpty() || barberId.isEmpty() || day == null || time.isEmpty()) {
            message(getString(R.string.select_all));
            return;
        }
        if (!future()) {
            resetTime();
            message("Время уже прошло. Выберите другое время");
            return;
        }
        busy(true);
        confirm.setText("Подтверждаем запись…");
        helper.addAppointment(user, service, barber, barberId, day, LocalTime.parse(time))
                .addOnCompleteListener(task -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (task.isSuccessful()) {
                        message(getString(R.string.appointment_created));
                        finish();
                        return;
                    }
                    busy(false);
                    confirm.setText(R.string.confirm_booking);
                    boolean taken = task.getException() instanceof FirebaseFirestoreException error
                            && error.getCode() == FirebaseFirestoreException.Code.ALREADY_EXISTS;
                    resetTime();
                    message(taken ? "Время уже занято. Выберите другое время"
                            : "Запись не подтверждена. Проверьте сеть и выберите время заново");
                });
    }
}
