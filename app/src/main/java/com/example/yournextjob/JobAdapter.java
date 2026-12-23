package com.example.yournextjob;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class JobAdapter extends RecyclerView.Adapter<JobAdapter.JobViewHolder> {

    public interface OnJobApplyClickListener {
        void onApplyClick(JobPost job);
    }

    private static final List<String> WEEK_DAYS =
            Arrays.asList("sun", "mon", "tue", "wed", "thu", "fri", "sat");
    private static final Pattern DAY_RANGE = Pattern.compile(
            "(sun|mon|tue|wed|thu|fri|sat)[a-z]*\\s*(?:-|\u2013|to)\\s*(sun|mon|tue|wed|thu|fri|sat)");

    private final List<JobPost> allJobs;
    private final List<JobPost> displayedJobs;
    private final OnJobApplyClickListener applyClickListener;

    private boolean isFilterActive = false;
    private List<String> filterDays = new ArrayList<>();
    private List<String> filterShifts = new ArrayList<>();

    public JobAdapter(List<JobPost> initialJobs, OnJobApplyClickListener applyClickListener) {
        this.allJobs = new ArrayList<>(initialJobs);
        this.displayedJobs = new ArrayList<>(initialJobs);
        this.applyClickListener = applyClickListener;
    }

    public void setJobs(List<JobPost> newJobs) {
        allJobs.clear();
        allJobs.addAll(newJobs);
        applyCurrentFilter();
    }

    public void filterByAvailability(List<String> availableDays, List<String> availableShifts) {
        this.isFilterActive = true;
        this.filterDays = availableDays != null ? new ArrayList<>(availableDays) : new ArrayList<>();
        this.filterShifts = availableShifts != null ? new ArrayList<>(availableShifts) : new ArrayList<>();
        applyCurrentFilter();
    }

    public void showAll() {
        this.isFilterActive = false;
        displayedJobs.clear();
        displayedJobs.addAll(allJobs);
        notifyDataSetChanged();
    }

    private void applyCurrentFilter() {
        displayedJobs.clear();
        if (!isFilterActive || (filterDays.isEmpty() && filterShifts.isEmpty())) {
            displayedJobs.addAll(allJobs);
        } else {
            for (JobPost job : allJobs) {
                if (matchesAvailability(job)) {
                    displayedJobs.add(job);
                }
            }
        }
        notifyDataSetChanged();
    }

    private boolean matchesAvailability(JobPost job) {
        boolean dayMatches = filterDays.isEmpty() || hasOverlappingDay(job.getWorkDays(), filterDays);
        boolean shiftMatches = filterShifts.isEmpty() || hasOverlappingShift(job.getShiftTime(), filterShifts);
        return dayMatches && shiftMatches;
    }

    private boolean hasOverlappingDay(String jobWorkDays, List<String> userDays) {
        List<String> jobDays = parseWorkDays(jobWorkDays);
        // Unknown text (for example days written in Hebrew): show the job instead of hiding it
        if (jobDays.isEmpty()) {
            return true;
        }
        for (String userDay : userDays) {
            if (jobDays.contains(userDay.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    // Turns text such as "Sun - Thu", "Mon, Wed" or "Weekends" into a list of days
    static List<String> parseWorkDays(String workDays) {
        List<String> days = new ArrayList<>();
        if (workDays == null) {
            return days;
        }
        String text = workDays.toLowerCase(Locale.ROOT);
        if (text.contains("flexible") || text.contains("all")) {
            days.addAll(WEEK_DAYS);
            return days;
        }

        Matcher range = DAY_RANGE.matcher(text);
        while (range.find()) {
            int day = WEEK_DAYS.indexOf(range.group(1));
            int lastDay = WEEK_DAYS.indexOf(range.group(2));
            days.add(WEEK_DAYS.get(day));
            while (day != lastDay) {
                day = (day + 1) % WEEK_DAYS.size();
                days.add(WEEK_DAYS.get(day));
            }
        }
        if (text.contains("weekend")) {
            days.addAll(Arrays.asList("fri", "sat"));
        }
        for (String day : WEEK_DAYS) {
            if (text.contains(day)) {
                days.add(day);
            }
        }
        return days;
    }

    private boolean hasOverlappingShift(String jobShiftTime, List<String> userShifts) {
        if (jobShiftTime == null || jobShiftTime.trim().isEmpty()) {
            return true;
        }
        String lowerShift = jobShiftTime.toLowerCase(Locale.ROOT);
        if (lowerShift.contains("flexible") || lowerShift.contains("all")) {
            return true;
        }

        for (String userShift : userShifts) {
            if (lowerShift.contains(userShift.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    @NonNull
    @Override
    public JobViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_job_post, parent, false);
        return new JobViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull JobViewHolder holder, int position) {
        JobPost job = displayedJobs.get(position);

        holder.tvJobTitle.setText(job.getTitle() != null ? job.getTitle() : "Untitled Job");
        holder.tvHourlyWage.setText("Hourly Wage: " + (job.getHourlyWage() != null ? job.getHourlyWage() : "N/A"));
        holder.tvWorkDays.setText("Work Days: " + (job.getWorkDays() != null ? job.getWorkDays() : "Flexible"));
        holder.tvShiftTime.setText("Shift Hours: " + (job.getShiftTime() != null && !job.getShiftTime().isEmpty()
                ? job.getShiftTime() : "Flexible"));
        holder.tvRequirements.setText("Requirements: " + (job.getRequirements() != null ? job.getRequirements() : "None"));

        holder.btnApply.setOnClickListener(v -> {
            if (applyClickListener != null) {
                applyClickListener.onApplyClick(job);
            }
        });
    }

    @Override
    public int getItemCount() {
        return displayedJobs.size();
    }

    static class JobViewHolder extends RecyclerView.ViewHolder {
        TextView tvJobTitle;
        TextView tvHourlyWage;
        TextView tvWorkDays;
        TextView tvShiftTime;
        TextView tvRequirements;
        Button btnApply;

        public JobViewHolder(@NonNull View itemView) {
            super(itemView);
            tvJobTitle = itemView.findViewById(R.id.tvJobTitle);
            tvHourlyWage = itemView.findViewById(R.id.tvHourlyWage);
            tvWorkDays = itemView.findViewById(R.id.tvWorkDays);
            tvShiftTime = itemView.findViewById(R.id.tvShiftTime);
            tvRequirements = itemView.findViewById(R.id.tvRequirements);
            btnApply = itemView.findViewById(R.id.btnApply);
        }
    }
}