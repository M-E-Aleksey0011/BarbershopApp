package com.barbershop.app;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.barbershop.app.firebase.FirestoreHelper;
import com.barbershop.app.models.Barber;
import com.google.firebase.auth.FirebaseAuth;

public class HomeActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_home);
        findViewById(R.id.services).setOnClickListener(v -> openList(R.string.services));
        findViewById(R.id.barbers).setOnClickListener(v -> openList(R.string.barbers_title));
        findViewById(R.id.booking)
                .setOnClickListener(v -> startActivity(new Intent(this, BookingActivity.class)));
        findViewById(R.id.profile)
                .setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        findViewById(R.id.appointments).setOnClickListener(v -> openList(R.string.my_visits));
        findViewById(R.id.reviews)
                .setOnClickListener(v -> startActivity(new Intent(this, ReviewActivity.class)));
        findViewById(R.id.logout).setOnClickListener(v -> logout(this));
    }

    private void openList(int title) {
        startActivity(new Intent(this, ListActivity.class).putExtra("title", title));
    }

    static void logout(AppCompatActivity screen) {
        FirebaseAuth.getInstance().signOut();
        screen.startActivity(
                new Intent(screen, LoginActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    static void chooseBarber(
            AppCompatActivity screen, Button button, FirestoreHelper helper,
            java.util.function.Consumer<Barber> select) {
        button.setEnabled(false);
        helper.getBarbers(false)
                .addOnCompleteListener(
                        task -> {
                            if (screen.isDestroyed() || screen.isFinishing()) return;
                            button.setEnabled(true);
                            if (!task.isSuccessful() || task.getResult().isEmpty()) {
                                Toast.makeText(
                                                screen,
                                                task.isSuccessful()
                                                        ? "Нет доступных мастеров"
                                                        : "Не удалось загрузить мастеров",
                                                Toast.LENGTH_LONG)
                                        .show();
                                return;
                            }
                            var barbers = task.getResult();
                            String[] names =
                                    barbers.stream().map(Barber::getName).toArray(String[]::new);
                            new androidx.appcompat.app.AlertDialog.Builder(screen)
                                    .setTitle(R.string.choose_barber)
                                    .setItems(
                                            names,
                                            (dialog, index) -> select.accept(barbers.get(index)))
                                    .show();
                        });
    }
}
