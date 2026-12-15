package com.dcms.app.ui.client;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.dcms.app.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ClientCaseDetailsActivity extends AppCompatActivity {
    public static final String EXTRA_CASE_ID = "case_id";
    private FirebaseFirestore firestore;
    private CircularProgressIndicator progress;
    private TextView errorView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_client_case_details);

        firestore = FirebaseFirestore.getInstance();
        progress = findViewById(R.id.caseDetailsProgress);
        errorView = findViewById(R.id.textCaseDetailsError);

        MaterialToolbar toolbar = findViewById(R.id.caseDetailsToolbar);
        toolbar.setTitle("");
        toolbar.setNavigationOnClickListener(view -> finish());

        String caseId = getIntent().getStringExtra(EXTRA_CASE_ID);
        if (caseId == null || caseId.isEmpty()) {
            showError(getString(R.string.case_not_found));
            progress.setVisibility(View.GONE);
            return;
        }
        loadCase(caseId);
    }

    private void loadCase(String caseId) {
        firestore.collection("cases").document(caseId).get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        showError(getString(R.string.case_not_found));
                        progress.setVisibility(View.GONE);
                        return;
                    }

                    String uid = FirebaseAuth.getInstance().getCurrentUser() == null
                            ? ""
                            : FirebaseAuth.getInstance().getCurrentUser().getUid();
                    if (!uid.equals(document.getString("clientId"))) {
                        showError(getString(R.string.case_not_found));
                        progress.setVisibility(View.GONE);
                        return;
                    }

                    bindCase(document);
                    loadStatusTimeline(caseId);
                    loadAdvocate(document.getString("advocateId"));
                    loadHearingHistory(caseId);
                    progress.setVisibility(View.GONE);
                })
                .addOnFailureListener(error -> {
                    progress.setVisibility(View.GONE);
                    showError(getString(R.string.error_profile));
                });
    }

    private void bindCase(DocumentSnapshot document) {
        ((TextView) findViewById(R.id.textCaseDetailsTitle)).setText(
                value(document.getString("title"), "Untitled case"));
        ((TextView) findViewById(R.id.textCaseDetailsNumber)).setText(
                value(document.getString("caseNumber"), "Case"));
        ((TextView) findViewById(R.id.textCaseDetailsStatus)).setText(
                value(document.getString("status"), "Submitted"));
    }

    private void loadStatusTimeline(String caseId) {
        TextView empty = findViewById(R.id.textStatusTimelineEmpty);
        LinearLayout list = findViewById(R.id.listStatusTimeline);

        firestore.collection("status_history")
                .whereEqualTo("caseId", caseId)
                .orderBy("changedAt", Query.Direction.ASCENDING)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.isEmpty()) {
                        empty.setVisibility(View.VISIBLE);
                        return;
                    }
                    empty.setVisibility(View.GONE);
                    list.removeAllViews();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        TextView item = timelineText(
                                value(document.getString("previousStatus"), "-")
                                + " -> "
                                + value(document.getString("newStatus"), "-")
                                + formatTime(document.getTimestamp("changedAt"))
                                + commentSuffix(document.getString("comment")));
                        list.addView(item);
                    }
                })
                .addOnFailureListener(error -> {
                    empty.setVisibility(View.VISIBLE);
                });
    }

    private void loadAdvocate(String advocateId) {
        TextView name = findViewById(R.id.textAdvocateName);
        TextView contact = findViewById(R.id.textAdvocateContact);
        if (advocateId == null || advocateId.isEmpty()) {
            name.setText(R.string.no_advocate_assigned);
            contact.setText("");
            return;
        }

        firestore.collection("advocates").document(advocateId).get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        name.setText(R.string.no_advocate_assigned);
                        contact.setText("");
                        return;
                    }
                    name.setText(value(document.getString("name"), "Advocate"));
                    String phone = value(document.getString("phone"), "");
                    String email = value(document.getString("email"), "");
                    contact.setText(phone.isEmpty()
                            ? email
                            : phone + (email.isEmpty() ? "" : "\n" + email));
                })
                .addOnFailureListener(error -> {
                    name.setText(R.string.no_advocate_assigned);
                    contact.setText("");
                });
    }

    private void loadHearingHistory(String caseId) {
        TextView empty = findViewById(R.id.textHearingHistoryEmpty);
        LinearLayout list = findViewById(R.id.listHearingHistory);

        firestore.collection("hearings")
                .whereEqualTo("caseId", caseId)
                .orderBy("hearingDate", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.isEmpty()) {
                        empty.setVisibility(View.VISIBLE);
                        return;
                    }
                    empty.setVisibility(View.GONE);
                    list.removeAllViews();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        String purpose = value(document.getString("purpose"), "Hearing");
                        String court = value(document.getString("courtName"), "");
                        String status = value(document.getString("status"), "");
                        TextView item = timelineText(
                                purpose
                                + formatTime(document.getTimestamp("hearingDate"))
                                + (court.isEmpty() ? "" : "\n" + court)
                                + (status.isEmpty() ? "" : "\nStatus: " + status));
                        list.addView(item);
                    }
                })
                .addOnFailureListener(error -> {
                    empty.setVisibility(View.VISIBLE);
                });
    }

    private TextView timelineText(String text) {
        TextView item = new TextView(this);
        item.setText(text);
        item.setTextColor(getColor(R.color.on_surface));
        item.setPadding(16, 12, 16, 12);
        item.setBackgroundResource(R.drawable.role_icon_background);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = 8;
        item.setLayoutParams(params);
        return item;
    }

    private String formatTime(Timestamp timestamp) {
        if (timestamp == null) return "";
        String date = new SimpleDateFormat(
                "dd MMM yyyy, hh:mm a",
                Locale.getDefault()).format(timestamp.toDate());
        return "\n" + date;
    }

    private String commentSuffix(String comment) {
        if (comment == null || comment.trim().isEmpty()) return "";
        return "\n" + comment;
    }

    private String value(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }
}
