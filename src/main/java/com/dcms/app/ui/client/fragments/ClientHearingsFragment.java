package com.dcms.app.ui.client.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dcms.app.R;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ClientHearingsFragment extends Fragment {
    private FirebaseFirestore firestore;
    private ListenerRegistration listener;
    private HearingAdapter adapter;
    private final List<DocumentSnapshot> ownedHearings = new ArrayList<>();
    private String filter = "upcoming";
    private CircularProgressIndicator progress;
    private TextView emptyView;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_client_hearings, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        progress = view.findViewById(R.id.clientHearingsProgress);
        emptyView = view.findViewById(R.id.textClientHearingsEmpty);

        RecyclerView recycler = view.findViewById(R.id.listClientHearings);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new HearingAdapter();
        recycler.setAdapter(adapter);

        ChipGroup filters = view.findViewById(R.id.chipClientHearingFilters);
        filters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            filter = checkedIds.get(0) == R.id.chipPastHearings
                    ? "past"
                    : "upcoming";
            applyFilter();
        });

        loadOwnedCases();
    }

    private void loadOwnedCases() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            progress.setVisibility(View.GONE);
            emptyView.setVisibility(View.VISIBLE);
            return;
        }

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        progress.setVisibility(View.VISIBLE);

        firestore.collection("cases")
                .whereEqualTo("clientId", uid)
                .get()
                .addOnSuccessListener(caseSnapshot -> {
                    List<String> caseIds = new ArrayList<>();
                    for (DocumentSnapshot caseDocument : caseSnapshot.getDocuments()) {
                        caseIds.add(caseDocument.getId());
                    }
                    listenHearings(caseIds);
                })
                .addOnFailureListener(error -> {
                    progress.setVisibility(View.GONE);
                    emptyView.setText(R.string.error_profile);
                    emptyView.setVisibility(View.VISIBLE);
                });
    }

    private void listenHearings(List<String> caseIds) {
        if (caseIds.isEmpty()) {
            progress.setVisibility(View.GONE);
            ownedHearings.clear();
            applyFilter();
            return;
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
                    ownedHearings.clear();
                    ownedHearings.addAll(snapshot.getDocuments());
                    applyFilter();
                });
    }

    private void applyFilter() {
        List<DocumentSnapshot> filtered = new ArrayList<>();
        Date now = new Date();

        for (DocumentSnapshot hearing : ownedHearings) {
            Timestamp date = hearing.getTimestamp("hearingDate");
            if (date == null) continue;
            boolean upcoming = !date.toDate().before(now);
            if ("upcoming".equals(filter) == upcoming) {
                filtered.add(hearing);
            }
        }

        adapter.submit(filtered);
        emptyView.setText("upcoming".equals(filter)
                ? R.string.no_upcoming_hearings
                : R.string.no_past_hearings);
        emptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (listener != null) listener.remove();
    }

    private static class HearingAdapter
            extends RecyclerView.Adapter<HearingAdapter.ViewHolder> {
        private final List<DocumentSnapshot> items = new ArrayList<>();

        void submit(List<DocumentSnapshot> documents) {
            items.clear();
            items.addAll(documents);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent,
                int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_client_hearing, parent, false);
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
            Timestamp date = hearing.getTimestamp("hearingDate");
            String dateText = date == null
                    ? "Date unavailable"
                    : new SimpleDateFormat(
                            "dd MMM yyyy, hh:mm a",
                            Locale.getDefault()).format(date.toDate());
            String court = value(hearing.getString("courtName"), "");
            String room = value(hearing.getString("courtRoom"), "");
            holder.details.setText(dateText
                    + (court.isEmpty() ? "" : "\n" + court)
                    + (room.isEmpty() ? "" : " - Room " + room));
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
                purpose = itemView.findViewById(R.id.textClientHearingPurpose);
                details = itemView.findViewById(R.id.textClientHearingDetails);
            }
        }
    }
}
