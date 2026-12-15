package com.dcms.app.ui.advocate.fragments;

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
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdvocateProfileFragment extends Fragment {
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private TextInputEditText nameInput;
    private TextInputEditText phoneInput;
    private TextInputEditText emailInput;
    private TextInputEditText barNumberInput;
    private TextInputEditText specializationsInput;
    private TextInputEditText experienceInput;
    private TextInputEditText officeInput;
    private SwitchMaterial availabilitySwitch;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_advocate_profile, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        nameInput = view.findViewById(R.id.inputAdvocateProfileName);
        phoneInput = view.findViewById(R.id.inputAdvocateProfilePhone);
        emailInput = view.findViewById(R.id.inputAdvocateProfileEmail);
        barNumberInput = view.findViewById(R.id.inputAdvocateProfileBarNumber);
        specializationsInput =
                view.findViewById(R.id.inputAdvocateProfileSpecializations);
        experienceInput =
                view.findViewById(R.id.inputAdvocateProfileExperience);
        officeInput =
                view.findViewById(R.id.inputAdvocateProfileOffice);
        availabilitySwitch =
                view.findViewById(R.id.switchAdvocateAvailability);

        loadProfile();
        view.findViewById(R.id.buttonSaveAdvocateProfile)
                .setOnClickListener(button -> saveProfile());
        view.findViewById(R.id.buttonAdvocateChangePassword)
                .setOnClickListener(button -> showChangePasswordDialog());
        view.findViewById(R.id.buttonAdvocateLogout)
                .setOnClickListener(button -> logout());
    }

    private void loadProfile() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        String uid = user.getUid();
        emailInput.setText(user.getEmail());

        firestore.collection("users").document(uid).get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        nameInput.setText(document.getString("name"));
                        phoneInput.setText(document.getString("phone"));
                        emailInput.setText(value(
                                document.getString("email"),
                                value(user.getEmail(), "")));
                    }
                });

        firestore.collection("advocates").document(uid).get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) return;
                    barNumberInput.setText(document.getString("barCouncilNumber"));
                    List<String> specializations =
                            (List<String>) document.get("specializations");
                    if (specializations != null) {
                        specializationsInput.setText(
                                String.join(", ", specializations));
                    }
                    Long experience = document.getLong("experienceYears");
                    experienceInput.setText(experience == null
                            ? "0"
                            : String.valueOf(experience));
                    officeInput.setText(document.getString("officeAddress"));
                    Boolean available =
                            document.getBoolean("isAvailable");
                    availabilitySwitch.setChecked(
                            Boolean.TRUE.equals(available));
                });
    }

    private void saveProfile() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        String name = text(nameInput).trim();
        String phone = text(phoneInput).trim();
        String specializationsText =
                text(specializationsInput).trim();
        String experienceText = text(experienceInput).trim();
        String office = text(officeInput).trim();

        boolean valid = true;
        if (name.isEmpty()) {
            nameInput.setError(getString(R.string.error_name_required));
            valid = false;
        } else nameInput.setError(null);
        if (phone.isEmpty()) {
            phoneInput.setError(getString(R.string.error_phone_required));
            valid = false;
        } else phoneInput.setError(null);
        if (specializationsText.isEmpty()) {
            specializationsInput.setError(
                    getString(R.string.error_specializations));
            valid = false;
        } else specializationsInput.setError(null);

        int experience = 0;
        try {
            experience = Integer.parseInt(experienceText);
            if (experience < 0) throw new NumberFormatException();
        } catch (NumberFormatException error) {
            experienceInput.setError(getString(R.string.error_experience));
            valid = false;
        }
        if (!valid) return;

        List<String> specializations = new ArrayList<>();
        for (String specialization :
                specializationsText.split(",")) {
            String value = specialization.trim();
            if (!value.isEmpty()) specializations.add(value);
        }
        if (specializations.isEmpty()) {
            specializationsInput.setError(
                    getString(R.string.error_specializations));
            return;
        }

        String uid = user.getUid();
        Timestamp now = Timestamp.now();
        Map<String, Object> userUpdates = new HashMap<>();
        userUpdates.put("name", name);
        userUpdates.put("phone", phone);
        userUpdates.put("updatedAt", now);

        Map<String, Object> advocateUpdates = new HashMap<>();
        advocateUpdates.put("name", name);
        advocateUpdates.put("phone", phone);
        advocateUpdates.put("specializations", specializations);
        advocateUpdates.put("experienceYears", experience);
        advocateUpdates.put("officeAddress", office);
        advocateUpdates.put("isAvailable",
                availabilitySwitch.isChecked());
        advocateUpdates.put("profileImageUrl", "");
        advocateUpdates.put("updatedAt", now);

        WriteBatch batch = firestore.batch();
        batch.update(
                firestore.collection("users").document(uid),
                userUpdates);
        batch.update(
                firestore.collection("advocates").document(uid),
                advocateUpdates);
        batch.commit()
                .addOnSuccessListener(unused -> {
                    user.updateProfile(
                            new com.google.firebase.auth
                                    .UserProfileChangeRequest.Builder()
                                    .setDisplayName(name)
                                    .build());
                    Toast.makeText(
                            requireContext(),
                            R.string.profile_saved,
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error -> Toast.makeText(
                        requireContext(),
                        R.string.profile_save_error,
                        Toast.LENGTH_SHORT).show());
    }

    private void showChangePasswordDialog() {
        View view = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_change_password, null);
        EditText password =
                view.findViewById(R.id.inputNewPassword);
        EditText confirm =
                view.findViewById(R.id.inputConfirmNewPassword);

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

    private String text(TextView input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private String value(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
    }
}
