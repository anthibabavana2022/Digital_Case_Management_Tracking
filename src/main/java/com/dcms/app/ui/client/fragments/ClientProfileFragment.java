package com.dcms.app.ui.client.fragments;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Build;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.dcms.app.ui.auth.ChooseRoleActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.dcms.app.worker.HearingReminderScheduler;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class ClientProfileFragment extends Fragment {
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private TextInputEditText nameInput;
    private TextInputEditText phoneInput;
    private TextInputEditText emailInput;
    private ListenerRegistration notificationListener;
    private NotificationAdapter notificationAdapter;
    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted) {
                            HearingReminderScheduler.schedule(
                                    requireContext());
                        }
                    });

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_client_profile, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        nameInput = view.findViewById(R.id.inputClientProfileName);
        phoneInput = view.findViewById(R.id.inputClientProfilePhone);
        emailInput = view.findViewById(R.id.inputClientProfileEmail);

        loadProfile();
        view.findViewById(R.id.buttonSaveClientProfile)
                .setOnClickListener(button -> saveProfile());
        view.findViewById(R.id.buttonClientChangePassword)
                .setOnClickListener(button -> showChangePasswordDialog());
        view.findViewById(R.id.buttonClientLogout)
                .setOnClickListener(button -> logout());
        view.findViewById(R.id.buttonDeleteAccount)
                .setOnClickListener(button -> confirmDeleteAccount());

        SwitchMaterial reminderSwitch =
                view.findViewById(R.id.switchHearingReminders);
        SharedPreferences preferences = requireContext().getSharedPreferences(
                "client_preferences",
                Context.MODE_PRIVATE);
        reminderSwitch.setChecked(preferences.getBoolean(
                "hearing_reminders",
                true));
        reminderSwitch.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit()
                    .putBoolean("hearing_reminders", checked)
                    .apply();
            if (checked) {
                enableHearingReminders();
            } else {
                HearingReminderScheduler.cancel(requireContext());
            }
        });
        if (reminderSwitch.isChecked()) {
            enableHearingReminders();
        }

        RecyclerView notifications =
                view.findViewById(R.id.listClientNotifications);
        notifications.setLayoutManager(new LinearLayoutManager(requireContext()));
        notificationAdapter = new NotificationAdapter();
        notifications.setAdapter(notificationAdapter);
        listenNotifications(view);
    }

    private void loadProfile() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        emailInput.setText(user.getEmail());

        firestore.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) return;
                    nameInput.setText(document.getString("name"));
                    phoneInput.setText(document.getString("phone"));
                    emailInput.setText(value(
                            document.getString("email"),
                            value(user.getEmail(), "")));
                });
    }

    private void enableHearingReminders() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        HearingReminderScheduler.schedule(requireContext());
    }

    private void saveProfile() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        String name = text(nameInput).trim();
        String phone = text(phoneInput).trim();

        if (name.isEmpty()) {
            nameInput.setError(getString(R.string.error_name_required));
            return;
        }
        if (phone.isEmpty()) {
            phoneInput.setError(getString(R.string.error_phone_required));
            return;
        }

        firestore.collection("users").document(user.getUid())
                .update(
                        "name", name,
                        "phone", phone,
                        "updatedAt", Timestamp.now())
                .addOnSuccessListener(unused -> {
                    user.updateProfile(
                            new com.google.firebase.auth.UserProfileChangeRequest
                                    .Builder()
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

    private void listenNotifications(View view) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        TextView empty = view.findViewById(R.id.textClientNotificationsEmpty);

        notificationListener = firestore.collection("notifications")
                .whereEqualTo("recipientId", user.getUid())
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null) {
                        empty.setVisibility(View.VISIBLE);
                        return;
                    }
                    notificationAdapter.submit(snapshot.getDocuments());
                    empty.setVisibility(snapshot.isEmpty()
                            ? View.VISIBLE
                            : View.GONE);
                });
    }

    private void showChangePasswordDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_change_password, null);
        EditText password =
                dialogView.findViewById(R.id.inputNewPassword);
        EditText confirm =
                dialogView.findViewById(R.id.inputConfirmNewPassword);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.change_password)
                .setView(dialogView)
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

    private void confirmDeleteAccount() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_account_title)
                .setMessage(R.string.delete_account_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete_account, (dialog, which) ->
                        deleteAccount())
                .show();
    }

    private void deleteAccount() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        String uid = user.getUid();

        firestore.collection("users").document(uid).delete()
                .addOnSuccessListener(unused ->
                        user.delete()
                                .addOnSuccessListener(done -> {
                                    auth.signOut();
                                    Toast.makeText(
                                            requireContext(),
                                            R.string.account_deleted,
                                            Toast.LENGTH_SHORT).show();
                                    logout();
                                })
                                .addOnFailureListener(error -> Toast.makeText(
                                        requireContext(),
                                        R.string.account_delete_error,
                                        Toast.LENGTH_LONG).show()))
                .addOnFailureListener(error -> Toast.makeText(
                        requireContext(),
                        R.string.account_delete_error,
                        Toast.LENGTH_LONG).show());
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
        if (notificationListener != null) notificationListener.remove();
    }

    private static class NotificationAdapter
            extends RecyclerView.Adapter<NotificationAdapter.ViewHolder> {
        private final List<DocumentSnapshot> items = new ArrayList<>();

        void submit(List<DocumentSnapshot> notifications) {
            items.clear();
            items.addAll(notifications);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent,
                int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_client_notification, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(
                @NonNull ViewHolder holder,
                int position) {
            DocumentSnapshot notification = items.get(position);
            holder.title.setText(value(
                    notification.getString("title"),
                    "Notification"));
            holder.message.setText(value(
                    notification.getString("message"),
                    ""));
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
            final TextView message;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                title = itemView.findViewById(R.id.textNotificationTitle);
                message = itemView.findViewById(R.id.textNotificationMessage);
            }
        }
    }
}
