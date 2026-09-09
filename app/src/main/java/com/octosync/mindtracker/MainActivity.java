package com.octosync.mindtracker;

import android.Manifest;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager.widget.ViewPager;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.github.mikephil.charting.BuildConfig;
import com.octosync.mindtracker.data.AppDatabase;
import com.octosync.mindtracker.data.MoodEntity;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {

    private SharedPreferences sharedPreferences;
    private ActivityResultLauncher<Intent> exportDocumentLauncher;

    // ViewPager related
    public ViewPager viewPager;
    private MainPagerAdapter pagerAdapter;

    private LinearLayout tabToday, tabStats, tabHistory;
    private ImageView iconToday, iconStats, iconHistory;
    private TextView textToday, textStats, textHistory;
    private View dotToday, dotStats, dotHistory;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Enable edge-to-edge
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        setContentView(R.layout.activity_main);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

        // Apply system bar insets to root layout
        View root = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    systemBars.bottom
            );
            return insets;
        });

        sharedPreferences = getSharedPreferences("MoodPrefs", MODE_PRIVATE);

        exportDocumentLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri uri = result.getData().getData();
                        if (uri != null) {
                            writeCsvToUri(uri);
                        }
                    }
                }
        );

        initViews();
        setupViewPager();
        scheduleDailyNotification();
    }

    @Override
    protected void onStart() {
        super.onStart();
        checkAndPromptBiometric();
    }

    private void initViews() {
        ImageButton btnTopSettings = findViewById(R.id.btnTopSettings);
        if (btnTopSettings != null) {
            btnTopSettings.setOnClickListener(v -> showTimePickerDialog());
        }

        tabToday = findViewById(R.id.tabToday);
        tabStats = findViewById(R.id.tabStats);
        tabHistory = findViewById(R.id.tabHistory);

        iconToday = findViewById(R.id.iconToday);
        iconStats = findViewById(R.id.iconStats);
        iconHistory = findViewById(R.id.iconHistory);

        textToday = findViewById(R.id.textToday);
        textStats = findViewById(R.id.textStats);
        textHistory = findViewById(R.id.textHistory);

        dotToday = findViewById(R.id.dotToday);
        dotStats = findViewById(R.id.dotStats);
        dotHistory = findViewById(R.id.dotHistory);

        if (tabToday != null) {
            tabToday.setOnClickListener(v -> viewPager.setCurrentItem(0));
            tabStats.setOnClickListener(v -> viewPager.setCurrentItem(1));
            tabHistory.setOnClickListener(v -> viewPager.setCurrentItem(2));
        }
    }

    private void setupViewPager() {
        viewPager = findViewById(R.id.viewPager);

        pagerAdapter = new MainPagerAdapter(getSupportFragmentManager(),
                MainPagerAdapter.BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT);
        viewPager.setAdapter(pagerAdapter);

        viewPager.addOnPageChangeListener(new ViewPager.OnPageChangeListener() {
            @Override
            public void onPageScrolled(int position, float positionOffset, int positionOffsetPixels) {}

            @Override
            public void onPageSelected(int position) {
                updateBottomTabs(position);
            }

            @Override
            public void onPageScrollStateChanged(int state) {}
        });

        updateBottomTabs(0);
    }

    private void updateBottomTabs(int position) {
        if (iconToday == null) return;
        int activeColor = ContextCompat.getColor(this, R.color.app_sage);
        int inactiveColor = ContextCompat.getColor(this, R.color.on_surface_variant);

        iconToday.setColorFilter(position == 0 ? activeColor : inactiveColor);
        textToday.setTextColor(position == 0 ? activeColor : inactiveColor);
        textToday.setTypeface(null, position == 0 ? Typeface.BOLD : Typeface.NORMAL);
        dotToday.setBackgroundColor(position == 0 ? activeColor : Color.TRANSPARENT);

        iconStats.setColorFilter(position == 1 ? activeColor : inactiveColor);
        textStats.setTextColor(position == 1 ? activeColor : inactiveColor);
        textStats.setTypeface(null, position == 1 ? Typeface.BOLD : Typeface.NORMAL);
        dotStats.setBackgroundColor(position == 1 ? activeColor : Color.TRANSPARENT);

        iconHistory.setColorFilter(position == 2 ? activeColor : inactiveColor);
        textHistory.setTextColor(position == 2 ? activeColor : inactiveColor);
        textHistory.setTypeface(null, position == 2 ? Typeface.BOLD : Typeface.NORMAL);
        dotHistory.setBackgroundColor(position == 2 ? activeColor : Color.TRANSPARENT);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_settings) {
            showTimePickerDialog();
            return true;
        } else if (id == R.id.action_app_lock) {
            toggleAppLockSetting();
            return true;
        } else if (id == R.id.action_export) {
            showExportOptions();
            return true;
        } else if (id == R.id.action_about) {
            String appName = getString(R.string.app_name);
            String version = BuildConfig.VERSION_NAME;
            Toast.makeText(this, appName + " v" + version, Toast.LENGTH_SHORT).show();
            openWebsite("https://octosyncsoftware.com/");
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    /**
     * Open a website in the browser
     *
     * @param url The URL to open
     */
    private void openWebsite(String url) {
        try {
            // Create a Custom Tabs intent
            CustomTabsIntent.Builder builder = new CustomTabsIntent.Builder();

            // Customize the tab (optional)
            builder.setToolbarColor(ContextCompat.getColor(this, R.color.brand_primary));
            builder.setShowTitle(true);

            CustomTabsIntent customTabsIntent = builder.build();
            customTabsIntent.launchUrl(this, Uri.parse(url));

        } catch (Exception e) {
            // Fallback to regular browser if Custom Tabs fails
            try {
                Intent websiteIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                startActivity(websiteIntent);
            } catch (Exception ex) {
                Toast.makeText(this, "Could not open website", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void showTimePickerDialog() {
        int hour = sharedPreferences.getInt("notification_hour", 20);
        int minute = sharedPreferences.getInt("notification_minute", 0);

        TimePickerDialog timePickerDialog = new TimePickerDialog(this,
                (view, hourOfDay, minuteOfHour) -> {
                    sharedPreferences.edit()
                            .putInt("notification_hour", hourOfDay)
                            .putInt("notification_minute", minuteOfHour)
                            .apply();
                    
                    scheduleDailyNotification();
                    Toast.makeText(this, "Reminder set for " + 
                            String.format(Locale.getDefault(), "%02d:%02d", hourOfDay, minuteOfHour),
                            Toast.LENGTH_SHORT).show();
                }, hour, minute, false);
        timePickerDialog.show();
    }

    private void scheduleDailyNotification() {
        Calendar calendar = Calendar.getInstance();
        long nowMillis = calendar.getTimeInMillis();

        // Get saved time or default to 8:00 PM
        int hour = sharedPreferences.getInt("notification_hour", 20);
        int minute = sharedPreferences.getInt("notification_minute", 0);

        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        // If it's already past the target time today, schedule for tomorrow
        if (calendar.getTimeInMillis() <= nowMillis) {
            calendar.add(Calendar.DAY_OF_MONTH, 1);
        }

        long initialDelay = calendar.getTimeInMillis() - nowMillis;

        // Create a periodic work request for every 24 hours
        PeriodicWorkRequest periodicWorkRequest = new PeriodicWorkRequest.Builder(
                MoodReminderWorker.class,
                24, TimeUnit.HOURS)
                .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
                .addTag("daily_mood_tag")
                .build();

        // Use REPLACE to ensure that if the user changes the time, the schedule is updated
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "DailyMoodReminder",
                ExistingPeriodicWorkPolicy.REPLACE,
                periodicWorkRequest
        );
    }

    private void toggleAppLockSetting() {
        boolean isCurrentlyEnabled = sharedPreferences.getBoolean("app_lock_enabled", false);
        new AlertDialog.Builder(this)
                .setTitle("App Lock Privacy")
                .setMessage(isCurrentlyEnabled ? "App Lock is currently ENABLED. Do you want to disable it?" : "Do you want to enable Biometric / Device Passcode Lock for MindTracker?")
                .setPositiveButton(isCurrentlyEnabled ? "Disable" : "Enable", (dialog, which) -> {
                    boolean newState = !isCurrentlyEnabled;
                    sharedPreferences.edit().putBoolean("app_lock_enabled", newState).apply();
                    Toast.makeText(this, newState ? "App Lock Enabled!" : "App Lock Disabled!", Toast.LENGTH_SHORT).show();
                    if (newState) {
                        checkAndPromptBiometric();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void checkAndPromptBiometric() {
        boolean isLockEnabled = sharedPreferences.getBoolean("app_lock_enabled", false);
        if (!isLockEnabled) return;

        BiometricManager biometricManager = BiometricManager.from(this);
        int authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
        int canAuthenticate = biometricManager.canAuthenticate(authenticators);

        if (canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS) {
            Executor executor = ContextCompat.getMainExecutor(this);
            BiometricPrompt biometricPrompt = new BiometricPrompt(this, executor,
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                            super.onAuthenticationError(errorCode, errString);
                            Toast.makeText(MainActivity.this, "Authentication required to access MindTracker", Toast.LENGTH_SHORT).show();
                            finish();
                        }

                        @Override
                        public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                            super.onAuthenticationSucceeded(result);
                        }

                        @Override
                        public void onAuthenticationFailed() {
                            super.onAuthenticationFailed();
                        }
                    });

            BiometricPrompt.PromptInfo promptInfo = new BiometricPrompt.PromptInfo.Builder()
                    .setTitle("MindTracker Lock")
                    .setSubtitle("Authenticate to access your private mood journal")
                    .setAllowedAuthenticators(authenticators)
                    .build();

            biometricPrompt.authenticate(promptInfo);
        }
    }

    private void showExportOptions() {
        String[] options = {"Save as CSV File", "Share Text Summary"};
        new AlertDialog.Builder(this)
                .setTitle("Export Mood Summary")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        launchSaveCsvPicker();
                    } else {
                        shareTextSummary();
                    }
                })
                .show();
    }

    private void launchSaveCsvPicker() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_TITLE, "mind_tracker_summary.csv");
        exportDocumentLauncher.launch(intent);
    }

    private void writeCsvToUri(Uri uri) {
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os != null) {
                String csvContent = generateCsvString();
                os.write(csvContent.getBytes());
                Toast.makeText(this, "Summary exported successfully!", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private String generateCsvString() {
        StringBuilder sb = new StringBuilder();
        sb.append("\"Date\",\"Mood\",\"Activities/Tags\",\"Notes\"\n");

        List<MoodEntity> entries = AppDatabase.getDatabase(this).moodDao().getAllEntriesSync();

        for (MoodEntity entry : entries) {
            sb.append("\"").append(entry.getDateKey().replace("_", "-")).append("\",");
            sb.append("\"").append(entry.getMood()).append("\",");
            sb.append("\"").append(entry.getTags().replace("\"", "\"\"")).append("\",");
            sb.append("\"").append(entry.getNote().replace("\"", "\"\"")).append("\"\n");
        }

        return sb.toString();
    }

    private void shareTextSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("📊 MindTracker Mood Summary\n");
        sb.append("Generated: ").append(new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date())).append("\n");
        sb.append("---------------------------------\n\n");

        List<MoodEntity> entries = AppDatabase.getDatabase(this).moodDao().getAllEntriesSync();

        if (entries.isEmpty()) {
            sb.append("No mood entries recorded yet.");
        } else {
            SimpleDateFormat storageFormat = new SimpleDateFormat("yyyy_MM_dd", Locale.getDefault());
            SimpleDateFormat displayFormat = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());

            for (MoodEntity entry : entries) {
                String displayDate = entry.getDateKey();
                try {
                    Date parsedDate = storageFormat.parse(entry.getDateKey());
                    if (parsedDate != null) {
                        displayDate = displayFormat.format(parsedDate);
                    }
                } catch (Exception ignored) {}

                sb.append("• ").append(displayDate).append(": ").append(entry.getMood()).append("\n");
                if (!entry.getTags().isEmpty()) {
                    sb.append("   Tags: ").append(entry.getTags()).append("\n");
                }
                if (!entry.getNote().isEmpty()) {
                    sb.append("   Note: “").append(entry.getNote()).append("”\n");
                }
                sb.append("\n");
            }
        }

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "MindTracker Mood Summary");
        shareIntent.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(shareIntent, "Share Mood Summary"));
    }
}
