package com.dcms.app.ui.admin;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dcms.app.R;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class PendingAdvocateAdapter extends RecyclerView.Adapter<PendingAdvocateAdapter.ViewHolder> {
    public interface ActionListener {
        void onAction(DocumentSnapshot advocate, boolean approved);
    }

    private final List<DocumentSnapshot> items = new ArrayList<>();
    private final ActionListener actionListener;

    public PendingAdvocateAdapter(ActionListener actionListener) {
        this.actionListener = actionListener;
    }

    public void submit(List<DocumentSnapshot> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_pending_advocate, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DocumentSnapshot document = items.get(position);
        holder.name.setText(value(document.getString("name"), "Advocate"));
        holder.enrolment.setText(value(
                document.getString("barCouncilNumber"),
                "Enrolment not provided"));
        holder.email.setText(value(document.getString("email"), "Email not provided"));
        holder.phone.setText(value(document.getString("phone"), "Phone not provided"));
        holder.approve.setOnClickListener(view ->
                actionListener.onAction(document, true));
        holder.reject.setOnClickListener(view ->
                actionListener.onAction(document, false));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String value(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView enrolment;
        final TextView email;
        final TextView phone;
        final MaterialButton approve;
        final MaterialButton reject;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.textAdvocateName);
            enrolment = itemView.findViewById(R.id.textAdvocateEnrolment);
            email = itemView.findViewById(R.id.textAdvocateEmail);
            phone = itemView.findViewById(R.id.textAdvocatePhone);
            approve = itemView.findViewById(R.id.buttonApprove);
            reject = itemView.findViewById(R.id.buttonReject);
        }
    }
}
