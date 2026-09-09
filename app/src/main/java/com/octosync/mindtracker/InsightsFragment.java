package com.octosync.mindtracker;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.octosync.mindtracker.data.MoodEntity;
import com.octosync.mindtracker.viewmodel.MoodViewModel;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class InsightsFragment extends Fragment {

    private TextView tvStreak, tvTotalEntries, tvMostCommon, tvCorrelationInsight;
    private RecyclerView recyclerView;
    private MoodHistoryAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_insights, container, false);

        MoodViewModel moodViewModel = new ViewModelProvider(this).get(MoodViewModel.class);

        tvStreak = view.findViewById(R.id.tvStreak);
        tvTotalEntries = view.findViewById(R.id.tvTotalEntries);
        tvMostCommon = view.findViewById(R.id.tvMostCommon);
        tvCorrelationInsight = view.findViewById(R.id.tvCorrelationInsight);
        recyclerView = view.findViewById(R.id.recyclerView);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new MoodHistoryAdapter();
        recyclerView.setAdapter(adapter);

        moodViewModel.getAllEntries().observe(getViewLifecycleOwner(), entries -> {
            if (entries != null) {
                loadInsights(entries);
                loadHistory(entries);
            }
        });

        return view;
    }

    private void loadInsights(List<MoodEntity> entries) {
        int total = entries.size();
        int streak = calculateStreak(entries);
        String mostCommon = findMostCommonMood(entries);

        tvTotalEntries.setText(String.valueOf(total));
        tvStreak.setText(streak + " days");
        tvMostCommon.setText(mostCommon);

        // Compute correlation insights (Tag vs Happy mood)
        Map<String, Integer> tagHappyCounts = new HashMap<>();
        for (MoodEntity entry : entries) {
            if ("Happy".equals(entry.getMood()) && entry.getTags() != null && !entry.getTags().isEmpty()) {
                String[] tags = entry.getTags().split(",");
                for (String tag : tags) {
                    String trimmed = tag.trim();
                    if (!trimmed.isEmpty()) {
                        tagHappyCounts.put(trimmed, tagHappyCounts.getOrDefault(trimmed, 0) + 1);
                    }
                }
            }
        }

        String bestTag = "";
        int bestCount = 0;
        for (Map.Entry<String, Integer> entry : tagHappyCounts.entrySet()) {
            if (entry.getValue() > bestCount) {
                bestCount = entry.getValue();
                bestTag = entry.getKey();
            }
        }

        if (!bestTag.isEmpty() && tvCorrelationInsight != null) {
            tvCorrelationInsight.setText("✨ Wellness Insight: You feel happiest on days tagged with " + bestTag + " (" + bestCount + " times).");
        } else if (tvCorrelationInsight != null) {
            tvCorrelationInsight.setText("✨ Tip: Add activity tags when logging your mood to unlock personalized correlation insights.");
        }
    }

    private int calculateStreak(List<MoodEntity> entries) {
        if (entries.isEmpty()) return 0;

        Map<String, Boolean> recordedDates = new HashMap<>();
        for (MoodEntity entry : entries) {
            recordedDates.put(entry.getDateKey(), true);
        }

        int streak = 0;
        Calendar calendar = Calendar.getInstance();
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy_MM_dd", Locale.getDefault());

        while (true) {
            String dateKey = dateFormat.format(calendar.getTime());
            if (recordedDates.containsKey(dateKey)) {
                streak++;
                calendar.add(Calendar.DAY_OF_YEAR, -1);
            } else {
                break;
            }
        }
        return streak;
    }

    private String findMostCommonMood(List<MoodEntity> entries) {
        if (entries.isEmpty()) return "No data";

        Map<String, Integer> counts = new HashMap<>();
        for (MoodEntity entry : entries) {
            counts.put(entry.getMood(), counts.getOrDefault(entry.getMood(), 0) + 1);
        }

        String mostCommon = "No data";
        int max = 0;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > max) {
                max = entry.getValue();
                mostCommon = entry.getKey();
            }
        }
        return mostCommon;
    }

    private void loadHistory(List<MoodEntity> entries) {
        List<MoodEntryItem> items = new ArrayList<>();
        SimpleDateFormat displayFormat = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
        SimpleDateFormat storageFormat = new SimpleDateFormat("yyyy_MM_dd", Locale.getDefault());

        for (MoodEntity entity : entries) {
            try {
                Date date = storageFormat.parse(entity.getDateKey());
                String displayDate = date != null ? displayFormat.format(date) : entity.getDateKey();
                items.add(new MoodEntryItem(displayDate, entity.getMood(), entity.getNote(), entity.getTags(), entity.getDateKey()));
            } catch (Exception e) {
                items.add(new MoodEntryItem(entity.getDateKey(), entity.getMood(), entity.getNote(), entity.getTags(), entity.getDateKey()));
            }
        }

        adapter.setEntries(items);
    }

    private static class MoodEntryItem {
        String date;
        String mood;
        String note;
        String tags;
        String rawDate;

        MoodEntryItem(String date, String mood, String note, String tags, String rawDate) {
            this.date = date;
            this.mood = mood;
            this.note = note;
            this.tags = tags;
            this.rawDate = rawDate;
        }
    }

    private class MoodHistoryAdapter extends RecyclerView.Adapter<MoodHistoryAdapter.ViewHolder> {

        private List<MoodEntryItem> entries = new ArrayList<>();

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_mood_history, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            MoodEntryItem entry = entries.get(position);
            holder.tvDate.setText(entry.date);
            holder.tvMood.setText(entry.mood);

            if (entry.tags != null && !entry.tags.isEmpty()) {
                holder.tvTags.setText(entry.tags);
                holder.tvTags.setVisibility(View.VISIBLE);
            } else {
                holder.tvTags.setVisibility(View.GONE);
            }

            if (entry.note != null && !entry.note.isEmpty()) {
                holder.tvNote.setText("“" + entry.note + "”");
                holder.tvNote.setVisibility(View.VISIBLE);
            } else {
                holder.tvNote.setVisibility(View.GONE);
            }

            holder.viewColor.setBackgroundColor(getMoodColor(entry.mood));
        }

        @Override
        public int getItemCount() {
            return entries.size();
        }

        void setEntries(List<MoodEntryItem> entries) {
            this.entries = entries;
            notifyDataSetChanged();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvDate, tvMood, tvTags, tvNote;
            View viewColor;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvDate = itemView.findViewById(R.id.tvDate);
                tvMood = itemView.findViewById(R.id.tvMood);
                tvTags = itemView.findViewById(R.id.tvTags);
                tvNote = itemView.findViewById(R.id.tvNote);
                viewColor = itemView.findViewById(R.id.viewColor);
            }
        }

        private int getMoodColor(String mood) {
            switch (mood) {
                case "Happy":
                    return Color.parseColor("#2D6A4F");
                case "Neutral":
                    return Color.parseColor("#B45309");
                case "Sad":
                    return Color.parseColor("#0284C7");
                case "Angry":
                    return Color.parseColor("#DC2626");
                case "Tired":
                    return Color.parseColor("#7C3AED");
                default:
                    return Color.GRAY;
            }
        }
    }
}
