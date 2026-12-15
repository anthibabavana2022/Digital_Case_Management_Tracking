package com.dcms.app.ui.auth;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.dcms.app.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Map;

public class AdvocateRegisterActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private TextInputEditText inputName;
    private TextInputEditText inputEnrolment;
    private TextInputEditText inputPhone;
    private TextInputEditText inputEmail;
    private TextInputEditText inputPassword;
    private TextInputEditText inputConfirmPassword;
    private TextView textError;
    private MaterialButton buttonRegister;
    private CircularProgressIndicator progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_advocate_register);

        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        MaterialToolbar toolbar = findViewById(R.id.advocateRegisterToolbar);
        toolbar.setTitle("");
        toolbar.setNavigationOnClickListener(view -> {
            Log.d("NAV", "clicked advocate register back");
            finish();
        });

        inputName = findViewById(R.id.inputAdvocateName);
        inputEnrolment = findViewById(R.id.inputEnrolmentNumber);
        inputPhone = findViewById(R.id.inputAdvocatePhone);
        inputEmail = findViewById(R.id.inputAdvocateEmail);
        inputPassword = findViewById(R.id.inputAdvocatePassword);
        inputConfirmPassword = findViewById(R.id.inputAdvocateConfirmPassword);
        textError = findViewById(R.id.textAdvocateRegisterError);
        buttonRegister = findViewById(R.id.buttonAdvocateRegister);
        progress = findViewById(R.id.advocateRegisterProgress);

        buttonRegister.setOnClickListener(view -> {
            Log.d("NAV", "clicked advocate register");
            registerAdvocate();
        });
        findViewById(R.id.buttonAdvocateSignIn).setOnClickListener(view -> {
            Log.d("NAV", "clicked advocate sign in");
            openLogin();
        });
    }

    private void registerAdvocate() {
        String name = text(inputName).trim();
        String enrolment = text(inputEnrolment).trim();
        String phone = text(inputPhone).trim();
        String email = text(inputEmail).trim();
        String password = text(inputPassword);
        String confirmPassword = text(inputConfirmPassword);

        textError.setVisibility(View.GONE);
        boolean valid = true;

        if (name.isEmpty()) {
            inputName.setError(getString(R.string.error_name_required));
            valid = false;
        } else inputName.setError(null);

        if (enrolment.isEmpty()) {
            inputEnrolment.setError(getString(R.string.error_enrolment_required));
            valid = false;
        } else inputEnrolment.setError(null);

        if (phone.isEmpty()) {
            inputPhone.setError(getString(R.string.error_phone_required));
            valid = false;
        } else if (!phone.matches("^[+]?[0-9 ()-]{7,15}$")) {
            inputPhone.setError(getString(R.string.error_phone_invalid));
            valid = false;
        } else inputPhone.setError(null);

        if (email.isEmpty()) {
            inputEmail.setError(getString(R.string.error_email_required));
            valid = false;
        } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.setError(getString(R.string.error_email_invalid));
            valid = false;
        } else inputEmail.setError(null);

        if (password.isEmpty()) {
            inputPassword.setError(getString(R.string.error_password_required));
            valid = false;
        } else if (password.length() < 6) {
            inputPassword.setError(getString(R.string.error_password_short));
            valid = false;
        } else inputPassword.setError(null);

        if (!password.equals(confirmPassword)) {
            inputConfirmPassword.setError(getString(R.string.error_password_match));
            valid = false;
        } else inputConfirmPassword.setError(null);

        if (!valid) return;

        setLoading(true);
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser firebaseUser = result.getUser();
                    if (firebaseUser == null) {
                        setLoading(false);
                        showError(getString(R.string.error_register));
                        return;
                    }
                    updateDisplayName(firebaseUser, name);
                    createAdvocateDocuments(firebaseUser, name, phone, email, enrolment);
                })
                .addOnFailureListener(error -> {
                    setLoading(false);
                    showError(getString(R.string.error_register));
                });
    }

    private void createAdvocateDocuments(
            FirebaseUser firebaseUser,
            String name,
            String phone,
            String email,
            String enrolment) {
        Timestamp now = Timestamp.now();
        String uid = firebaseUser.getUid();

        Map<String, Object> user = new HashMap<>();
        user.put("uid", uid);
        user.put("name", name);
        user.put("email", email);
        user.put("phone", phone);
        user.put("role", "advocate");
        user.put("profileImageUrl", "");
        user.put("isActive", false);
        user.put("status", "pending");
        user.put("createdAt", now);
        user.put("updatedAt", now);

        Map<String, Object> advocate = new HashMap<>();
        advocate.put("uid", uid);
        advocate.put("name", name);
        advocate.put("email", email);
        advocate.put("phone", phone);
        advocate.put("barCouncilNumber", enrolment);
        advocate.put("specializations", new java.util.ArrayList<String>());
        advocate.put("experienceYears", 0);
        advocate.put("officeAddress", "");
        advocate.put("profileImageUrl", "");
        advocate.put("isVerified", false);
        advocate.put("isAvailable", false);
        advocate.put("status", "pending");
        advocate.put("createdAt", now);
        advocate.put("updatedAt", now);

        WriteBatch batch = firestore.batch();
        batch.set(firestore.collection("users").document(uid), user);
        batch.set(firestore.collection("advocates").document(uid), advocate);
        batch.commit()
                .addOnSuccessListener(unused -> {
                    setLoading(false);
                    firebaseUser.updateProfile(
                            new UserProfileChangeRequest.Builder()
                                    .setDisplayName(name)
                                    .build());
                    Toast.makeText(
                            this,
                            getString(R.string.advocate_register_success),
                            Toast.LENGTH_LONG).show();
                    finish();
                })
                .addOnFailureListener(error -> {
                    setLoading(false);
                    firebaseUser.delete();
                    auth.signOut();
                    showError(getString(R.string.error_create_profile));
                });
    }

    private void updateDisplayName(FirebaseUser user, String name) {
        user.updateProfile(new UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build());
    }

    private String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private void setLoading(boolean loading) {
        buttonRegister.setEnabled(!loading);
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        buttonRegister.setText(loading ? "" : getString(R.string.register));
        inputName.setEnabled(!loading);
        inputEnrolment.setEnabled(!loading);
        inputPhone.setEnabled(!loading);
        inputEmail.setEnabled(!loading);
        inputPassword.setEnabled(!loading);
        inputConfirmPassword.setEnabled(!loading);
    }

    private void showError(String message) {
        textError.setText(message);
        textError.setVisibility(View.VISIBLE);
    }

    private void openLogin() {
        android.content.Intent intent = new android.content.Intent(this, LoginActivity.class);
        intent.putExtra(ChooseRoleActivity.EXTRA_ROLE, "advocate");
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }
}
