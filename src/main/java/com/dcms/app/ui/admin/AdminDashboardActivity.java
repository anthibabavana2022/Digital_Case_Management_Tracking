package com.dcms.app.ui.admin;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.dcms.app.R;
import com.dcms.app.ui.admin.fragments.AdminApprovalsFragment;
import com.dcms.app.ui.admin.fragments.AdminCasesFragment;
import com.dcms.app.ui.admin.fragments.AdminProfileFragment;
import com.dcms.app.ui.admin.fragments.AdminReportsFragment;
import com.dcms.app.ui.admin.fragments.AdminUsersFragment;
import com.dcms.app.ui.admin.fragments.DashboardFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class AdminDashboardActivity extends AppCompatActivity {
    private Fragment dashboardFragment;
    private Fragment approvalsFragment;
    private Fragment casesFragment;
    private Fragment usersFragment;
    private Fragment settingsFragment;
    private Fragment reportsFragment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        dashboardFragment = new DashboardFragment();
        approvalsFragment = new AdminApprovalsFragment();
        casesFragment = new AdminCasesFragment();
        usersFragment = new AdminUsersFragment();
        settingsFragment = new AdminProfileFragment();
        reportsFragment = new AdminReportsFragment();

        getSupportFragmentManager().beginTransaction()
                .replace(R.id.adminFragmentContainer, dashboardFragment)
                .commit();

        BottomNavigationView navigation =
                findViewById(R.id.adminBottomNavigation);
        navigation.setOnItemSelectedListener(item -> {
            Fragment selected = dashboardFragment;
            int itemId = item.getItemId();
            if (itemId == R.id.nav_admin_approvals) {
                selected = approvalsFragment;
            } else if (itemId == R.id.nav_admin_cases) {
                selected = casesFragment;
            } else if (itemId == R.id.nav_admin_users) {
                selected = usersFragment;
            } else if (itemId == R.id.nav_admin_profile) {
                selected = settingsFragment;
            }

            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.adminFragmentContainer, selected)
                    .commit();
            return true;
        });
    }
}
