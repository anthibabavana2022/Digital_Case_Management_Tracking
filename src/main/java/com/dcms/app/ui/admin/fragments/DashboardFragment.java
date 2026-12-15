package com.dcms.app.ui.admin.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dcms.app.R;
import com.dcms.app.ui.admin.PendingAdvocateAdapter;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;

public class DashboardFragment extends Fragment {
    private final ArrayList<ListenerRegistration> listeners = new ArrayList<>();
    private FirebaseFirestore firestore;
    private TextView emptyView;
    private TextView errorView;
    private CircularProgressIndicator progress;
    private PendingAdvocateAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_admin_dashboard, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        emptyView = view.findViewById(R.id.dashboardEmpty);
        errorView = view.findViewById(R.id.dashboardError);
        progress = view.findViewById(R.id.dashboardProgress);

        RecyclerView pendingList = view.findViewById(R.id.dashboardPendingList);
        pendingList.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PendingAdvocateAdapter(this::updateApproval);
        pendingList.setAdapter(adapter);

        listenCount("users", R.id.countUsers);
        listenCount("advocates", R.id.countAdvocates);
        listenCount("cases", R.id.countCases);
        listenCount("hearings", R.id.countHearings);
        listenPending();
    }

    private void listenCount(String collection, int textViewId) {
        ListenerRegistration registration = firestore.collection(collection)
                .addSnapshotListener((snapshot, error) -> {
                    TextView count = getView() == null
                            ? null
                            : getView().findViewById(textViewId);
                    if (count == null) return;
                    if (error != null) {
                        count.setText("-");
                        return;
                    }
                    count.setText(String.valueOf(snapshot == null
                            ? 0
                            : snapshot.size()));
                });
        listeners.add(registration);
    }

    private void listenPending() {
        progress.setVisibility(View.VISIBLE);
        ListenerRegistration registration = firestore.collection("advocates")
                .whereEqualTo("status", "pending")
                .addSnapshotListener((snapshot, error) -> {
                    progress.setVisibility(View.GONE);
                    if (error != null) {
                        errorView.setText(R.string.error_profile);
                        errorView.setVisibility(View.VISIBLE);
                        emptyView.setVisibility(View.GONE);
                        return;
                    }
                    errorView.setVisibility(View.GONE);
                    if (snapshot == null || snapshot.isEmpty()) {
                        adapter.submit(new ArrayList<>());
                        emptyView.setVisibility(View.VISIBLE);
                    } else {
                        adapter.submit(snapshot.getDocuments());
                        emptyView.setVisibility(View.GONE);
                    }
                });
        listeners.add(registration);
    }

    private void updateApproval(
            com.google.firebase.firestore.DocumentSnapshot advocate,
            boolean approved) {
        if (advocate.getId().isEmpty()) return;
        Timestamp now = Timestamp.now();
        String status = approved ? "approved" : "rejected";

        WriteBatch batch = firestore.batch();
        batch.update(
                firestore.collection("advocates").document(advocate.getId()),
                "status", status,
                "isVerified", approved,
                "isAvailable", approved,
                "updatedAt", now);
        batch.update(
                firestore.collection("users").document(advocate.getId()),
                "status", status,
                "isActive", approved,
                "updatedAt", now);

        batch.commit()
                .addOnSuccessListener(unused -> Toast.makeText(
                        requireContext(),
                        R.string.approval_updated,
                        Toast.LENGTH_SHORT).show())
                .addOnFailureListener(error -> Toast.makeText(
                        requireContext(),
                        R.string.approval_update_error,
                        Toast.LENGTH_SHORT).show());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ListenerRegistration listener : listeners) {
            listener.remove();
        }
        listeners.clear();
    }
}
