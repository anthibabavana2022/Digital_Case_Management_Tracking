package com.dcms.app.ui.client;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.dcms.app.R;
import com.dcms.app.ui.client.fragments.MyCasesFragment;
import com.dcms.app.ui.client.fragments.ClientDocumentsFragment;
import com.dcms.app.ui.client.fragments.ClientHearingsFragment;
import com.dcms.app.ui.client.fragments.ClientHomeFragment;
import com.dcms.app.ui.client.fragments.ClientProfileFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class ClientHomeActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_client_home);

        getSupportFragmentManager().beginTransaction()
                .replace(R.id.clientFragmentContainer, new ClientHomeFragment())
                .commit();

        BottomNavigationView navigation =
                findViewById(R.id.clientBottomNavigation);
        navigation.setOnItemSelectedListener(item -> {
            Fragment selected;
            int id = item.getItemId();
            if (id == R.id.nav_client_cases) {
                selected = new MyCasesFragment();
            } else if (id == R.id.nav_client_hearings) {
                selected = new ClientHearingsFragment();
            } else if (id == R.id.nav_client_documents) {
                selected = new ClientDocumentsFragment();
            } else if (id == R.id.nav_client_profile) {
                selected = new ClientProfileFragment();
            } else {
                selected = new ClientHomeFragment();
            }
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.clientFragmentContainer, selected)
                    .commit();
            return true;
        });
    }
}
