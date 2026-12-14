package com.barbershop.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.barbershop.app.R;
import com.barbershop.app.models.Barber;

import java.util.List;

public class BarberAdapter extends RecyclerView.Adapter<BarberAdapter.ViewHolder> {

    private final List<Barber> list;

    public BarberAdapter(List<Barber> list) {
        this.list = list;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view =
                LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_barber, parent, false);

        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Barber barber = list.get(position);

        holder.name.setText(barber.getName());
        holder.spec.setText(
                holder.itemView
                        .getContext()
                        .getString(
                                R.string.spec,
                                barber.getSpecialization() == null
                                        ? ""
                                        : barber.getSpecialization(),
                                String.format(java.util.Locale.US, "%.1f", barber.getRating())));
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        final TextView name, spec;

        ViewHolder(View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.barberName);
            spec = itemView.findViewById(R.id.barberSpec);
        }
    }
}
