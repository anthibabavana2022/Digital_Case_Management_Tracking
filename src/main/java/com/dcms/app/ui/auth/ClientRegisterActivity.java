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

import java.util.HashMap;
import java.util.Map;

public class ClientRegisterActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private TextInputEditText inputName;
    private TextInputEditText inputPhone;
    private TextInputEditText inputEmail;
    private TextInputEditText inputPassword;
    private TextInputEditText inputConfirmPassword;
    private TextView textRegisterError;
    private MaterialButton buttonRegister;
    private CircularProgressIndicator registerProgress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_client_register);

        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        MaterialToolbar toolbar = findViewById(R.id.registerToolbar);
        toolbar.setTitle("");
        toolbar.setNavigationOnClickListener(view -> {
            Log.d("NAV", "clicked client register back");
            finish();
        });

        inputName = findViewById(R.id.inputName);
        inputPhone = findViewById(R.id.inputPhone);
        inputEmail = findViewById(R.id.inputRegisterEmail);
        inputPassword = findViewById(R.id.inputRegisterPassword);
        inputConfirmPassword = findViewById(R.id.inputConfirmPassword);
        textRegisterError = findViewById(R.id.textRegisterError);
        buttonRegister = findViewById(R.id.buttonRegister);
        registerProgress = findViewById(R.id.registerProgress);

        buttonRegister.setOnClickListener(view -> {
            Log.d("NAV", "clicked client register");
            registerClient();
        });
        findViewById(R.id.buttonClientSignIn).setOnClickListener(view -> {
            Log.d("NAV", "clicked client sign in");
            openLogin();
        });
    }

    private void registerClient() {
        String name = text(inputName).trim();
        String phone = text(inputPhone).trim();
        String email = text(inputEmail).trim();
        String password = text(inputPassword);
        String confirmPassword = text(inputConfirmPassword);

        textRegisterError.setVisibility(View.GONE);
        boolean valid = true;

        if (name.isEmpty()) {
            inputName.setError(getString(R.string.error_name_required));
            valid = false;
        } else {
            inputName.setError(null);
        }

        if (phone.isEmpty()) {
            inputPhone.setError(getString(R.string.error_phone_required));
            valid = false;
        } else if (!phone.matches("^[+]?[0-9 ()-]{7,15}$")) {
            inputPhone.setError(getString(R.string.error_phone_invalid));
            valid = false;
        } else {
            inputPhone.setError(null);
        }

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

        if (!password.equals(confirmPassword)) {
            inputConfirmPassword.setError(getString(R.string.error_password_match));
            valid = false;
        } else {
            inputConfirmPassword.setError(null);
        }

        if (!valid) {
            return;
        }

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
                    createUserDocument(firebaseUser, name, email, phone);
                })
                .addOnFailureListener(error -> {
                    setLoading(false);
                    showError(getString(R.string.error_register));
                });
    }

    private void updateDisplayName(FirebaseUser firebaseUser, String name) {
        UserProfileChangeRequest profile = new UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build();
        firebaseUser.updateProfile(profile);
    }

    private void createUserDocument(
            FirebaseUser firebaseUser,
            String name,
            String email,
            String phone) {
        Timestamp now = Timestamp.now();
        Map<String, Object> user = new HashMap<>();
        user.put("uid", firebaseUser.getUid());
        user.put("name", name);
        user.put("email", email);
        user.put("phone", phone);
        user.put("role", "client");
        user.put("profileImageUrl", "");
        user.put("isActive", true);
        user.put("createdAt", now);
        user.put("updatedAt", now);

        firestore.collection("users")
                .document(firebaseUser.getUid())
                .set(user)
                .addOnSuccessListener(unused -> {
                    setLoading(false);
                    Toast.makeText(
                            this,
                            getString(R.string.register_success),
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

    private String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private void setLoading(boolean loading) {
        buttonRegister.setEnabled(!loading);
        registerProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        buttonRegister.setText(loading ? "" : getString(R.string.register));
        inputName.setEnabled(!loading);
        inputPhone.setEnabled(!loading);
        inputEmail.setEnabled(!loading);
        inputPassword.setEnabled(!loading);
        inputConfirmPassword.setEnabled(!loading);
    }

    private void showError(String message) {
        textRegisterError.setText(message);
        textRegisterError.setVisibility(View.VISIBLE);
    }

    private void openLogin() {
        android.content.Intent intent = new android.content.Intent(this, LoginActivity.class);
        intent.putExtra(ChooseRoleActivity.EXTRA_ROLE, "client");
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }
}
