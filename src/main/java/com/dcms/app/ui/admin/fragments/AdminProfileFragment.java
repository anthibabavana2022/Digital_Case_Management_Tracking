package com.dcms.app.ui.admin.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.dcms.app.R;
import com.dcms.app.ui.auth.ChooseRoleActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class AdminProfileFragment extends Fragment {
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private TextInputEditText nameInput;
    private TextInputEditText emailInput;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_admin_settings, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        nameInput = view.findViewById(R.id.inputAdminName);
        emailInput = view.findViewById(R.id.inputAdminEmail);

        loadProfile();
        view.findViewById(R.id.buttonSaveAdminProfile)
                .setOnClickListener(button -> saveProfile());
        view.findViewById(R.id.buttonAddCaseType)
                .setOnClickListener(button -> addCaseType());
        view.findViewById(R.id.buttonChangePassword)
                .setOnClickListener(button -> showChangePasswordDialog());
        view.findViewById(R.id.buttonAdminLogout)
                .setOnClickListener(button -> logout());
        view.findViewById(R.id.buttonOpenReports)
                .setOnClickListener(button ->
                        requireActivity().getSupportFragmentManager()
                                .beginTransaction()
                                .replace(
                                        R.id.adminFragmentContainer,
                                        new AdminReportsFragment())
                                .commit());
    }

    private void loadProfile() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        nameInput.setText(user.getDisplayName());
        emailInput.setText(user.getEmail());

        firestore.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        String name = document.getString("name");
                        String email = document.getString("email");
                        if (name != null) nameInput.setText(name);
                        if (email != null) emailInput.setText(email);
                    }
                });
    }

    private void saveProfile() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        String name = nameInput.getText() == null
                ? ""
                : nameInput.getText().toString().trim();
        String email = emailInput.getText() == null
                ? ""
                : emailInput.getText().toString().trim();

        if (name.isEmpty()) {
            nameInput.setError(getString(R.string.error_name_required));
            return;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError(getString(R.string.error_email_invalid));
            return;
        }

        Map<String, Object> profile = new HashMap<>();
        profile.put("name", name);
        profile.put("email", email);
        profile.put("updatedAt", Timestamp.now());

        firestore.collection("users").document(user.getUid())
                .update(profile)
                .addOnSuccessListener(unused -> {
                    user.updateEmail(email);
                    Toast.makeText(
                            requireContext(),
                            R.string.profile_updated,
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error -> Toast.makeText(
                        requireContext(),
                        R.string.error_profile,
                        Toast.LENGTH_SHORT).show());
    }

    private void addCaseType() {
        EditText input = new EditText(requireContext());
        input.setHint(R.string.add_case_type);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.case_types)
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.add_case_type, (dialog, which) -> {
                    String type = input.getText().toString().trim();
                    if (type.isEmpty()) return;
                    Map<String, Object> caseType = new HashMap<>();
                    caseType.put("name", type);
                    caseType.put("createdAt", Timestamp.now());
                    firestore.collection("settings")
                            .document("case_types")
                            .collection("types")
                            .document()
                            .set(caseType)
                            .addOnSuccessListener(unused -> Toast.makeText(
                                    requireContext(),
                                    R.string.case_type_added,
                                    Toast.LENGTH_SHORT).show())
                            .addOnFailureListener(error -> Toast.makeText(
                                    requireContext(),
                                    R.string.error_profile,
                                    Toast.LENGTH_SHORT).show());
                })
                .show();
    }

    private void showChangePasswordDialog() {
        View view = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_change_password, null);
        EditText password = view.findViewById(R.id.inputNewPassword);
        EditText confirm = view.findViewById(R.id.inputConfirmNewPassword);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.change_password)
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.change_password, (dialog, which) -> {
                    String newPassword = password.getText().toString();
                    String confirmPassword = confirm.getText().toString();
                    if (newPassword.length() < 6
                            || !newPassword.equals(confirmPassword)) {
                        Toast.makeText(
                                requireContext(),
                                R.string.error_password_match,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    FirebaseUser user = auth.getCurrentUser();
                    if (user != null) {
                        user.updatePassword(newPassword)
                                .addOnSuccessListener(unused -> Toast.makeText(
                                        requireContext(),
                                        R.string.password_changed,
                                        Toast.LENGTH_SHORT).show())
                                .addOnFailureListener(error -> Toast.makeText(
                                        requireContext(),
                                        R.string.password_change_error,
                                        Toast.LENGTH_SHORT).show());
                    }
                })
                .show();
    }

    private void logout() {
        auth.signOut();
        Intent intent = new Intent(requireContext(), ChooseRoleActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        requireActivity().finish();
    }
}
