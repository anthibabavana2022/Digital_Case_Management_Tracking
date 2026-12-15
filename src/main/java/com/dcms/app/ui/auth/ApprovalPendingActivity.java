package com.dcms.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.dcms.app.R;
import com.dcms.app.ui.advocate.AdvocateDashboardActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class ApprovalPendingActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private CircularProgressIndicator progress;
    private TextView textMessage;
    private TextView textError;
    private MaterialButton buttonCheckStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_approval_pending);

        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        MaterialToolbar toolbar = findViewById(R.id.approvalToolbar);
        toolbar.setTitle("");
        toolbar.setNavigationOnClickListener(view -> logoutAndExit());

        textMessage = findViewById(R.id.textApprovalMessage);
        textError = findViewById(R.id.textApprovalError);
        progress = findViewById(R.id.approvalProgress);
        buttonCheckStatus = findViewById(R.id.buttonCheckStatus);

        buttonCheckStatus.setOnClickListener(view -> checkApprovalStatus());
        findViewById(R.id.buttonApprovalLogout).setOnClickListener(view -> logoutAndExit());
    }

    @Override
    public void onBackPressed() {
        logoutAndExit();
    }

    private void checkApprovalStatus() {
        if (auth.getCurrentUser() == null) {
            textError.setText(getString(R.string.error_profile));
            textError.setVisibility(View.VISIBLE);
            return;
        }

        setLoading(true);
        textError.setVisibility(View.GONE);
        String uid = auth.getCurrentUser().getUid();

        firestore.collection("users").document(uid).get()
                .addOnSuccessListener(userDocument -> {
                    if (!userDocument.exists()
                            || !"advocate".equalsIgnoreCase(userDocument.getString("role"))) {
                        setLoading(false);
                        textError.setText(getString(R.string.error_profile));
                        textError.setVisibility(View.VISIBLE);
                        auth.signOut();
                        return;
                    }

                    Boolean isActive = userDocument.getBoolean("isActive");
                    String userStatus = userDocument.getString("status");
                    firestore.collection("advocates").document(uid).get()
                            .addOnSuccessListener(advocateDocument -> {
                                setLoading(false);
                                String advocateStatus = advocateDocument.exists()
                                        ? advocateDocument.getString("status")
                                        : null;

                                boolean approved = Boolean.TRUE.equals(isActive)
                                        && "approved".equalsIgnoreCase(userStatus)
                                        && "approved".equalsIgnoreCase(advocateStatus);

                                if (approved) {
                                    Intent intent = new Intent(
                                            this,
                                            AdvocateDashboardActivity.class);
                                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                    startActivity(intent);
                                    finish();
                                } else if ("rejected".equalsIgnoreCase(userStatus)
                                        || "rejected".equalsIgnoreCase(advocateStatus)) {
                                    textMessage.setText(getString(R.string.approval_rejected));
                                } else {
                                    textMessage.setText(getString(R.string.approval_still_pending));
                                }
                            })
                            .addOnFailureListener(error -> showLoadError());
                })
                .addOnFailureListener(error -> showLoadError());
    }

    private void showLoadError() {
        setLoading(false);
        textError.setText(getString(R.string.error_profile));
        textError.setVisibility(View.VISIBLE);
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        buttonCheckStatus.setEnabled(!loading);
    }

    private void logoutAndExit() {
        auth.signOut();
        Intent intent = new Intent(this, ChooseRoleActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
