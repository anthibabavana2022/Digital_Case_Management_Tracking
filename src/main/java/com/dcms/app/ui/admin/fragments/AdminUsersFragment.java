package com.dcms.app.ui.admin.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dcms.app.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AdminUsersFragment extends Fragment {
    private FirebaseFirestore firestore;
    private ListenerRegistration listener;
    private ManageUserAdapter adapter;
    private CircularProgressIndicator progress;
    private TextView emptyView;
    private final List<DocumentSnapshot> allUsers = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_admin_list, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        ((TextView) view.findViewById(R.id.textFragmentTitle))
                .setText(R.string.manage_users);
        progress = view.findViewById(R.id.fragmentProgress);
        emptyView = view.findViewById(R.id.textFragmentEmpty);

        RecyclerView recycler = view.findViewById(R.id.fragmentRecycler);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ManageUserAdapter(this::confirmStatusChange);
        recycler.setAdapter(adapter);

        SearchView search = view.findViewById(R.id.fragmentSearch);
        search.setVisibility(View.VISIBLE);
        search.setQueryHint(getString(R.string.search_users));
        search.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                filterUsers(query);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                filterUsers(newText);
                return true;
            }
        });

        progress.setVisibility(View.VISIBLE);
        listener = firestore.collection("users")
                .addSnapshotListener((snapshot, error) -> {
                    progress.setVisibility(View.GONE);
                    if (error != null || snapshot == null) {
                        emptyView.setText(R.string.error_profile);
                        emptyView.setVisibility(View.VISIBLE);
                        return;
                    }

                    allUsers.clear();
                    allUsers.addAll(snapshot.getDocuments());
                    filterUsers(search.getQuery().toString());
                });
    }

    private void filterUsers(String query) {
        String normalized = query == null
                ? ""
                : query.trim().toLowerCase(Locale.ROOT);
        List<DocumentSnapshot> filtered = new ArrayList<>();

        for (DocumentSnapshot user : allUsers) {
            String name = value(user.getString("name")).toLowerCase(Locale.ROOT);
            String email = value(user.getString("email")).toLowerCase(Locale.ROOT);
            String phone = value(user.getString("phone")).toLowerCase(Locale.ROOT);
            String role = value(user.getString("role")).toLowerCase(Locale.ROOT);
            if (normalized.isEmpty()
                    || name.contains(normalized)
                    || email.contains(normalized)
                    || phone.contains(normalized)
                    || role.contains(normalized)) {
                filtered.add(user);
            }
        }

        adapter.submit(filtered);
        emptyView.setText(R.string.no_users_found);
        emptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirmStatusChange(DocumentSnapshot user, boolean block) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(block ? R.string.block_user_title : R.string.unblock_user_title)
                .setMessage(block
                        ? R.string.block_user_message
                        : R.string.unblock_user_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(block ? R.string.block : R.string.unblock,
                        (dialog, which) -> updateStatus(user, block))
                .show();
    }

    private void updateStatus(DocumentSnapshot user, boolean block) {
        firestore.collection("users").document(user.getId())
                .update(
                        "isActive", !block,
                        "updatedAt", Timestamp.now())
                .addOnSuccessListener(unused -> Toast.makeText(
                        requireContext(),
                        R.string.user_updated,
                        Toast.LENGTH_SHORT).show())
                .addOnFailureListener(error -> Toast.makeText(
                        requireContext(),
                        R.string.user_update_error,
                        Toast.LENGTH_SHORT).show());
    }

    private String value(String value) {
        return value == null ? "" : value;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (listener != null) listener.remove();
    }

    private static class ManageUserAdapter
            extends RecyclerView.Adapter<ManageUserAdapter.ViewHolder> {
        interface ActionListener {
            void onAction(DocumentSnapshot user, boolean block);
        }

        private final List<DocumentSnapshot> items = new ArrayList<>();
        private final ActionListener listener;

        ManageUserAdapter(ActionListener listener) {
            this.listener = listener;
        }

        void submit(List<DocumentSnapshot> users) {
            items.clear();
            items.addAll(users);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent,
                int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_manage_user, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(
                @NonNull ViewHolder holder,
                int position) {
            DocumentSnapshot user = items.get(position);
            holder.name.setText(value(user.getString("name"), "Unnamed user"));
            holder.email.setText(value(user.getString("email"), "Email unavailable"));
            String role = value(user.getString("role"), "unknown");
            Boolean isActive = user.getBoolean("isActive");
            boolean active = Boolean.TRUE.equals(isActive);
            holder.role.setText(role.substring(0, 1).toUpperCase(Locale.ROOT)
                    + role.substring(1).toLowerCase(Locale.ROOT)
                    + " - "
                    + (active ? "Active" : "Blocked"));

            holder.action.setText(active ? R.string.block : R.string.unblock);
            holder.action.setTextColor(holder.action.getContext().getColor(
                    active ? R.color.error : R.color.primary));
            holder.action.setOnClickListener(view ->
                    listener.onAction(user, active));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        private String value(String value, String fallback) {
            return value == null || value.trim().isEmpty()
                    ? fallback
                    : value;
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final TextView name;
            final TextView email;
            final TextView role;
            final com.google.android.material.button.MaterialButton action;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                name = itemView.findViewById(R.id.textManageUserName);
                email = itemView.findViewById(R.id.textManageUserEmail);
                role = itemView.findViewById(R.id.textManageUserRole);
                action = itemView.findViewById(R.id.buttonManageUser);
            }
        }
    }
}
