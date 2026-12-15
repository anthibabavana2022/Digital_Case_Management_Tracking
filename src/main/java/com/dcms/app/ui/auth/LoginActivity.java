package com.dcms.app.ui.auth;

import android.content.Intent;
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
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Locale;

public class LoginActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private TextInputEditText inputEmail;
    private TextInputEditText inputPassword;
    private TextView textLoginError;
    private MaterialButton buttonSignIn;
    private MaterialButton buttonForgotPassword;
    private MaterialButton buttonCreateAccount;
    private CircularProgressIndicator loginProgress;
    private String selectedRole;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        selectedRole = getIntent().getStringExtra(ChooseRoleActivity.EXTRA_ROLE);
        if (selectedRole == null) {
            selectedRole = "client";
        }

        MaterialToolbar toolbar = findViewById(R.id.loginToolbar);
        toolbar.setTitle("");
        toolbar.setNavigationOnClickListener(view -> {
            Log.d("NAV", "clicked login back");
            finish();
        });

        TextView textSelectedRole = findViewById(R.id.textSelectedRole);
        textSelectedRole.setText(getString(
                R.string.selected_role,
                capitalize(selectedRole)));

        inputEmail = findViewById(R.id.inputEmail);
        inputPassword = findViewById(R.id.inputPassword);
        textLoginError = findViewById(R.id.textLoginError);
        buttonSignIn = findViewById(R.id.buttonSignIn);
        buttonForgotPassword = findViewById(R.id.buttonForgotPassword);
        buttonCreateAccount = findViewById(R.id.buttonCreateAccount);
        loginProgress = findViewById(R.id.loginProgress);

        buttonSignIn.setOnClickListener(view -> {
            Log.d("NAV", "clicked sign in");
            attemptLogin();
        });
        buttonForgotPassword.setOnClickListener(view -> {
            Log.d("NAV", "clicked forgot password");
            sendPasswordReset();
        });
        if ("client".equalsIgnoreCase(selectedRole)) {
            buttonCreateAccount.setVisibility(View.VISIBLE);
            buttonCreateAccount.setOnClickListener(view -> {
                Log.d("NAV", "clicked create client account");
                startActivity(new Intent(this, ClientRegisterActivity.class));
            });
        } else if ("advocate".equalsIgnoreCase(selectedRole)) {
            buttonCreateAccount.setVisibility(View.VISIBLE);
            buttonCreateAccount.setOnClickListener(view -> {
                Log.d("NAV", "clicked create advocate account");
                startActivity(new Intent(this, AdvocateRegisterActivity.class));
            });
        } else {
            buttonCreateAccount.setVisibility(View.GONE);
        }
    }

    private void attemptLogin() {
        String email = inputEmail.getText() == null
                ? ""
                : inputEmail.getText().toString().trim();
        String password = inputPassword.getText() == null
                ? ""
                : inputPassword.getText().toString();

        textLoginError.setVisibility(View.GONE);
        boolean valid = true;

        if (email.isEmpty()) {
            inputEmail.setError(getString(R.string.error_email_required));
            valid = false;
        } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.setError(getString(R.string.error_email_invalid));
            valid = false;
        } else {
            inputEmail.setError(null);
        }

        if (password.isEmpty()) {
            inputPassword.setError(getString(R.string.error_password_required));
            valid = false;
        } else if (password.length() < 6) {
            inputPassword.setError(getString(R.string.error_password_short));
            valid = false;
        } else {
            inputPassword.setError(null);
        }

        if (!valid) {
            return;
        }

        setLoading(true);
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> verifyUserProfile(
                        result.getUser() == null ? null : result.getUser().getUid()))
                .addOnFailureListener(error -> {
                    setLoading(false);
                    showError(getString(R.string.error_login));
                });
    }

    private void verifyUserProfile(String uid) {
        if (uid == null) {
            setLoading(false);
            auth.signOut();
            showError(getString(R.string.error_profile));
            return;
        }

        firestore.collection("users").document(uid).get()
                .addOnSuccessListener(this::handleProfile)
                .addOnFailureListener(error -> {
                    setLoading(false);
                    auth.signOut();
                    showError(getString(R.string.error_profile));
                });
    }

    private void handleProfile(DocumentSnapshot document) {
        if (!document.exists()) {
            setLoading(false);
            auth.signOut();
            showError(getString(R.string.error_profile));
            return;
        }

        Boolean isActive = document.getBoolean("isActive");
        String role = document.getString("role");
        String status = document.getString("status");

        if (role == null || !selectedRole.equalsIgnoreCase(role)) {
            setLoading(false);
            showError(getString(R.string.error_role));
            auth.signOut();
            return;
        }

        if ("advocate".equalsIgnoreCase(role)) {
            verifyAdvocateStatus(uidFor(document), isActive, status);
            return;
        }

        if (isActive == null || !isActive) {
            setLoading(false);
            showError(getString(R.string.error_inactive));
            auth.signOut();
            return;
        }

        if ("admin".equalsIgnoreCase(role)) {
            setLoading(false);
            Intent intent = new Intent(
                    this,
                    com.dcms.app.ui.admin.AdminDashboardActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        if ("client".equalsIgnoreCase(role)) {
            setLoading(false);
            Intent intent = new Intent(
                    this,
                    com.dcms.app.ui.client.ClientHomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        setLoading(false);
        Toast.makeText(
                this,
                getString(R.string.home_not_ready, capitalize(selectedRole)),
                Toast.LENGTH_LONG).show();
    }

    private String uidFor(DocumentSnapshot document) {
        String uid = document.getId();
        return uid;
    }

    private void verifyAdvocateStatus(
            String uid,
            Boolean userIsActive,
            String userStatus) {
        firestore.collection("advocates").document(uid).get()
                .addOnSuccessListener(advocateDocument -> {
                    String advocateStatus = advocateDocument.exists()
                            ? advocateDocument.getString("status")
                            : null;

                    boolean approved = Boolean.TRUE.equals(userIsActive)
                            && "approved".equalsIgnoreCase(userStatus)
                            && "approved".equalsIgnoreCase(advocateStatus);

                    setLoading(false);
                    if (approved) {
                        Intent intent = new Intent(
                                this,
                                com.dcms.app.ui.advocate.AdvocateDashboardActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                    } else {
                        Intent intent = new Intent(
                                this,
                                ApprovalPendingActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                    }
                })
                .addOnFailureListener(error -> {
                    setLoading(false);
                    auth.signOut();
                    showError(getString(R.string.error_profile));
                });
    }

    private void sendPasswordReset() {
        String email = inputEmail.getText() == null
                ? ""
                : inputEmail.getText().toString().trim();

        textLoginError.setVisibility(View.GONE);

        if (email.isEmpty()) {
            inputEmail.setError(getString(R.string.error_email_required));
            inputEmail.requestFocus();
            return;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.setError(getString(R.string.error_email_invalid));
            inputEmail.requestFocus();
            return;
        }

        inputEmail.setError(null);
        buttonForgotPassword.setEnabled(false);

        auth.sendPasswordResetEmail(email)
                .addOnSuccessListener(unused -> {
                    buttonForgotPassword.setEnabled(true);
                    Toast.makeText(
                            this,
                            getString(R.string.reset_email_sent),
                            Toast.LENGTH_LONG).show();
                })
                .addOnFailureListener(error -> {
                    buttonForgotPassword.setEnabled(true);
                    showError(getString(R.string.error_reset_email));
                });
    }

    private void setLoading(boolean loading) {
        buttonSignIn.setEnabled(!loading);
        buttonForgotPassword.setEnabled(!loading);
        loginProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        buttonSignIn.setText(loading ? "" : getString(R.string.sign_in));
        inputEmail.setEnabled(!loading);
        inputPassword.setEnabled(!loading);
    }

    private void showError(String message) {
        textLoginError.setText(message);
        textLoginError.setVisibility(View.VISIBLE);
    }

    private String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value.substring(0, 1).toUpperCase(Locale.ROOT)
                + value.substring(1).toLowerCase(Locale.ROOT);
    }
}
