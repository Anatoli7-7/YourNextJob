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

public class JobAdapter extends RecyclerView.Adapter<JobAdapter.JobViewHolder> {

    public interface OnJobApplyClickListener {
        void onApplyClick(JobPost job);
    }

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
        if (jobWorkDays == null || jobWorkDays.trim().isEmpty()) {
            return true;
        }
        String lowerDays = jobWorkDays.toLowerCase(Locale.ROOT);
        if (lowerDays.contains("flexible") || lowerDays.contains("all")) {
            return true;
        }

        List<String> expandedJobDays = new ArrayList<>();
        if (lowerDays.contains("sun - thu") || lowerDays.contains("sun-thu")) {
            expandedJobDays.addAll(Arrays.asList("sun", "mon", "tue", "wed", "thu"));
        }
        if (lowerDays.contains("weekend")) {
            expandedJobDays.addAll(Arrays.asList("fri", "sat"));
        }

        for (String day : Arrays.asList("sun", "mon", "tue", "wed", "thu", "fri", "sat")) {
            if (lowerDays.contains(day)) {
                expandedJobDays.add(day);
            }
        }

        for (String userDay : userDays) {
            if (expandedJobDays.contains(userDay.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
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