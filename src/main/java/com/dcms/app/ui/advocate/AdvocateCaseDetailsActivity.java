package com.dcms.app.ui.advocate;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.dcms.app.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.HashMap;
import java.util.Map;

public class AdvocateCaseDetailsActivity extends AppCompatActivity {
    public static final String EXTRA_CASE_ID = "case_id";
    private FirebaseFirestore firestore;
    private FirebaseStorage storage;
    private CircularProgressIndicator progress;
    private TextView errorView;
    private TextView statusView;
    private TextInputEditText noteInput;
    private String caseId;
    private DocumentSnapshot caseDocument;

    private final ActivityResultLauncher<String[]> documentPicker =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    this::uploadSelectedDocument);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_advocate_case_details);

        firestore = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();
        progress = findViewById(R.id.advocateCaseDetailsProgress);
        errorView = findViewById(R.id.textAdvocateCaseDetailsError);
        statusView = findViewById(R.id.textAdvocateCaseStatus);
        noteInput = findViewById(R.id.inputAdvocateCaseNote);

        MaterialToolbar toolbar =
                findViewById(R.id.advocateCaseDetailsToolbar);
        toolbar.setTitle("");
        toolbar.setNavigationOnClickListener(view -> finish());

        caseId = getIntent().getStringExtra(EXTRA_CASE_ID);
        if (caseId == null || caseId.isEmpty()) {
            showError(getString(R.string.case_not_found));
            progress.setVisibility(View.GONE);
            return;
        }

        findViewById(R.id.buttonSaveAdvocateCaseNote)
                .setOnClickListener(view -> saveNote());
        findViewById(R.id.buttonCaseInProgress)
                .setOnClickListener(view -> updateStatus("In Progress"));
        findViewById(R.id.buttonCaseClosed)
                .setOnClickListener(view -> updateStatus("Closed"));
        findViewById(R.id.buttonAdvocateUploadDocument)
                .setOnClickListener(view ->
                        documentPicker.launch(new String[]{
                                "application/pdf",
                                "image/*"}));

        loadCase();
    }

    private void loadCase() {
        firestore.collection("cases").document(caseId).get()
                .addOnSuccessListener(document -> {
                    progress.setVisibility(View.GONE);
                    if (!document.exists()) {
                        showError(getString(R.string.case_not_found));
                        return;
                    }
                    String uid = FirebaseAuth.getInstance()
                            .getCurrentUser() == null
                            ? ""
                            : FirebaseAuth.getInstance()
                                    .getCurrentUser().getUid();
                    if (!uid.equals(document.getString("advocateId"))) {
                        showError(getString(
                                R.string.case_update_permission_error));
                        return;
                    }

                    caseDocument = document;
                    ((TextView) findViewById(R.id.textAdvocateCaseTitle))
                            .setText(value(
                                    document.getString("title"),
                                    "Untitled case"));
                    ((TextView) findViewById(R.id.textAdvocateCaseNumber))
                            .setText(value(
                                    document.getString("caseNumber"),
                                    "Case"));
                    statusView.setText(value(
                            document.getString("status"),
                            "Submitted"));
                })
                .addOnFailureListener(error -> {
                    progress.setVisibility(View.GONE);
                    showError(getString(R.string.error_profile));
                });
    }

    private void saveNote() {
        if (caseDocument == null) return;
        String note = noteInput.getText() == null
                ? ""
                : noteInput.getText().toString().trim();
        if (note.isEmpty()) {
            noteInput.setError(getString(R.string.case_notes_hint));
            return;
        }
        noteInput.setError(null);
        updateStatusWithNote(
                value(caseDocument.getString("status"), "Submitted"),
                note);
    }

    private void updateStatus(String newStatus) {
        if (caseDocument == null) return;
        updateStatusWithNote(newStatus, "");
    }

    private void updateStatusWithNote(
            String newStatus,
            String note) {
        if (caseDocument == null) return;
        String uid = FirebaseAuth.getInstance().getCurrentUser() == null
                ? ""
                : FirebaseAuth.getInstance().getCurrentUser().getUid();
        String previousStatus = value(
                caseDocument.getString("status"),
                "Submitted");
        Timestamp now = Timestamp.now();
        String historyId =
                firestore.collection("status_history").document().getId();
        String notificationId =
                firestore.collection("notifications").document().getId();
        String clientId = value(caseDocument.getString("clientId"), "");

        WriteBatch batch = firestore.batch();
        batch.update(
                firestore.collection("cases").document(caseId),
                "status", newStatus,
                "description", mergeDescription(
                        caseDocument.getString("description"),
                        note),
                "updatedAt", now);

        Map<String, Object> history = new HashMap<>();
        history.put("historyId", historyId);
        history.put("caseId", caseId);
        history.put("previousStatus", previousStatus);
        history.put("newStatus", newStatus);
        history.put("changedBy", uid);
        history.put("comment", note.isEmpty()
                ? "Status updated by advocate"
                : note);
        history.put("changedAt", now);
        batch.set(
                firestore.collection("status_history").document(historyId),
                history);

        Map<String, Object> notification = new HashMap<>();
        notification.put("notificationId", notificationId);
        notification.put("recipientId", clientId);
        notification.put("type", "case_status");
        notification.put("title", "Case updated");
        notification.put("message", "The case status changed to " + newStatus
                + (note.isEmpty() ? "." : ": " + note));
        notification.put("caseId", caseId);
        notification.put("relatedDocumentId", "");
        notification.put("isRead", false);
        notification.put("createdAt", now);
        batch.set(
                firestore.collection("notifications").document(notificationId),
                notification);

        batch.commit()
                .addOnSuccessListener(unused -> {
                    statusView.setText(newStatus);
                    caseDocument = null;
                    firestore.collection("cases").document(caseId).get()
                            .addOnSuccessListener(document -> {
                                caseDocument = document;
                            });
                    noteInput.setText("");
                    Toast.makeText(
                            this,
                            note.isEmpty()
                                    ? R.string.case_status_updated
                                    : R.string.note_saved,
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error -> showError(
                        getString(R.string.case_update_error)));
    }

    private String mergeDescription(
            String existingDescription,
            String note) {
        if (note.isEmpty()) return value(existingDescription, "");
        String existing = value(existingDescription, "");
        return existing.isEmpty()
                ? "Advocate note: " + note
                : existing + "\nAdvocate note: " + note;
    }

    private void uploadSelectedDocument(Uri uri) {
        if (uri == null || caseDocument == null) return;
        String uid = FirebaseAuth.getInstance().getCurrentUser() == null
                ? ""
                : FirebaseAuth.getInstance().getCurrentUser().getUid();
        String fileName = getFileName(uri);
        String mimeType = getContentResolver().getType(uri);
        long fileSize = getFileSize(uri);
        Timestamp now = Timestamp.now();
        String documentId =
                firestore.collection("documents").document().getId();
        String storagePath = "documents/" + uid + "/" + caseId
                + "/" + documentId + "_" + fileName;
        StorageReference reference =
                storage.getReference().child(storagePath);

        progress.setVisibility(View.VISIBLE);
        reference.putFile(uri)
                .continueWithTask(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    return reference.getDownloadUrl();
                })
                .addOnSuccessListener(downloadUri -> {
                    Map<String, Object> document = new HashMap<>();
                    document.put("documentId", documentId);
                    document.put("caseId", caseId);
                    document.put("uploadedBy", uid);
                    document.put("title", fileName);
                    document.put("description", "Uploaded by advocate");
                    document.put("fileName", fileName);
                    document.put("fileType", mimeType == null ? "" : mimeType);
                    document.put("fileSize", fileSize);
                    document.put("storagePath", storagePath);
                    document.put("downloadUrl", downloadUri.toString());
                    document.put("uploadedAt", now);

                    firestore.collection("documents").document(documentId)
                            .set(document)
                            .addOnSuccessListener(unused -> {
                                progress.setVisibility(View.GONE);
                                Toast.makeText(
                                        this,
                                        R.string.document_uploaded,
                                        Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(error -> {
                                progress.setVisibility(View.GONE);
                                reference.delete();
                                Toast.makeText(
                                        this,
                                        R.string.document_upload_error,
                                        Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(error -> {
                    progress.setVisibility(View.GONE);
                    Toast.makeText(
                            this,
                            R.string.document_upload_error,
                            Toast.LENGTH_SHORT).show();
                });
    }

    private String getFileName(Uri uri) {
        String name = "document";
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = getContentResolver()
                    .query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index =
                            cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (index >= 0) name = cursor.getString(index);
                }
            }
        } else if (uri.getPath() != null) {
            name = uri.getLastPathSegment();
        }
        return name == null || name.isEmpty() ? "document" : name;
    }

    private long getFileSize(Uri uri) {
        try (Cursor cursor = getContentResolver()
                .query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (index >= 0) return cursor.getLong(index);
            }
        }
        return 0L;
    }

    private String value(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }
}
