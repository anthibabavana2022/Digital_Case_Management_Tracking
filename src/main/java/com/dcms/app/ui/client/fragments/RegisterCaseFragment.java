package com.dcms.app.ui.client.fragments;

import android.app.DatePickerDialog;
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

import com.dcms.app.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class RegisterCaseFragment extends Fragment {
    private FirebaseFirestore firestore;
    private TextInputEditText inputTitle;
    private TextInputEditText inputDescription;
    private TextInputEditText inputCategory;
    private TextInputEditText inputCourtName;
    private TextInputEditText inputCourtPlace;
    private MaterialAutoCompleteTextView inputPriority;
    private MaterialButton buttonFilingDate;
    private MaterialButton buttonSubmit;
    private CircularProgressIndicator progress;
    private TextView errorView;
    private Timestamp filingDate;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_register_case, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        inputTitle = view.findViewById(R.id.inputCaseTitle);
        inputDescription = view.findViewById(R.id.inputCaseDescription);
        inputCategory = view.findViewById(R.id.inputCaseCategory);
        inputCourtName = view.findViewById(R.id.inputCourtName);
        inputCourtPlace = view.findViewById(R.id.inputCourtPlace);
        inputPriority = view.findViewById(R.id.inputPriority);
        buttonFilingDate = view.findViewById(R.id.buttonFilingDate);
        buttonSubmit = view.findViewById(R.id.buttonSubmitCase);
        progress = view.findViewById(R.id.registerCaseProgress);
        errorView = view.findViewById(R.id.textRegisterCaseError);

        inputPriority.setAdapter(new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_dropdown_item_1line,
                new String[]{"Low", "Medium", "High"}));
        inputPriority.setText("Medium", false);

        buttonFilingDate.setOnClickListener(button -> showDatePicker());
        buttonSubmit.setOnClickListener(button -> submitCase());
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        if (filingDate != null) {
            calendar.setTime(filingDate.toDate());
        }

        new DatePickerDialog(
                requireContext(),
                (picker, year, month, day) -> {
                    Calendar selected = Calendar.getInstance();
                    selected.set(year, month, day, 0, 0, 0);
                    selected.set(Calendar.MILLISECOND, 0);
                    filingDate = new Timestamp(selected.getTime());
                    String date = new SimpleDateFormat(
                            "dd MMM yyyy",
                            Locale.getDefault()).format(selected.getTime());
                    buttonFilingDate.setText(date);
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void submitCase() {
        String title = text(inputTitle).trim();
        String description = text(inputDescription).trim();
        String category = text(inputCategory).trim();
        String courtName = text(inputCourtName).trim();
        String courtPlace = text(inputCourtPlace).trim();
        String priority = text(inputPriority).trim();

        errorView.setVisibility(View.GONE);
        boolean valid = true;

        if (title.isEmpty()) {
            inputTitle.setError(getString(R.string.error_case_title));
            valid = false;
        } else inputTitle.setError(null);

        if (description.isEmpty()) {
            inputDescription.setError(getString(R.string.error_case_description));
            valid = false;
        } else inputDescription.setError(null);

        if (category.isEmpty()) {
            inputCategory.setError(getString(R.string.error_case_category));
            valid = false;
        } else inputCategory.setError(null);

        if (courtName.isEmpty()) {
            inputCourtName.setError(getString(R.string.error_court_name));
            valid = false;
        } else inputCourtName.setError(null);

        if (courtPlace.isEmpty()) {
            inputCourtPlace.setError(getString(R.string.error_court_place));
            valid = false;
        } else inputCourtPlace.setError(null);

        if (filingDate == null) {
            showError(getString(R.string.error_filing_date));
            valid = false;
        }

        if (!valid) return;

        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() == null) {
            showError(getString(R.string.error_profile));
            return;
        }

        setLoading(true);
        Timestamp now = Timestamp.now();
        String caseId = firestore.collection("cases").document().getId();
        String caseNumber = "DCM-" + now.toDate().getTime();

        Map<String, Object> caseData = new HashMap<>();
        caseData.put("caseId", caseId);
        caseData.put("caseNumber", caseNumber);
        caseData.put("title", title);
        caseData.put("description", description);
        caseData.put("clientId", auth.getCurrentUser().getUid());
        caseData.put("advocateId", "");
        caseData.put("category", category);
        caseData.put("courtName", courtName);
        caseData.put("courtPlace", courtPlace);
        caseData.put("filingDate", filingDate);
        caseData.put("status", "Submitted");
        caseData.put("priority", priority);
        caseData.put("createdBy", auth.getCurrentUser().getUid());
        caseData.put("createdAt", now);
        caseData.put("updatedAt", now);
        caseData.put("clientName",
                value(auth.getCurrentUser().getDisplayName(), ""));
        caseData.put("clientEmail",
                value(auth.getCurrentUser().getEmail(), ""));
        caseData.put("clientPhone", "");

        firestore.collection("users")
                .document(auth.getCurrentUser().getUid())
                .get()
                .addOnSuccessListener(userDocument -> {
                    caseData.put("clientName", value(
                            userDocument.getString("name"),
                            value(auth.getCurrentUser().getDisplayName(), "")));
                    caseData.put("clientPhone", value(
                            userDocument.getString("phone"),
                            ""));
                    saveCase(caseId, caseData);
                })
                .addOnFailureListener(error ->
                        saveCase(caseId, caseData));
    }

    private String text(TextView input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private void saveCase(String caseId, Map<String, Object> caseData) {
        firestore.collection("cases").document(caseId)
                .set(caseData)
                .addOnSuccessListener(unused -> {
                    setLoading(false);
                    Toast.makeText(
                            requireContext(),
                            R.string.case_registered,
                            Toast.LENGTH_LONG).show();
                    clearForm();
                })
                .addOnFailureListener(error -> {
                    setLoading(false);
                    showError(getString(R.string.case_register_error));
                });
    }

    private String value(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private void clearForm() {
        inputTitle.setText("");
        inputDescription.setText("");
        inputCategory.setText("");
        inputCourtName.setText("");
        inputCourtPlace.setText("");
        inputPriority.setText("Medium", false);
        filingDate = null;
        buttonFilingDate.setText(R.string.filing_date);
    }

    private void setLoading(boolean loading) {
        buttonSubmit.setEnabled(!loading);
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        buttonSubmit.setText(loading ? "" : getString(R.string.submit_case));
    }

    private void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }
}
