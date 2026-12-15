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
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminCasesFragment extends Fragment {
    private FirebaseFirestore firestore;
    private ListenerRegistration caseListener;
    private PendingCaseAdapter adapter;
    private CircularProgressIndicator progress;
    private TextView emptyView;
    private List<DocumentSnapshot> approvedAdvocates = new ArrayList<>();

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
                .setText(R.string.verify_cases);
        progress = view.findViewById(R.id.fragmentProgress);
        emptyView = view.findViewById(R.id.textFragmentEmpty);

        RecyclerView recycler = view.findViewById(R.id.fragmentRecycler);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PendingCaseAdapter(this::onCaseAction);
        recycler.setAdapter(adapter);

        loadApprovedAdvocates();
        listenPendingCases(view);
    }

    private void loadApprovedAdvocates() {
        firestore.collection("advocates")
                .whereEqualTo("status", "approved")
                .get()
                .addOnSuccessListener(snapshot ->
                        approvedAdvocates = snapshot.getDocuments())
                .addOnFailureListener(error ->
                        approvedAdvocates = new ArrayList<>());
    }

    private void listenPendingCases(View view) {
        progress.setVisibility(View.VISIBLE);
        caseListener = firestore.collection("cases")
                .whereEqualTo("status", "Submitted")
                .addSnapshotListener((snapshot, error) -> {
                    progress.setVisibility(View.GONE);
                    if (error != null || snapshot == null) {
                        emptyView.setText(R.string.error_profile);
                        emptyView.setVisibility(View.VISIBLE);
                        return;
                    }
                    if (snapshot.isEmpty()) {
                        adapter.submit(new ArrayList<>());
                        emptyView.setText(R.string.no_pending_cases);
                        emptyView.setVisibility(View.VISIBLE);
                    } else {
                        adapter.submit(snapshot.getDocuments());
                        emptyView.setVisibility(View.GONE);
                    }
                });
    }

    private void onCaseAction(DocumentSnapshot caseDocument, boolean approved) {
        if (approved) {
            showAdvocatePicker(caseDocument);
        } else {
            updateCase(caseDocument, null, false);
        }
    }

    private void showAdvocatePicker(DocumentSnapshot caseDocument) {
        if (approvedAdvocates.isEmpty()) {
            Toast.makeText(
                    requireContext(),
                    R.string.advocate_required,
                    Toast.LENGTH_SHORT).show();
            return;
        }

        String[] names = new String[approvedAdvocates.size()];
        for (int i = 0; i < approvedAdvocates.size(); i++) {
            DocumentSnapshot advocate = approvedAdvocates.get(i);
            names[i] = advocateValue(
                    advocate,
                    "name",
                    advocate.getId());
        }

        final int[] selectedIndex = {0};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.assign_advocate)
                .setSingleChoiceItems(names, 0, (dialog, which) ->
                        selectedIndex[0] = which)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) ->
                        updateCase(
                                caseDocument,
                                approvedAdvocates.get(selectedIndex[0]).getId(),
                                true))
                .show();
    }

    private void updateCase(
            DocumentSnapshot caseDocument,
            String advocateId,
            boolean approved) {
        Timestamp now = Timestamp.now();
        String newStatus = approved ? "approved" : "rejected";
        String previousStatus = value(
                caseDocument.getString("status"),
                "pending");
        String adminId = FirebaseAuth.getInstance().getCurrentUser() == null
                ? ""
                : FirebaseAuth.getInstance().getCurrentUser().getUid();
        String clientId = value(caseDocument.getString("clientId"), "");
        String historyId = firestore.collection("status_history").document().getId();
        String notificationId = firestore.collection("notifications").document().getId();

        WriteBatch batch = firestore.batch();
        var caseRef = firestore.collection("cases").document(caseDocument.getId());
        if (approved) {
            batch.update(
                    caseRef,
                    "status", newStatus,
                    "advocateId", advocateId,
                    "updatedAt", now);
        } else {
            batch.update(
                    caseRef,
                    "status", newStatus,
                    "advocateId", "",
                    "updatedAt", now);
        }

        var historyRef = firestore.collection("status_history").document(historyId);
        Map<String, Object> history = new HashMap<>();
        history.put("historyId", historyId);
        history.put("caseId", caseDocument.getId());
        history.put("previousStatus", previousStatus);
        history.put("newStatus", newStatus);
        history.put("changedBy", adminId);
        history.put("comment", approved
                ? "Approved and advocate assigned"
                : "Rejected by administrator");
        history.put("changedAt", now);
        batch.set(historyRef, history);

        var notificationRef =
                firestore.collection("notifications").document(notificationId);
        Map<String, Object> clientNotification = new HashMap<>();
        clientNotification.put("notificationId", notificationId);
        clientNotification.put("recipientId", clientId);
        clientNotification.put("type", "case_status");
        clientNotification.put("title", approved ? "Case approved" : "Case rejected");
        clientNotification.put("message", approved
                ? "Your case has been approved."
                : "Your case has been rejected.");
        clientNotification.put("caseId", caseDocument.getId());
        clientNotification.put("relatedDocumentId", "");
        clientNotification.put("isRead", false);
        clientNotification.put("createdAt", now);
        batch.set(notificationRef, clientNotification);

        if (approved && advocateId != null && !advocateId.isEmpty()) {
            String advocateNotificationId =
                    firestore.collection("notifications").document().getId();
            Map<String, Object> advocateNotification = new HashMap<>();
            advocateNotification.put("notificationId", advocateNotificationId);
            advocateNotification.put("recipientId", advocateId);
            advocateNotification.put("type", "case_assignment");
            advocateNotification.put("title", "New case assignment");
            advocateNotification.put("message", "An approved case has been assigned to you.");
            advocateNotification.put("caseId", caseDocument.getId());
            advocateNotification.put("relatedDocumentId", "");
            advocateNotification.put("isRead", false);
            advocateNotification.put("createdAt", now);
            batch.set(
                    firestore.collection("notifications")
                            .document(advocateNotificationId),
                    advocateNotification);
        }

        batch.commit()
                .addOnSuccessListener(unused -> Toast.makeText(
                        requireContext(),
                        approved ? R.string.case_approved : R.string.case_rejected,
                        Toast.LENGTH_SHORT).show())
                .addOnFailureListener(error -> Toast.makeText(
                        requireContext(),
                        R.string.case_update_error,
                        Toast.LENGTH_SHORT).show());
    }

    private String advocateValue(
            DocumentSnapshot advocate,
            String field,
            String fallback) {
        String value = advocate.getString(field);
        return value == null || value.trim().isEmpty()
                ? fallback
                : value;
    }

    private String value(String value, String fallback) {
        return value == null || value.trim().isEmpty()
                ? fallback
                : value;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (caseListener != null) caseListener.remove();
    }

    private static class PendingCaseAdapter
            extends RecyclerView.Adapter<PendingCaseAdapter.ViewHolder> {
        interface ActionListener {
            void onAction(DocumentSnapshot caseDocument, boolean approved);
        }

        private final List<DocumentSnapshot> items = new ArrayList<>();
        private final ActionListener listener;

        PendingCaseAdapter(ActionListener listener) {
            this.listener = listener;
        }

        void submit(List<DocumentSnapshot> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent,
                int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_pending_case, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(
                @NonNull ViewHolder holder,
                int position) {
            DocumentSnapshot document = items.get(position);
            holder.title.setText(value(
                    document.getString("title"),
                    "Untitled case"));
            holder.caseNumber.setText(value(
                    document.getString("caseNumber"),
                    "Case number not provided"));
            String court = value(document.getString("courtName"), "Court not provided");
            String place = value(document.getString("courtPlace"), "");
            holder.court.setText(place.isEmpty()
                    ? court
                    : court + " - " + place);
            holder.approve.setOnClickListener(view ->
                    listener.onAction(document, true));
            holder.reject.setOnClickListener(view ->
                    listener.onAction(document, false));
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
            final TextView title;
            final TextView caseNumber;
            final TextView court;
            final com.google.android.material.button.MaterialButton approve;
            final com.google.android.material.button.MaterialButton reject;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                title = itemView.findViewById(R.id.textCaseTitle);
                caseNumber = itemView.findViewById(R.id.textCaseNumber);
                court = itemView.findViewById(R.id.textCaseCourt);
                approve = itemView.findViewById(R.id.buttonCaseApprove);
                reject = itemView.findViewById(R.id.buttonCaseReject);
            }
        }
    }
}
