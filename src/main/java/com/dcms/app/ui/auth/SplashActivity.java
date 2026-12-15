package com.dcms.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;

import com.dcms.app.R;
import com.dcms.app.ui.admin.AdminDashboardActivity;
import com.dcms.app.ui.advocate.AdvocateDashboardActivity;
import com.dcms.app.ui.client.ClientHomeActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class SplashActivity extends AppCompatActivity {
    private static final long SPLASH_DELAY_MS = 2000L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Log.d("NAV", "splash done");
            openNextScreen();
        }, SPLASH_DELAY_MS);
    }

    private void openNextScreen() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            openChooseRole();
            return;
        }

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    String role = document.exists()
                            ? document.getString("role")
                            : null;
                    if ("admin".equalsIgnoreCase(role)) {
                        openAndClear(AdminDashboardActivity.class);
                    } else if ("advocate".equalsIgnoreCase(role)) {
                        openAdvocate(document.getBoolean("isActive"),
                                document.getString("status"), user.getUid());
                    } else if ("client".equalsIgnoreCase(role)) {
                        openAndClear(ClientHomeActivity.class);
                    } else {
                        FirebaseAuth.getInstance().signOut();
                        openChooseRole();
                    }
                })
                .addOnFailureListener(error -> {
                    FirebaseAuth.getInstance().signOut();
                    openChooseRole();
                });
    }

    private void openAdvocate(Boolean isActive, String status, String uid) {
        FirebaseFirestore.getInstance()
                .collection("advocates")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {
                    String advocateStatus = document.exists()
                            ? document.getString("status")
                            : null;
                    boolean approved = Boolean.TRUE.equals(isActive)
                            && "approved".equalsIgnoreCase(status)
                            && "approved".equalsIgnoreCase(advocateStatus);
                    if (approved) {
                        openAndClear(AdvocateDashboardActivity.class);
                    } else {
                        openAndClear(ApprovalPendingActivity.class);
                    }
                })
                .addOnFailureListener(error -> openChooseRole());
    }

    private void openChooseRole() {
        openAndClear(ChooseRoleActivity.class);
    }

    private void openAndClear(Class<?> destination) {
        Intent intent = new Intent(this, destination);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
