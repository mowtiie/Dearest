package com.mowtiie.dearest.ui.activities;

import android.os.Bundle;
import android.util.Log;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.databinding.ActivityLicenseBinding;
import com.mowtiie.dearest.ui.InsetsUtil;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class LicenseActivity extends DearestActivity {

    private static final String TAG = "LicenseActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityLicenseBinding binding = ActivityLicenseBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.licenseToolbar.setNavigationOnClickListener(v -> finish());
        InsetsUtil.applyToolbarAndBottom(binding.licenseRoot, binding.licenseAppBar);
        InsetsUtil.limitContentWidth(binding.licenseScroll);
        binding.licenseText.setText(readLicense());
    }

    private String readLicense() {
        try (InputStream is = getAssets().open("license.txt");
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder text = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) text.append(line).append('\n');
            return text.toString();
        } catch (IOException e) {
            Log.e(TAG, "Failed to read license.txt from assets", e);
            return getString(R.string.license_read_error);
        }
    }
}
