package com.octosync.mindtracker;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;
import com.octosync.mindtracker.data.MoodEntity;
import com.octosync.mindtracker.viewmodel.MoodViewModel;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

public class MoodFragment extends Fragment {

    private TextView tvDate, tvTodayMood, tvQuote, tvIntensityValue;
    private MoodButton btnHappy, btnNeutral, btnSad, btnAngry, btnTired;
    private MaterialButton btnUpdateMood, btnStats;
    private MoodButton selectedMoodButton;
    private ChipGroup chipGroupActivities;
    private TextInputEditText etMoodNote;
    private Slider sliderIntensity;
    private MoodViewModel moodViewModel;
    private String todayDate;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_mood, container, false);

        todayDate = getTodayDate();
        moodViewModel = new ViewModelProvider(this).get(MoodViewModel.class);

        initViews(view);
        displayDate();
        tvQuote.setText(randomQuote());

        // Observe today's entries from Room
        moodViewModel.getEntriesForDate(todayDate).observe(getViewLifecycleOwner(), entries -> {
            if (entries != null && !entries.isEmpty()) {
                MoodEntity latest = entries.get(0);
                showSavedMood(latest.getMood(), latest.getNote(), latest.getIntensity());
            } else {
                enableMoodSelection();
                btnUpdateMood.setVisibility(View.GONE);
                tvTodayMood.setVisibility(View.GONE);
            }
        });

        return view;
    }

    private void initViews(View view) {
        tvDate = view.findViewById(R.id.tvDate);
        tvTodayMood = view.findViewById(R.id.tvTodayMood);
        tvQuote = view.findViewById(R.id.tvQuote);
        tvIntensityValue = view.findViewById(R.id.tvIntensityValue);
        sliderIntensity = view.findViewById(R.id.sliderIntensity);

        btnHappy = view.findViewById(R.id.btnHappy);
        btnNeutral = view.findViewById(R.id.btnNeutral);
        btnSad = view.findViewById(R.id.btnSad);
        btnAngry = view.findViewById(R.id.btnAngry);
        btnTired = view.findViewById(R.id.btnTired);

        chipGroupActivities = view.findViewById(R.id.chipGroupActivities);
        etMoodNote = view.findViewById(R.id.etMoodNote);

        btnUpdateMood = view.findViewById(R.id.btnUpdateMood);
        btnStats = view.findViewById(R.id.btnStats);

        sliderIntensity.addOnChangeListener((slider, value, fromUser) -> {
            if (tvIntensityValue != null) {
                tvIntensityValue.setText("Level " + (int) value + " / 10");
            }
        });

        btnHappy.setOnClickListener(v -> selectMood(btnHappy));
        btnNeutral.setOnClickListener(v -> selectMood(btnNeutral));
        btnSad.setOnClickListener(v -> selectMood(btnSad));
        btnAngry.setOnClickListener(v -> selectMood(btnAngry));
        btnTired.setOnClickListener(v -> selectMood(btnTired));

        btnUpdateMood.setOnClickListener(v -> enableMoodSelection());

        btnStats.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).viewPager.setCurrentItem(1);
            }
        });
    }

    private void selectMood(MoodButton button) {
        if (selectedMoodButton != null) {
            selectedMoodButton.setSelected(false);
        }
        button.setSelected(true);
        selectedMoodButton = button;

        saveMood(button.getMoodType());
    }

    private void displayDate() {
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault());
        tvDate.setText(sdf.format(new Date()));
    }

    private void saveMood(String mood) {
        String note = etMoodNote != null && etMoodNote.getText() != null ? etMoodNote.getText().toString().trim() : "";
        int intensity = sliderIntensity != null ? (int) sliderIntensity.getValue() : 5;
        
        StringBuilder tagsBuilder = new StringBuilder();
        if (chipGroupActivities != null && getView() != null) {
            for (int id : chipGroupActivities.getCheckedChipIds()) {
                Chip chip = getView().findViewById(id);
                if (chip != null) {
                    if (tagsBuilder.length() > 0) tagsBuilder.append(", ");
                    tagsBuilder.append(chip.getText());
                }
            }
        }
        String tags = tagsBuilder.toString();

        MoodEntity entry = new MoodEntity(System.currentTimeMillis(), todayDate, mood, intensity, tags, note);
        moodViewModel.insert(entry);

        String message = getMoodMessage(mood);
        Toast.makeText(getContext(), "Mood saved! " + message, Toast.LENGTH_SHORT).show();

        updateWidget();
        showSavedMood(mood, note, intensity);
    }

    private void updateWidget() {
        if (getContext() != null) {
            Intent intent = new Intent(getContext(), MoodWidget.class);
            intent.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            int[] ids = AppWidgetManager.getInstance(getContext())
                    .getAppWidgetIds(new ComponentName(getContext(), MoodWidget.class));
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
            getContext().sendBroadcast(intent);
        }
    }

    private String getMoodMessage(String mood) {
        switch (mood) {
            case "Happy":
                return "Keep smiling! 😊";
            case "Neutral":
                return "Stay balanced! ⚖️";
            case "Sad":
                return "Tomorrow will be better 🦾";
            case "Angry":
                return "Take a deep breath 🧘";
            case "Tired":
                return "Rest well! 😴";
            default:
                return "";
        }
    }

    private String randomQuote() {
        String[] quotes = {
                "“Every day is a fresh start.”",
                "“Happiness is good for health.”",
                "“Small steps still move you forward.”",
                "“Your mood does not define your worth.”",
                "“Progress, not perfection.”"
        };
        int randomIndex = new Random().nextInt(quotes.length);
        return quotes[randomIndex];
    }

    private void showSavedMood(String mood, String note, int intensity) {
        tvTodayMood.setText("Today's Mood: " + mood + " (Level " + intensity + "/10)");
        tvTodayMood.setVisibility(View.VISIBLE);

        if (etMoodNote != null && !note.isEmpty()) {
            etMoodNote.setText(note);
        }
        if (sliderIntensity != null) {
            sliderIntensity.setValue(intensity);
            sliderIntensity.setEnabled(false);
        }

        btnHappy.setEnabled(false);
        btnNeutral.setEnabled(false);
        btnSad.setEnabled(false);
        btnAngry.setEnabled(false);
        btnTired.setEnabled(false);
        if (etMoodNote != null) etMoodNote.setEnabled(false);
        if (chipGroupActivities != null) chipGroupActivities.setEnabled(false);

        btnUpdateMood.setVisibility(View.VISIBLE);
    }

    private void enableMoodSelection() {
        tvTodayMood.setVisibility(View.GONE);

        btnHappy.setEnabled(true);
        btnNeutral.setEnabled(true);
        btnSad.setEnabled(true);
        btnAngry.setEnabled(true);
        btnTired.setEnabled(true);
        if (etMoodNote != null) etMoodNote.setEnabled(true);
        if (chipGroupActivities != null) chipGroupActivities.setEnabled(true);
        if (sliderIntensity != null) sliderIntensity.setEnabled(true);

        if (selectedMoodButton != null) {
            selectedMoodButton.setSelected(false);
            selectedMoodButton = null;
        }

        btnUpdateMood.setVisibility(View.GONE);
    }

    private String getTodayDate() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy_MM_dd", Locale.getDefault());
        return sdf.format(new Date());
    }
}
