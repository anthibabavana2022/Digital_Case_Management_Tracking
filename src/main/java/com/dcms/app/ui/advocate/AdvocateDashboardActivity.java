package com.dcms.app.ui.advocate;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.dcms.app.R;
import com.dcms.app.ui.advocate.fragments.AdvocateCasesFragment;
import com.dcms.app.ui.advocate.fragments.AdvocateClientsFragment;
import com.dcms.app.ui.advocate.fragments.AdvocateHearingsFragment;
import com.dcms.app.ui.advocate.fragments.AdvocateHomeFragment;
import com.dcms.app.ui.advocate.fragments.AdvocateProfileFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class AdvocateDashboardActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_advocate_dashboard);

        getSupportFragmentManager().beginTransaction()
                .replace(R.id.advocateFragmentContainer,
                        new AdvocateHomeFragment())
                .commit();

        BottomNavigationView navigation =
                findViewById(R.id.advocateBottomNavigation);
        navigation.setOnItemSelectedListener(item -> {
            Fragment selected;
            int id = item.getItemId();
            if (id == R.id.nav_advocate_cases) {
                selected = new AdvocateCasesFragment();
            } else if (id == R.id.nav_advocate_hearings) {
                selected = new AdvocateHearingsFragment();
            } else if (id == R.id.nav_advocate_documents) {
                selected = new AdvocateClientsFragment();
            } else if (id == R.id.nav_advocate_profile) {
                selected = new AdvocateProfileFragment();
            } else {
                selected = new AdvocateHomeFragment();
            }
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.advocateFragmentContainer, selected)
                    .commit();
            return true;
        });
    }
}
