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

public class ClientHomeFragment extends Fragment {
    private FirebaseFirestore firestore;
    private ListenerRegistration caseListener;
    private RecentCaseAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_client_home, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        String uid = FirebaseAuth.getInstance().getCurrentUser() == null
                ? ""
                : FirebaseAuth.getInstance().getCurrentUser().getUid();

        RecyclerView recentCases = view.findViewById(R.id.clientRecentCases);
        recentCases.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new RecentCaseAdapter();
        recentCases.setAdapter(adapter);

        loadWelcome(view, uid);
        loadNextHearing(view, uid);
        loadRecentCases(view, uid);
    }

    private void loadWelcome(View view, String uid) {
        if (uid.isEmpty()) return;
        firestore.collection("users").document(uid).get()
                .addOnSuccessListener(document -> {
                    TextView welcome = view.findViewById(R.id.textClientWelcome);
                    String name = document.getString("name");
                    welcome.setText(name == null || name.isEmpty()
                            ? getString(R.string.client_home)
                            : "Welcome, " + name);
                });
    }

    private void loadNextHearing(View view, String uid) {
        CircularProgressIndicator progress =
                view.findViewById(R.id.clientHearingProgress);
        TextView nextHearing = view.findViewById(R.id.textNextHearing);
        if (uid.isEmpty()) {
            progress.setVisibility(View.GONE);
            nextHearing.setVisibility(View.VISIBLE);
            return;
        }

        firestore.collection("cases")
                .whereEqualTo("clientId", uid)
                .get()
                .addOnSuccessListener(caseSnapshot -> {
                    if (caseSnapshot.isEmpty()) {
                        progress.setVisibility(View.GONE);
                        nextHearing.setVisibility(View.VISIBLE);
                        return;
                    }
                    List<String> caseIds = new ArrayList<>();
                    for (DocumentSnapshot document : caseSnapshot) {
                        caseIds.add(document.getId());
                    }
                    loadUpcomingHearing(view, caseIds);
                })
                .addOnFailureListener(error -> {
                    progress.setVisibility(View.GONE);
                    nextHearing.setVisibility(View.VISIBLE);
                });
    }

    private void loadUpcomingHearing(View view, List<String> caseIds) {
        CircularProgressIndicator progress =
                view.findViewById(R.id.clientHearingProgress);
        TextView nextHearing = view.findViewById(R.id.textNextHearing);

        firestore.collection("hearings")
                .orderBy("hearingDate", Query.Direction.ASCENDING)
                .get()
                .addOnSuccessListener(snapshot -> {
                    progress.setVisibility(View.GONE);
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        if (!caseIds.contains(document.getString("caseId"))) continue;
                        Timestamp hearingDate = document.getTimestamp("hearingDate");
                        if (hearingDate == null) continue;
                        if (hearingDate.toDate().before(new Date())) continue;
                        String date = new SimpleDateFormat(
                                "dd MMM yyyy, hh:mm a",
                                Locale.getDefault()).format(hearingDate.toDate());
                        nextHearing.setText(value(
                                document.getString("purpose"),
                                "Hearing")
                                + "\n" + date
                                + "\n" + value(document.getString("courtName"), ""));
                        nextHearing.setVisibility(View.VISIBLE);
                        return;
                    }
                    nextHearing.setText(R.string.no_next_hearing);
                    nextHearing.setVisibility(View.VISIBLE);
                })
                .addOnFailureListener(error -> {
                    progress.setVisibility(View.GONE);
                    nextHearing.setText(R.string.no_next_hearing);
                    nextHearing.setVisibility(View.VISIBLE);
                });
    }

    private void loadRecentCases(View view, String uid) {
        TextView emptyView = view.findViewById(R.id.textClientCasesEmpty);
        if (uid.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            return;
        }
        caseListener = firestore.collection("cases")
                .whereEqualTo("clientId", uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(5)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        TextView errorView = view.findViewById(R.id.textClientError);
                        errorView.setText(R.string.error_profile);
                        errorView.setVisibility(View.VISIBLE);
                        emptyView.setVisibility(View.GONE);
                        return;
                    }
                    if (snapshot == null || snapshot.isEmpty()) {
                        adapter.submit(new ArrayList<>());
                        emptyView.setVisibility(View.VISIBLE);
                    } else {
                        adapter.submit(snapshot.getDocuments());
                        emptyView.setVisibility(View.GONE);
                    }
                });
    }

    private String value(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (caseListener != null) caseListener.remove();
    }

    private static class RecentCaseAdapter
            extends RecyclerView.Adapter<RecentCaseAdapter.ViewHolder> {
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
                    .inflate(R.layout.item_client_case, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(
                @NonNull ViewHolder holder,
                int position) {
            DocumentSnapshot document = items.get(position);
            holder.title.setText(value(document.getString("title"), "Untitled case"));
            holder.status.setText("Status: " + value(
                    document.getString("status"),
                    "pending"));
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
            final TextView status;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                title = itemView.findViewById(R.id.textClientCaseTitle);
                status = itemView.findViewById(R.id.textClientCaseStatus);
            }
        }
    }
}
