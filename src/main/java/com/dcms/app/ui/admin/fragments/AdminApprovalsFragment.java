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
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;

public class AdminApprovalsFragment extends Fragment {
    private FirebaseFirestore firestore;
    private ListenerRegistration listener;
    private PendingAdvocateAdapter adapter;
    private CircularProgressIndicator progress;
    private TextView emptyView;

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
                .setText(R.string.verify_advocates);
        progress = view.findViewById(R.id.fragmentProgress);
        emptyView = view.findViewById(R.id.textFragmentEmpty);

        RecyclerView recycler = view.findViewById(R.id.fragmentRecycler);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PendingAdvocateAdapter(this::updateApproval);
        recycler.setAdapter(adapter);

        progress.setVisibility(View.VISIBLE);
        listener = firestore.collection("advocates")
                .whereEqualTo("status", "pending")
                .addSnapshotListener((snapshot, error) -> {
                    progress.setVisibility(View.GONE);
                    if (error != null || snapshot == null) {
                        emptyView.setText(R.string.error_profile);
                        emptyView.setVisibility(View.VISIBLE);
                        return;
                    }
                    if (snapshot.isEmpty()) {
                        adapter.submit(new ArrayList<>());
                        emptyView.setText(R.string.no_pending_approvals);
                        emptyView.setVisibility(View.VISIBLE);
                    } else {
                        adapter.submit(snapshot.getDocuments());
                        emptyView.setVisibility(View.GONE);
                    }
                });
    }

    private void updateApproval(DocumentSnapshot advocate, boolean approved) {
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
        if (listener != null) listener.remove();
    }
}
