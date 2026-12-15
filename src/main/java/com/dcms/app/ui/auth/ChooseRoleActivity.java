package com.dcms.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;

import com.dcms.app.R;
import com.google.android.material.card.MaterialCardView;

public class ChooseRoleActivity extends AppCompatActivity {
    public static final String EXTRA_ROLE = "selected_role";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_choose_role);

        openLogin(findViewById(R.id.cardClient), "client");
        openLogin(findViewById(R.id.cardAdvocate), "advocate");
        openLogin(findViewById(R.id.cardAdmin), "admin");
    }

    private void openLogin(MaterialCardView card, String role) {
        card.setOnClickListener(view -> {
            Log.d("NAV", "clicked role");
            Intent intent = new Intent(this, LoginActivity.class);
            intent.putExtra(EXTRA_ROLE, role);
            startActivity(intent);
        });
    }
}
