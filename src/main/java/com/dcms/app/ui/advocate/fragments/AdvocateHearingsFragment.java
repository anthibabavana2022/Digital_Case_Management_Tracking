package com.dcms.app.ui.advocate.fragments;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dcms.app.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdvocateHearingsFragment extends Fragment {
    private FirebaseFirestore firestore;
    private ListenerRegistration listener;
    private HearingAdapter adapter;
    private CircularProgressIndicator progress;
    private TextView emptyView;
    private final List<DocumentSnapshot> assignedCases = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_advocate_hearings, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        progress = view.findViewById(R.id.advocateHearingsProgress);
        emptyView = view.findViewById(R.id.textAdvocateHearingsEmpty);

        RecyclerView recycler = view.findViewById(R.id.listAdvocateHearings);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new HearingAdapter(this::showHearingDialog);
        recycler.setAdapter(adapter);

        view.findViewById(R.id.buttonAddHearing).setOnClickListener(
                button -> showHearingDialog(null));
        loadAssignedCases();
    }

    private void loadAssignedCases() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        firestore.collection("cases")
                .whereEqualTo("advocateId", uid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    assignedCases.clear();
                    assignedCases.addAll(snapshot.getDocuments());
                    listenHearings();
                })
                .addOnFailureListener(error -> {
                    progress.setVisibility(View.GONE);
                    emptyView.setText(R.string.error_profile);
                    emptyView.setVisibility(View.VISIBLE);
                });
    }

    private void listenHearings() {
        if (assignedCases.isEmpty()) {
            progress.setVisibility(View.GONE);
            adapter.submit(new ArrayList<>());
            emptyView.setText(R.string.no_upcoming_hearings);
            emptyView.setVisibility(View.VISIBLE);
            return;
        }

        progress.setVisibility(View.VISIBLE);
        List<String> caseIds = new ArrayList<>();
        for (DocumentSnapshot caseDocument : assignedCases) {
            caseIds.add(caseDocument.getId());
        }

        List<String> firstBatch = caseIds.size() > 10
                ? caseIds.subList(0, 10)
                : caseIds;
        listener = firestore.collection("hearings")
                .whereIn("caseId", firstBatch)
                .orderBy("hearingDate", Query.Direction.ASCENDING)
                .addSnapshotListener((snapshot, error) -> {
                    progress.setVisibility(View.GONE);
                    if (error != null || snapshot == null) {
                        emptyView.setText(R.string.error_profile);
                        emptyView.setVisibility(View.VISIBLE);
                        return;
                    }
                    List<DocumentSnapshot> hearings = new ArrayList<>();
                    for (DocumentSnapshot hearing : snapshot.getDocuments()) {
                        if (caseIds.contains(hearing.getString("caseId"))) {
                            hearings.add(hearing);
                        }
                    }
                    adapter.submit(hearings);
                    emptyView.setText(R.string.no_upcoming_hearings);
                    emptyView.setVisibility(
                            hearings.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }

    private void showHearingDialog(DocumentSnapshot existing) {
        if (assignedCases.isEmpty()) {
            Toast.makeText(
                    requireContext(),
                    R.string.error_hearing_case,
                    Toast.LENGTH_SHORT).show();
            return;
        }

        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_hearing, null);
        MaterialAutoCompleteTextView caseInput =
                dialogView.findViewById(R.id.inputHearingCase);
        TextInputEditText purposeInput =
                dialogView.findViewById(R.id.inputHearingPurpose);
        TextInputEditText courtInput =
                dialogView.findViewById(R.id.inputHearingCourt);
        TextInputEditText roomInput =
                dialogView.findViewById(R.id.inputHearingRoom);
        TextInputEditText judgeInput =
                dialogView.findViewById(R.id.inputHearingJudge);
        TextInputEditText notesInput =
                dialogView.findViewById(R.id.inputHearingNotes);
        MaterialButton dateButton =
                dialogView.findViewById(R.id.buttonHearingDate);
        MaterialButton timeButton =
                dialogView.findViewById(R.id.buttonHearingTime);

        String[] caseLabels = new String[assignedCases.size()];
        for (int i = 0; i < assignedCases.size(); i++) {
            DocumentSnapshot caseDocument = assignedCases.get(i);
            caseLabels[i] = value(
                    caseDocument.getString("caseNumber"),
                    "Case")
                    + " - "
                    + value(caseDocument.getString("title"), "");
        }
        caseInput.setAdapter(new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_dropdown_item_1line,
                caseLabels));

        Calendar selected = Calendar.getInstance();
        selected.set(Calendar.SECOND, 0);
        selected.set(Calendar.MILLISECOND, 0);
        if (existing != null) {
            Timestamp existingDate =
                    existing.getTimestamp("hearingDate");
            if (existingDate != null) {
                selected.setTime(existingDate.toDate());
                caseInput.setText(findCaseLabel(
                        existing.getString("caseId"),
                        caseLabels),
                        false);
            }
            purposeInput.setText(existing.getString("purpose"));
            courtInput.setText(existing.getString("courtName"));
            roomInput.setText(existing.getString("courtRoom"));
            judgeInput.setText(existing.getString("judgeName"));
            notesInput.setText(existing.getString("notes"));
        }

        dateButton.setText(formatDate(selected));
        timeButton.setText(formatTime(selected));
        dateButton.setOnClickListener(button -> {
            new DatePickerDialog(
                    requireContext(),
                    (picker, year, month, day) -> {
                        selected.set(year, month, day);
                        dateButton.setText(formatDate(selected));
                    },
                    selected.get(Calendar.YEAR),
                    selected.get(Calendar.MONTH),
                    selected.get(Calendar.DAY_OF_MONTH)).show();
        });
        timeButton.setOnClickListener(button -> {
            new TimePickerDialog(
                    requireContext(),
                    (picker, hour, minute) -> {
                        selected.set(Calendar.HOUR_OF_DAY, hour);
                        selected.set(Calendar.MINUTE, minute);
                        selected.set(Calendar.SECOND, 0);
                        timeButton.setText(formatTime(selected));
                    },
                    selected.get(Calendar.HOUR_OF_DAY),
                    selected.get(Calendar.MINUTE),
                    false).show();
        });

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null
                        ? R.string.add_hearing
                        : R.string.edit_hearing)
                .setView(dialogView)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.save_hearing, (dialog, which) -> {
                    String caseLabel = text(caseInput).trim();
                    String purpose = text(purposeInput).trim();
                    if (caseLabel.isEmpty()) {
                        Toast.makeText(
                                requireContext(),
                                R.string.error_hearing_case,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (purpose.isEmpty()) {
                        Toast.makeText(
                                requireContext(),
                                R.string.error_hearing_purpose,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    DocumentSnapshot selectedCase =
                            findCaseByLabel(caseLabel);
                    if (selectedCase == null) {
                        Toast.makeText(
                                requireContext(),
                                R.string.error_hearing_case,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    saveHearing(
                            existing,
                            selectedCase,
                            purpose,
                            courtInput,
                            roomInput,
                            judgeInput,
                            notesInput,
                            selected);
                })
                .show();
    }

    private void saveHearing(
            DocumentSnapshot existing,
            DocumentSnapshot caseDocument,
            String purpose,
            TextInputEditText courtInput,
            TextInputEditText roomInput,
            TextInputEditText judgeInput,
            TextInputEditText notesInput,
            Calendar selected) {
        Timestamp now = Timestamp.now();
        String hearingId = existing == null
                ? firestore.collection("hearings").document().getId()
                : existing.getId();
        String clientId = value(caseDocument.getString("clientId"), "");
        String advocateId = FirebaseAuth.getInstance().getCurrentUser() == null
                ? ""
                : FirebaseAuth.getInstance().getCurrentUser().getUid();

        Map<String, Object> hearing = new HashMap<>();
        hearing.put("hearingId", hearingId);
        hearing.put("caseId", caseDocument.getId());
        hearing.put("hearingDate", new Timestamp(selected.getTime()));
        hearing.put("courtName", text(courtInput).trim());
        hearing.put("courtRoom", text(roomInput).trim());
        hearing.put("judgeName", text(judgeInput).trim());
        hearing.put("purpose", purpose);
        hearing.put("notes", text(notesInput).trim());
        hearing.put("status", "Scheduled");
        hearing.put("createdAt", existing == null
                ? now
                : existing.getTimestamp("createdAt"));
        hearing.put("updatedAt", now);

        String notificationId =
                firestore.collection("notifications").document().getId();
        Map<String, Object> notification = new HashMap<>();
        notification.put("notificationId", notificationId);
        notification.put("recipientId", clientId);
        notification.put("type", "hearing");
        notification.put("title", existing == null
                ? "Hearing scheduled"
                : "Hearing updated");
        notification.put("message", purpose
                + " scheduled for "
                + formatDate(selected)
                + " at "
                + formatTime(selected));
        notification.put("caseId", caseDocument.getId());
        notification.put("relatedDocumentId", "");
        notification.put("isRead", false);
        notification.put("createdAt", now);

        com.google.firebase.firestore.WriteBatch batch = firestore.batch();
        batch.set(
                firestore.collection("hearings").document(hearingId),
                hearing);
        batch.set(
                firestore.collection("notifications").document(notificationId),
                notification);

        batch.commit()
                .addOnSuccessListener(unused -> Toast.makeText(
                        requireContext(),
                        R.string.hearing_saved,
                        Toast.LENGTH_SHORT).show())
                .addOnFailureListener(error -> Toast.makeText(
                        requireContext(),
                        R.string.hearing_save_error,
                        Toast.LENGTH_SHORT).show());
    }

    private DocumentSnapshot findCaseByLabel(String label) {
        for (DocumentSnapshot caseDocument : assignedCases) {
            String caseLabel = value(
                    caseDocument.getString("caseNumber"),
                    "Case")
                    + " - "
                    + value(caseDocument.getString("title"), "");
            if (caseLabel.equals(label)) return caseDocument;
        }
        return null;
    }

    private String findCaseLabel(String caseId, String[] labels) {
        if (caseId == null) return "";
        for (DocumentSnapshot caseDocument : assignedCases) {
            if (caseId.equals(caseDocument.getId())) {
                int index = assignedCases.indexOf(caseDocument);
                return index >= 0 && index < labels.length
                        ? labels[index]
                        : "";
            }
        }
        return "";
    }

    private String formatDate(Calendar calendar) {
        return new SimpleDateFormat(
                "dd MMM yyyy",
                Locale.getDefault()).format(calendar.getTime());
    }

    private String formatTime(Calendar calendar) {
        return new SimpleDateFormat(
                "hh:mm a",
                Locale.getDefault()).format(calendar.getTime());
    }

    private String text(TextView input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private String value(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (listener != null) listener.remove();
    }

    private static class HearingAdapter
            extends RecyclerView.Adapter<HearingAdapter.ViewHolder> {
        interface EditListener {
            void onEdit(DocumentSnapshot hearing);
        }

        private final List<DocumentSnapshot> items = new ArrayList<>();
        private final EditListener editListener;

        HearingAdapter(EditListener editListener) {
            this.editListener = editListener;
        }

        void submit(List<DocumentSnapshot> hearings) {
            items.clear();
            items.addAll(hearings);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent,
                int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_advocate_hearing, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(
                @NonNull ViewHolder holder,
                int position) {
            DocumentSnapshot hearing = items.get(position);
            holder.purpose.setText(value(
                    hearing.getString("purpose"),
                    "Hearing"));
            Timestamp timestamp =
                    hearing.getTimestamp("hearingDate");
            String date = timestamp == null
                    ? "Date unavailable"
                    : new SimpleDateFormat(
                            "dd MMM yyyy, hh:mm a",
                            Locale.getDefault()).format(timestamp.toDate());
            holder.details.setText(date
                    + (value(hearing.getString("courtName"), "").isEmpty()
                            ? ""
                            : "\n"
                            + hearing.getString("courtName")
                            + (value(hearing.getString("courtRoom"), "").isEmpty()
                                    ? ""
                                    : " - Room "
                                    + hearing.getString("courtRoom"))));
            holder.itemView.setOnClickListener(view ->
                    editListener.onEdit(hearing));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        private String value(String value, String fallback) {
            return value == null || value.trim().isEmpty() ? fallback : value;
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final TextView purpose;
            final TextView details;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                purpose = itemView.findViewById(
                        R.id.textAdvocateHearingPurpose);
                details = itemView.findViewById(
                        R.id.textAdvocateHearingDetails);
            }
        }
    }
}
