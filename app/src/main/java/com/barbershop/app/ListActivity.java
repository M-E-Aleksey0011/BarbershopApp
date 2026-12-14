package com.barbershop.app;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.barbershop.app.adapters.AppointmentAdapter;
import com.barbershop.app.adapters.BarberAdapter;
import com.barbershop.app.adapters.ServiceAdapter;
import com.barbershop.app.firebase.FirestoreHelper;
import com.google.firebase.auth.FirebaseAuth;

public class ListActivity extends AppCompatActivity {
    private RecyclerView list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_list);
        var user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        int title = getIntent().getIntExtra("title", R.string.my_visits);
        TextView heading = findViewById(R.id.listTitle);
        heading.setText(title);
        list = findViewById(R.id.items);
        list.setLayoutManager(new LinearLayoutManager(this));
        FirestoreHelper helper = new FirestoreHelper();
        if (title == R.string.services) {
            helper.getServices()
                    .addOnSuccessListener(items -> show(new ServiceAdapter(items)))
                    .addOnFailureListener(this::showError);
        } else if (title == R.string.barbers_title) {
            helper.getBarbers(true)
                    .addOnSuccessListener(items -> show(new BarberAdapter(items)))
                    .addOnFailureListener(this::showError);
        } else {
            helper.getAppointments(user, false)
                    .addOnSuccessListener(items -> show(new AppointmentAdapter(items, helper)))
                    .addOnFailureListener(this::showError);
        }
    }

    private void show(RecyclerView.Adapter<?> adapter) {
        if (isDestroyed() || isFinishing()) return;
        list.setAdapter(adapter);
        if (adapter.getItemCount() == 0)
            Toast.makeText(this, "Список пуст", Toast.LENGTH_SHORT).show();
    }

    private void showError(Exception error) {
        if (!isDestroyed() && !isFinishing())
            Toast.makeText(
                            this,
                            "Не удалось загрузить список. Проверьте сеть и доступ к Firestore",
                            Toast.LENGTH_LONG)
                    .show();
    }
}
