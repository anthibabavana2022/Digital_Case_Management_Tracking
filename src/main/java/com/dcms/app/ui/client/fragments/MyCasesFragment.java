package com.dcms.app.ui.client.fragments;

import android.content.Intent;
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
import com.dcms.app.ui.client.ClientCaseDetailsActivity;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MyCasesFragment extends Fragment {
    private FirebaseFirestore firestore;
    private ListenerRegistration listener;
    private MyCaseAdapter adapter;
    private final List<DocumentSnapshot> allCases = new ArrayList<>();
    private String activeFilter = "all";
    private String searchQuery = "";
    private CircularProgressIndicator progress;
    private TextView emptyView;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_my_cases, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        progress = view.findViewById(R.id.myCasesProgress);
        emptyView = view.findViewById(R.id.textMyCasesEmpty);

        RecyclerView recycler = view.findViewById(R.id.listMyCases);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new MyCaseAdapter();
        recycler.setAdapter(adapter);

        SearchView search = view.findViewById(R.id.searchMyCases);
        search.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                searchQuery = query == null ? "" : query;
                applyFilters();
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                searchQuery = newText == null ? "" : newText;
                applyFilters();
                return true;
            }
        });

        ChipGroup filters = view.findViewById(R.id.chipMyCaseFilters);
        filters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipPendingCases) activeFilter = "pending";
            else if (id == R.id.chipActiveCases) activeFilter = "active";
            else if (id == R.id.chipClosedCases) activeFilter = "closed";
            else activeFilter = "all";
            applyFilters();
        });

        view.findViewById(R.id.buttonRegisterCase).setOnClickListener(button ->
                requireActivity().getSupportFragmentManager().beginTransaction()
                        .replace(
                                R.id.clientFragmentContainer,
                                new RegisterCaseFragment())
                        .commit());

        listenCases();
    }

    private void listenCases() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            progress.setVisibility(View.GONE);
            emptyView.setVisibility(View.VISIBLE);
            return;
        }

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        progress.setVisibility(View.VISIBLE);
        listener = firestore.collection("cases")
                .whereEqualTo("clientId", uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, error) -> {
                    progress.setVisibility(View.GONE);
                    if (error != null || snapshot == null) {
                        emptyView.setText(R.string.error_profile);
                        emptyView.setVisibility(View.VISIBLE);
                        return;
                    }
                    allCases.clear();
                    allCases.addAll(snapshot.getDocuments());
                    applyFilters();
                });
    }

    private void applyFilters() {
        String query = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<DocumentSnapshot> filtered = new ArrayList<>();

        for (DocumentSnapshot document : allCases) {
            String status = value(document.getString("status")).toLowerCase(Locale.ROOT);
            if (!matchesFilter(status)) continue;

            String searchable = (
                    value(document.getString("title")) + " "
                    + value(document.getString("caseNumber")) + " "
                    + value(document.getString("category")) + " "
                    + value(document.getString("courtName")) + " "
                    + value(document.getString("courtPlace")))
                    .toLowerCase(Locale.ROOT);
            if (query.isEmpty() || searchable.contains(query)) {
                filtered.add(document);
            }
        }

        adapter.submit(filtered);
        emptyView.setText(R.string.no_matching_cases);
        emptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private boolean matchesFilter(String status) {
        if ("all".equals(activeFilter)) return true;
        if ("pending".equals(activeFilter)) {
            return "submitted".equals(status)
                    || "pending".equals(status)
                    || "pending review".equals(status);
        }
        if ("active".equals(activeFilter)) {
            return "approved".equals(status)
                    || "active".equals(status)
                    || "in progress".equals(status);
        }
        return "closed".equals(status)
                || "completed".equals(status)
                || "rejected".equals(status);
    }

    private String value(String value) {
        return value == null ? "" : value;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (listener != null) listener.remove();
    }

    private static class MyCaseAdapter
            extends RecyclerView.Adapter<MyCaseAdapter.ViewHolder> {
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
            holder.status.setText(value(
                    document.getString("caseNumber"),
                    "Case")
                    + " - "
                    + value(document.getString("status"), "Pending"));
            holder.itemView.setOnClickListener(view -> {
                Intent intent = new Intent(
                        view.getContext(),
                        ClientCaseDetailsActivity.class);
                intent.putExtra(
                        ClientCaseDetailsActivity.EXTRA_CASE_ID,
                        document.getId());
                view.getContext().startActivity(intent);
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
