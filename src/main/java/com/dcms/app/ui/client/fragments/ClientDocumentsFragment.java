package com.dcms.app.ui.client.fragments;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ClientDocumentsFragment extends Fragment {
    private FirebaseFirestore firestore;
    private FirebaseStorage storage;
    private ListenerRegistration documentListener;
    private DocumentAdapter adapter;
    private CircularProgressIndicator progress;
    private TextView emptyView;
    private Uri selectedUri;
    private String selectedCaseId;

    private final ActivityResultLauncher<String[]> filePicker =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    uri -> {
                        if (uri != null) {
                            selectedUri = uri;
                        }
                    });

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_client_documents, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();
        progress = view.findViewById(R.id.clientDocumentsProgress);
        emptyView = view.findViewById(R.id.textClientDocumentsEmpty);

        RecyclerView recycler = view.findViewById(R.id.listClientDocuments);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new DocumentAdapter();
        recycler.setAdapter(adapter);

        view.findViewById(R.id.buttonUploadDocument)
                .setOnClickListener(button -> showUploadDialog());
        listenDocuments();
    }

    private void listenDocuments() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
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
                    listenOwnedDocuments(caseIds);
                })
                .addOnFailureListener(error -> {
                    progress.setVisibility(View.GONE);
                    emptyView.setText(R.string.error_profile);
                    emptyView.setVisibility(View.VISIBLE);
                });
    }

    private void listenOwnedDocuments(List<String> caseIds) {
        if (caseIds.isEmpty()) {
            progress.setVisibility(View.GONE);
            adapter.submit(new ArrayList<>());
            emptyView.setText(R.string.no_documents);
            emptyView.setVisibility(View.VISIBLE);
            return;
        }
        List<String> firstBatch = caseIds.size() > 10
                ? caseIds.subList(0, 10)
                : caseIds;
        documentListener = firestore.collection("documents")
                .whereIn("caseId", firstBatch)
                .addSnapshotListener((snapshot, error) -> {
                    progress.setVisibility(View.GONE);
                    if (error != null || snapshot == null) {
                        emptyView.setText(R.string.error_profile);
                        emptyView.setVisibility(View.VISIBLE);
                        return;
                    }
                    List<DocumentSnapshot> owned = new ArrayList<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        if (caseIds.contains(document.getString("caseId"))) {
                            owned.add(document);
                        }
                    }
                    adapter.submit(owned);
                    emptyView.setText(R.string.no_documents);
                    emptyView.setVisibility(owned.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }

    private void showUploadDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_upload_document, null);
        TextInputEditText titleInput =
                dialogView.findViewById(R.id.inputDocumentTitle);
        TextInputEditText descriptionInput =
                dialogView.findViewById(R.id.inputDocumentDescription);
        MaterialAutoCompleteTextView caseInput =
                dialogView.findViewById(R.id.inputDocumentCase);
        MaterialButton chooseButton =
                dialogView.findViewById(R.id.buttonChooseDocument);

        selectedUri = null;
        selectedCaseId = null;
        List<DocumentSnapshot> cases = new ArrayList<>();
        String uid = FirebaseAuth.getInstance().getCurrentUser() == null
                ? ""
                : FirebaseAuth.getInstance().getCurrentUser().getUid();

        firestore.collection("cases")
                .whereEqualTo("clientId", uid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    cases.clear();
                    cases.addAll(snapshot.getDocuments());
                    List<String> labels = new ArrayList<>();
                    for (DocumentSnapshot caseDocument : cases) {
                        labels.add(value(
                                caseDocument.getString("caseNumber"),
                                "Case")
                                + " - "
                                + value(caseDocument.getString("title"), ""));
                    }
                    caseInput.setAdapter(new android.widget.ArrayAdapter<>(
                            requireContext(),
                            android.R.layout.simple_dropdown_item_1line,
                            labels));
                });

        chooseButton.setOnClickListener(button ->
                filePicker.launch(new String[]{
                        "application/pdf",
                        "image/*"}));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.upload_document)
                .setView(dialogView)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.upload, (dialog, which) -> {
                    String title = text(titleInput).trim();
                    String description = text(descriptionInput).trim();
                    String caseLabel = text(caseInput).trim();

                    if (title.isEmpty()) {
                        Toast.makeText(
                                requireContext(),
                                R.string.error_document_title,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (caseLabel.isEmpty()) {
                        Toast.makeText(
                                requireContext(),
                                R.string.error_document_case,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (selectedUri == null) {
                        Toast.makeText(
                                requireContext(),
                                R.string.error_document_file,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    int selectedIndex = -1;
                    for (int i = 0; i < cases.size(); i++) {
                        String label = value(
                                cases.get(i).getString("caseNumber"),
                                "Case")
                                + " - "
                                + value(cases.get(i).getString("title"), "");
                        if (label.equals(caseLabel)) {
                            selectedIndex = i;
                            break;
                        }
                    }
                    if (selectedIndex < 0) {
                        Toast.makeText(
                                requireContext(),
                                R.string.error_document_case,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    selectedCaseId = cases.get(selectedIndex).getId();
                    uploadDocument(title, description);
                })
                .show();
    }

    private void uploadDocument(String title, String description) {
        if (selectedUri == null || selectedCaseId == null) return;
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() == null) return;

        progress.setVisibility(View.VISIBLE);
        String uid = auth.getCurrentUser().getUid();
        String documentId =
                firestore.collection("documents").document().getId();
        String fileName = getFileName(selectedUri);
        String mimeType = requireContext().getContentResolver()
                .getType(selectedUri);
        String storagePath = "documents/" + uid + "/" + selectedCaseId
                + "/" + documentId + "_" + fileName;

        StorageReference reference = storage.getReference().child(storagePath);
        reference.putFile(selectedUri)
                .continueWithTask(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    return reference.getDownloadUrl();
                })
                .addOnSuccessListener(downloadUri -> {
                    long fileSize = getFileSize(selectedUri);
                    Timestamp now = Timestamp.now();
                    Map<String, Object> document = new HashMap<>();
                    document.put("documentId", documentId);
                    document.put("caseId", selectedCaseId);
                    document.put("uploadedBy", uid);
                    document.put("title", title);
                    document.put("description", description);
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
                                        requireContext(),
                                        R.string.document_uploaded,
                                        Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(error -> {
                                progress.setVisibility(View.GONE);
                                reference.delete();
                                Toast.makeText(
                                        requireContext(),
                                        R.string.document_upload_error,
                                        Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(error -> {
                    progress.setVisibility(View.GONE);
                    Toast.makeText(
                            requireContext(),
                            R.string.document_upload_error,
                            Toast.LENGTH_SHORT).show();
                });
    }

    private String getFileName(Uri uri) {
        String name = "document";
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = requireContext().getContentResolver()
                    .query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (index >= 0) name = cursor.getString(index);
                }
            }
        } else if (uri.getPath() != null) {
            name = uri.getLastPathSegment();
        }
        return name == null || name.isEmpty() ? "document" : name;
    }

    private long getFileSize(Uri uri) {
        try (Cursor cursor = requireContext().getContentResolver()
                .query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (index >= 0) return cursor.getLong(index);
            }
        }
        return 0L;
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
        if (documentListener != null) documentListener.remove();
    }

    private static class DocumentAdapter
            extends RecyclerView.Adapter<DocumentAdapter.ViewHolder> {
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
                    .inflate(R.layout.item_client_document, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(
                @NonNull ViewHolder holder,
                int position) {
            DocumentSnapshot document = items.get(position);
            holder.title.setText(value(document.getString("title"), "Document"));
            String fileName = value(document.getString("fileName"), "");
            String description = value(document.getString("description"), "");
            holder.details.setText(description.isEmpty()
                    ? fileName
                    : fileName + "\n" + description);
            holder.itemView.setOnClickListener(view -> {
                String url = document.getString("downloadUrl");
                if (url != null && !url.isEmpty()) {
                    view.getContext().startActivity(new Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(url)));
                }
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
            final TextView details;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                title = itemView.findViewById(R.id.textDocumentTitle);
                details = itemView.findViewById(R.id.textDocumentDetails);
            }
        }
    }
}
