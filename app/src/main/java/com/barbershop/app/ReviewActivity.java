package com.barbershop.app;

import android.os.Bundle;
import android.widget.*;

import androidx.appcompat.app.AppCompatActivity;

import com.barbershop.app.firebase.FirestoreHelper;
import com.google.firebase.auth.FirebaseAuth;

public class ReviewActivity extends AppCompatActivity {
    private final FirestoreHelper helper = new FirestoreHelper();
    private Button send;
    private String barber = "", barberId = "";
    // При повторной отправке одной формы используем тот же документ.
    private String requestId = java.util.UUID.randomUUID().toString();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_review);
        Button barberSelect = findViewById(R.id.barberSelect);
        send = findViewById(R.id.send);

        if (state != null) {
            barber = state.getString("barber", barber);
            if (!barber.isEmpty()) barberSelect.setText(barber);
            barberId = state.getString("barberId", barberId);
            requestId = state.getString("requestId", requestId);
        }
        barberSelect.setOnClickListener(
                v ->
                        HomeActivity.chooseBarber(
                                this,
                                barberSelect,
                                helper,
                                chosen -> {
                                    barberId = chosen.documentId;
                                    barber = chosen.getName();
                                    barberSelect.setText(barber);
                                }));
        send.setOnClickListener(v -> submit());
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("barber", barber);
        state.putString("barberId", barberId);
        state.putString("requestId", requestId);
    }

    private void submit() {
        var user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        if (barberId.isEmpty()) {
            Toast.makeText(this, R.string.choose_barber, Toast.LENGTH_SHORT).show();
            return;
        }
        RatingBar rating = findViewById(R.id.rating);
        EditText comment = findViewById(R.id.comment);
        String text = comment.getText().toString().trim();
        if (rating.getRating() < 1) {
            Toast.makeText(this, "Поставьте оценку", Toast.LENGTH_SHORT).show();
            return;
        }
        if (text.isEmpty()) {
            comment.setError(getString(R.string.review_text_required));
            return;
        }
        var task = helper.addReview(requestId, user, barberId, barber, text, rating.getRating());
        CharSequence label = send.getText();
        send.setEnabled(false);
        send.setText("Отправка…");
        // Отсутствие ответа не означает, что Firestore отменил запись.
        Runnable waiting = () -> send.setText("Ожидаем подтверждения. Проверьте сеть");
        send.postDelayed(waiting, 12000);
        task.addOnCompleteListener(
                result -> {
                    send.removeCallbacks(waiting);
                    if (isDestroyed() || isFinishing()) return;
                    if (result.isSuccessful()) {
                        Toast.makeText(getApplicationContext(), "Спасибо за отзыв", Toast.LENGTH_LONG)
                                .show();
                        finish();
                    } else {
                        send.setEnabled(true);
                        send.setText(label);
                        Toast.makeText(
                                        this,
                                        "Не удалось сохранить данные. Проверьте сеть и права"
                                                + " доступа",
                                        Toast.LENGTH_LONG)
                                .show();
                    }
                });
    }
}
