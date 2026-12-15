package com.dcms.app.ui.advocate.fragments;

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
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AdvocateHomeFragment extends Fragment {
    private FirebaseFirestore firestore;
    private SummaryAdapter hearingAdapter;
    private SummaryAdapter caseAdapter;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_advocate_home, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        String uid = FirebaseAuth.getInstance().getCurrentUser() == null
                ? ""
                : FirebaseAuth.getInstance().getCurrentUser().getUid();

        RecyclerView hearings = view.findViewById(R.id.listTodaysHearings);
        hearings.setLayoutManager(new LinearLayoutManager(requireContext()));
        hearingAdapter = new SummaryAdapter();
        hearings.setAdapter(hearingAdapter);

        RecyclerView cases = view.findViewById(R.id.listActiveCases);
        cases.setLayoutManager(new LinearLayoutManager(requireContext()));
        caseAdapter = new SummaryAdapter();
        cases.setAdapter(caseAdapter);

        loadWelcome(view, uid);
        loadActiveCases(view, uid);
        loadTodaysHearings(view, uid);
    }

    private void loadWelcome(View view, String uid) {
        TextView welcome = view.findViewById(R.id.textAdvocateWelcome);
        if (uid.isEmpty()) return;
        firestore.collection("advocates").document(uid).get()
                .addOnSuccessListener(document -> {
                    String name = document.getString("name");
                    welcome.setText(name == null || name.isEmpty()
                            ? getString(R.string.advocate_dashboard)
                            : "Welcome, " + name);
                });
    }

    private void loadActiveCases(View view, String uid) {
        TextView empty = view.findViewById(R.id.textActiveCasesEmpty);
        if (uid.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            return;
        }
        firestore.collection("cases")
                .whereEqualTo("advocateId", uid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<DocumentSnapshot> active = new ArrayList<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        String status = value(document.getString("status"), "");
                        if ("approved".equalsIgnoreCase(status)
                                || "active".equalsIgnoreCase(status)
                                || "in progress".equalsIgnoreCase(status)) {
                            active.add(document);
                        }
                    }
                    caseAdapter.submit(active, true);
                    empty.setVisibility(active.isEmpty()
                            ? View.VISIBLE
                            : View.GONE);
                })
                .addOnFailureListener(error ->
                        empty.setVisibility(View.VISIBLE));
    }

    private void loadTodaysHearings(View view, String uid) {
        TextView empty = view.findViewById(R.id.textTodaysHearingsEmpty);
        if (uid.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            return;
        }

        firestore.collection("cases")
                .whereEqualTo("advocateId", uid)
                .get()
                .addOnSuccessListener(caseSnapshot -> {
                    List<String> caseIds = new ArrayList<>();
                    for (DocumentSnapshot document : caseSnapshot.getDocuments()) {
                        caseIds.add(document.getId());
                    }
                    loadHearingsForCases(view, caseIds);
                })
                .addOnFailureListener(error ->
                        empty.setVisibility(View.VISIBLE));
    }

    private void loadHearingsForCases(View view, List<String> caseIds) {
        TextView empty = view.findViewById(R.id.textTodaysHearingsEmpty);
        firestore.collection("hearings")
                .orderBy("hearingDate", Query.Direction.ASCENDING)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<DocumentSnapshot> today = new ArrayList<>();
                    for (DocumentSnapshot hearing : snapshot.getDocuments()) {
                        if (!caseIds.contains(hearing.getString("caseId"))) continue;
                        Timestamp timestamp = hearing.getTimestamp("hearingDate");
                        if (timestamp != null && isToday(timestamp.toDate())) {
                            today.add(hearing);
                        }
                    }
                    hearingAdapter.submit(today, false);
                    empty.setVisibility(today.isEmpty()
                            ? View.VISIBLE
                            : View.GONE);
                })
                .addOnFailureListener(error ->
                        empty.setVisibility(View.VISIBLE));
    }

    private boolean isToday(Date date) {
        Calendar target = Calendar.getInstance();
        target.setTime(date);
        Calendar now = Calendar.getInstance();
        return target.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                && target.get(Calendar.DAY_OF_YEAR)
                == now.get(Calendar.DAY_OF_YEAR);
    }

    private String value(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private static class SummaryAdapter
            extends RecyclerView.Adapter<SummaryAdapter.ViewHolder> {
        private final List<DocumentSnapshot> items = new ArrayList<>();
        private boolean caseItems;

        void submit(List<DocumentSnapshot> documents, boolean caseItems) {
            items.clear();
            items.addAll(documents);
            this.caseItems = caseItems;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent,
                int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_advocate_summary, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(
                @NonNull ViewHolder holder,
                int position) {
            DocumentSnapshot document = items.get(position);
            if (caseItems) {
                holder.title.setText(value(
                        document.getString("title"),
                        "Untitled case"));
                holder.details.setText(value(
                        document.getString("caseNumber"),
                        "Case")
                        + " - "
                        + value(document.getString("status"), ""));
            } else {
                holder.title.setText(value(
                        document.getString("purpose"),
                        "Hearing"));
                Timestamp timestamp =
                        document.getTimestamp("hearingDate");
                String date = timestamp == null
                        ? ""
                        : new SimpleDateFormat(
                                "hh:mm a",
                                Locale.getDefault()).format(timestamp.toDate());
                holder.details.setText(date
                        + (value(document.getString("courtName"), "").isEmpty()
                                ? ""
                                : " - "
                                + document.getString("courtName")));
            }
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        private String value(String value, String fallback) {
            return value == null || value.trim().isEmpty() ? fallback : value;
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final TextView title;
            final TextView details;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                title = itemView.findViewById(R.id.textAdvocateSummaryTitle);
                details = itemView.findViewById(R.id.textAdvocateSummaryDetails);
            }
        }
    }
}
