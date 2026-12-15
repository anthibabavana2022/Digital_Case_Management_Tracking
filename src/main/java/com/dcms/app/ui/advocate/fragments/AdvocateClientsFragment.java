package com.dcms.app.ui.advocate.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dcms.app.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AdvocateClientsFragment extends Fragment {
    private FirebaseFirestore firestore;
    private ClientAdapter adapter;
    private final List<ClientRecord> allClients = new ArrayList<>();
    private String searchQuery = "";
    private CircularProgressIndicator progress;
    private TextView emptyView;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_advocate_clients, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        progress = view.findViewById(R.id.advocateClientsProgress);
        emptyView = view.findViewById(R.id.textAdvocateClientsEmpty);

        RecyclerView recycler = view.findViewById(R.id.listAdvocateClients);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ClientAdapter();
        recycler.setAdapter(adapter);

        SearchView search = view.findViewById(R.id.searchAdvocateClients);
        search.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                searchQuery = query == null ? "" : query;
                applySearch();
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                searchQuery = newText == null ? "" : newText;
                applySearch();
                return true;
            }
        });

        loadClients();
    }

    private void loadClients() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            progress.setVisibility(View.GONE);
            emptyView.setVisibility(View.VISIBLE);
            return;
        }

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        progress.setVisibility(View.VISIBLE);
        firestore.collection("cases")
                .whereEqualTo("advocateId", uid)
                .get()
                .addOnSuccessListener(caseSnapshot -> {
                    allClients.clear();
                    for (DocumentSnapshot caseDocument :
                            caseSnapshot.getDocuments()) {
                        String clientId =
                                caseDocument.getString("clientId");
                        if (clientId == null || clientId.isEmpty()) continue;
                        boolean duplicate = false;
                        for (ClientRecord client : allClients) {
                            if (clientId.equals(client.uid)) {
                                duplicate = true;
                                break;
                            }
                        }
                        if (duplicate) continue;

                        allClients.add(new ClientRecord(
                                clientId,
                                value(caseDocument.getString("clientName"), "Client"),
                                value(caseDocument.getString("clientPhone"), ""),
                                value(caseDocument.getString("clientEmail"), "")));
                    }
                    progress.setVisibility(View.GONE);
                    applySearch();
                })
                .addOnFailureListener(error -> {
                    progress.setVisibility(View.GONE);
                    emptyView.setText(R.string.error_profile);
                    emptyView.setVisibility(View.VISIBLE);
                });
    }

    private void applySearch() {
        String query = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<ClientRecord> filtered = new ArrayList<>();
        for (ClientRecord client : allClients) {
            String searchable = (
                    client.name + " "
                    + client.email + " "
                    + client.phone)
                    .toLowerCase(Locale.ROOT);
            if (query.isEmpty() || searchable.contains(query)) {
                filtered.add(client);
            }
        }
        adapter.submit(filtered);
        emptyView.setText(R.string.no_assigned_clients);
        emptyView.setVisibility(
                filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private String value(String value) {
        return value == null ? "" : value;
    }

    private String value(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private static class ClientRecord {
        final String uid;
        final String name;
        final String email;
        final String phone;

        ClientRecord(
                String uid,
                String name,
                String email,
                String phone) {
            this.uid = uid;
            this.name = name;
            this.email = email;
            this.phone = phone;
        }
    }

    private static class ClientAdapter
            extends RecyclerView.Adapter<ClientAdapter.ViewHolder> {
        private final List<ClientRecord> items = new ArrayList<>();

        void submit(List<ClientRecord> clients) {
            items.clear();
            items.addAll(clients);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent,
                int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_advocate_client, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(
                @NonNull ViewHolder holder,
                int position) {
            ClientRecord client = items.get(position);
            holder.name.setText(client.name);
            String email = client.email;
            String phone = client.phone;
            holder.details.setText(email
                    + (email.isEmpty() || phone.isEmpty() ? "" : "\n")
                    + phone);
            holder.call.setEnabled(!phone.isEmpty());
            holder.call.setOnClickListener(view -> {
                if (!phone.isEmpty()) {
                    view.getContext().startActivity(new Intent(
                            Intent.ACTION_DIAL,
                            Uri.parse("tel:" + phone)));
                }
            });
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
            final TextView details;
            final MaterialButton call;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                name = itemView.findViewById(R.id.textAdvocateClientName);
                details = itemView.findViewById(R.id.textAdvocateClientDetails);
                call = itemView.findViewById(R.id.buttonCallAdvocateClient);
            }
        }

    }
}
