package com.barbershop.app.adapters;

import android.view.*;
import android.widget.*;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.barbershop.app.R;
import com.barbershop.app.firebase.FirestoreHelper;
import com.barbershop.app.models.Appointment;

import java.util.List;

public class AppointmentAdapter extends RecyclerView.Adapter<AppointmentAdapter.ViewHolder> {
    private final java.util.Set<String> pending = new java.util.HashSet<>();
    private final List<Appointment> list;
    private final FirestoreHelper helper;

    public AppointmentAdapter(List<Appointment> list, FirestoreHelper helper) {
        this.list = list;
        this.helper = helper;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new ViewHolder(
                LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_appointment, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Appointment visit = list.get(position);
        holder.text.setText(
                holder.itemView
                        .getContext()
                        .getString(
                                R.string.visit,
                                visit.getService(),
                                visit.getBarber(),
                                visit.getDate(),
                                visit.getTime()));
        holder.cancel.setEnabled(!pending.contains(visit.documentId));
        holder.cancel.setOnClickListener(
                view -> {
                    if (!pending.add(visit.documentId)) return;
                    view.setEnabled(false);
                    helper.deleteAppointment(visit.documentId)
                            .addOnCompleteListener(
                                    task -> {
                                        pending.remove(visit.documentId);
                                        // Пока шёл запрос, соседнюю запись могли отменить.
                                        int index = list.indexOf(visit);
                                        if (index < 0) return;
                                        if (task.isSuccessful()) {
                                            list.remove(index);
                                            notifyItemRemoved(index);
                                        } else {
                                            notifyItemChanged(index);
                                            Toast.makeText(
                                                            view.getContext(),
                                                            "Не удалось отменить запись",
                                                            Toast.LENGTH_LONG)
                                                    .show();
                                        }
                                    });
                });
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView text;
        final Button cancel;

        ViewHolder(View v) {
            super(v);
            text = v.findViewById(R.id.appointmentText);
            cancel = v.findViewById(R.id.cancelAppointment);
        }
    }
}
