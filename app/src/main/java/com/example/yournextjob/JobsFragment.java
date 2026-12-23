package com.example.yournextjob;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CalendarView;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class JobsFragment extends Fragment {

    private static final int NEW_JOB_NOTIFICATION_ID = 2001;

    private RecyclerView recyclerViewJobs;
    private ProgressBar progressBarJobs;
    private FloatingActionButton fabAddJob;
    private Button btnOpenAvailability;
    private Button btnShowAllJobs;
    private Button btnOpenMap;
    private TextView tvFilterStatus;
    private TextView tvEmptyFilteredJobs;

    private JobAdapter jobAdapter;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    private ListenerRegistration jobsListener;

    private List<String> savedAvailableDays = new ArrayList<>();
    private List<String> savedAvailableShifts = new ArrayList<>();
    private boolean isFilterEnabled = false;
    private boolean isInitialJobLoad = true;

    // Request notification permission on Android 13+ so live job alerts can be shown
    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                // Permission result handled silently
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_jobs, container, false);

        recyclerViewJobs = view.findViewById(R.id.recyclerViewJobs);
        progressBarJobs = view.findViewById(R.id.progressBarJobs);
        fabAddJob = view.findViewById(R.id.fabAddJob);
        btnOpenAvailability = view.findViewById(R.id.btnOpenAvailability);
        btnShowAllJobs = view.findViewById(R.id.btnShowAllJobs);
        tvFilterStatus = view.findViewById(R.id.tvFilterStatus);
        tvEmptyFilteredJobs = view.findViewById(R.id.tvEmptyFilteredJobs);

        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        requestNotificationPermissionIfNeeded();

        recyclerViewJobs.setLayoutManager(new LinearLayoutManager(getContext()));
        jobAdapter = new JobAdapter(new ArrayList<>(), this::submitJobRequest);
        recyclerViewJobs.setAdapter(jobAdapter);

        btnOpenMap = view.findViewById(R.id.btnOpenMap);
        btnOpenMap.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), MapActivity.class);
            startActivity(intent);
        });

        btnOpenAvailability.setOnClickListener(v -> showAvailabilityCalendarDialog());

        btnShowAllJobs.setOnClickListener(v -> {
            isFilterEnabled = false;
            jobAdapter.showAll();
            tvFilterStatus.setText("Showing: All Available Jobs");
            updateEmptyStateVisibility();
        });

        fabAddJob.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), NewJobPostActivity.class);
            startActivity(intent);
        });

        loadSavedAvailability();
        loadJobPosts();
        return view;
    }

    private void requestNotificationPermissionIfNeeded() {
        if (!isAdded()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }

    private void loadSavedAvailability() {
        if (currentUser == null) {
            return;
        }

        db.collection("Users").document(currentUser.getUid()).get()
                .addOnSuccessListener(doc -> {
                    if (!isAdded() || !doc.exists()) {
                        return;
                    }

                    Object daysObj = doc.get("availableDays");
                    if (daysObj instanceof List<?>) {
                        savedAvailableDays.clear();
                        for (Object item : (List<?>) daysObj) {
                            if (item instanceof String) {
                                savedAvailableDays.add((String) item);
                            }
                        }
                    }

                    Object shiftsObj = doc.get("availableShifts");
                    if (shiftsObj instanceof List<?>) {
                        savedAvailableShifts.clear();
                        for (Object item : (List<?>) shiftsObj) {
                            if (item instanceof String) {
                                savedAvailableShifts.add((String) item);
                            }
                        }
                    }

                    if (!savedAvailableDays.isEmpty() || !savedAvailableShifts.isEmpty()) {
                        isFilterEnabled = true;
                        applyFilterAndUpdateUI();
                    }
                });
    }

    private void showAvailabilityCalendarDialog() {
        if (!isAdded()) {
            return;
        }

        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_availability_calendar, null);

        TextView tvSelectedCalendarDate = dialogView.findViewById(R.id.tvSelectedCalendarDate);
        CalendarView calendarView = dialogView.findViewById(R.id.calendarViewAvailability);

        CheckBox cbSun = dialogView.findViewById(R.id.cbAvailSun);
        CheckBox cbMon = dialogView.findViewById(R.id.cbAvailMon);
        CheckBox cbTue = dialogView.findViewById(R.id.cbAvailTue);
        CheckBox cbWed = dialogView.findViewById(R.id.cbAvailWed);
        CheckBox cbThu = dialogView.findViewById(R.id.cbAvailThu);
        CheckBox cbFri = dialogView.findViewById(R.id.cbAvailFri);
        CheckBox cbSat = dialogView.findViewById(R.id.cbAvailSat);

        CheckBox cbMorning = dialogView.findViewById(R.id.cbShiftMorning);
        CheckBox cbAfternoon = dialogView.findViewById(R.id.cbShiftAfternoon);
        CheckBox cbEvening = dialogView.findViewById(R.id.cbShiftEvening);

        cbSun.setChecked(savedAvailableDays.contains("Sun"));
        cbMon.setChecked(savedAvailableDays.contains("Mon"));
        cbTue.setChecked(savedAvailableDays.contains("Tue"));
        cbWed.setChecked(savedAvailableDays.contains("Wed"));
        cbThu.setChecked(savedAvailableDays.contains("Thu"));
        cbFri.setChecked(savedAvailableDays.contains("Fri"));
        cbSat.setChecked(savedAvailableDays.contains("Sat"));

        cbMorning.setChecked(savedAvailableShifts.contains("Morning"));
        cbAfternoon.setChecked(savedAvailableShifts.contains("Afternoon"));
        cbEvening.setChecked(savedAvailableShifts.contains("Evening"));

        calendarView.setOnDateChangeListener((view, year, month, dayOfMonth) -> {
            Calendar selectedCal = Calendar.getInstance();
            selectedCal.set(year, month, dayOfMonth);
            int dayOfWeek = selectedCal.get(Calendar.DAY_OF_WEEK);

            String dayLabel = "";
            switch (dayOfWeek) {
                case Calendar.SUNDAY:
                    cbSun.setChecked(true);
                    dayLabel = "Sun";
                    break;
                case Calendar.MONDAY:
                    cbMon.setChecked(true);
                    dayLabel = "Mon";
                    break;
                case Calendar.TUESDAY:
                    cbTue.setChecked(true);
                    dayLabel = "Tue";
                    break;
                case Calendar.WEDNESDAY:
                    cbWed.setChecked(true);
                    dayLabel = "Wed";
                    break;
                case Calendar.THURSDAY:
                    cbThu.setChecked(true);
                    dayLabel = "Thu";
                    break;
                case Calendar.FRIDAY:
                    cbFri.setChecked(true);
                    dayLabel = "Fri";
                    break;
                case Calendar.SATURDAY:
                    cbSat.setChecked(true);
                    dayLabel = "Sat";
                    break;
            }
            tvSelectedCalendarDate.setText("Selected: " + dayOfMonth + "/" + (month + 1) + "/" + year + " (" + dayLabel + ")");
        });

        new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setPositiveButton("Save & Filter", (dialog, which) -> {
                    List<String> selectedDays = new ArrayList<>();
                    if (cbSun.isChecked()) selectedDays.add("Sun");
                    if (cbMon.isChecked()) selectedDays.add("Mon");
                    if (cbTue.isChecked()) selectedDays.add("Tue");
                    if (cbWed.isChecked()) selectedDays.add("Wed");
                    if (cbThu.isChecked()) selectedDays.add("Thu");
                    if (cbFri.isChecked()) selectedDays.add("Fri");
                    if (cbSat.isChecked()) selectedDays.add("Sat");

                    List<String> selectedShifts = new ArrayList<>();
                    if (cbMorning.isChecked()) selectedShifts.add("Morning");
                    if (cbAfternoon.isChecked()) selectedShifts.add("Afternoon");
                    if (cbEvening.isChecked()) selectedShifts.add("Evening");

                    savedAvailableDays = selectedDays;
                    savedAvailableShifts = selectedShifts;
                    isFilterEnabled = !selectedDays.isEmpty() || !selectedShifts.isEmpty();

                    saveAvailabilityToFirestore(selectedDays, selectedShifts);
                    applyFilterAndUpdateUI();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveAvailabilityToFirestore(List<String> days, List<String> shifts) {
        if (currentUser == null) {
            return;
        }

        Map<String, Object> availabilityData = new HashMap<>();
        availabilityData.put("availableDays", days);
        availabilityData.put("availableShifts", shifts);

        db.collection("Users").document(currentUser.getUid())
                .set(availabilityData, SetOptions.merge())
                .addOnSuccessListener(unused -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Availability saved & applied!", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Failed to save availability: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void applyFilterAndUpdateUI() {
        if (!isFilterEnabled || (savedAvailableDays.isEmpty() && savedAvailableShifts.isEmpty())) {
            jobAdapter.showAll();
            tvFilterStatus.setText("Showing: All Available Jobs");
        } else {
            jobAdapter.filterByAvailability(savedAvailableDays, savedAvailableShifts);
            String daysText = savedAvailableDays.isEmpty() ? "Any Day" : String.join(", ", savedAvailableDays);
            String shiftsText = savedAvailableShifts.isEmpty() ? "Any Hours" : String.join(", ", savedAvailableShifts);
            tvFilterStatus.setText("Filtered: " + daysText + " | " + shiftsText);
        }
        updateEmptyStateVisibility();
    }

    private void updateEmptyStateVisibility() {
        if (tvEmptyFilteredJobs != null) {
            tvEmptyFilteredJobs.setVisibility(jobAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        }
    }

    private void loadJobPosts() {
        progressBarJobs.setVisibility(View.VISIBLE);

        // Listen for real-time updates in the "JobPosts" collection
        // Metadata changes are included so we know when the data really came from the server
        jobsListener = db.collection("JobPosts").addSnapshotListener(MetadataChanges.INCLUDE, (value, error) -> {
            if (!isAdded()) {
                return;
            }
            progressBarJobs.setVisibility(View.GONE);

            if (error != null) {
                Toast.makeText(getContext(), "Failed to load jobs: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                return;
            }

            if (value != null) {
                // Trigger a local push notification when a new job is added after initial load
                if (!isInitialJobLoad) {
                    for (DocumentChange change : value.getDocumentChanges()) {
                        if (change.getType() == DocumentChange.Type.ADDED
                                && !isMyJob(change.getDocument().getString("employerId"))) {
                            String newTitle = change.getDocument().getString("title");
                            Object newWageObj = change.getDocument().get("hourlyWage");
                            String newWage = newWageObj != null ? String.valueOf(newWageObj) : "";

                            String notifTitle = "New Job in Your Area!";
                            String notifBody = (newTitle != null ? newTitle : "A new position")
                                    + (!newWage.isEmpty() ? " (" + newWage + " ILS/hr)" : "")
                                    + " was just posted.";

                            ReminderReceiver.showNotification(
                                    requireContext(),
                                    notifTitle,
                                    notifBody,
                                    NEW_JOB_NOTIFICATION_ID
                            );
                        }
                    }
                }
                // The first result can be an old local copy. Only after the server answered
                // does an added document mean a job that was really just posted.
                if (!value.getMetadata().isFromCache()) {
                    isInitialJobLoad = false;
                }

                List<JobPost> freshJobs = new ArrayList<>();
                for (QueryDocumentSnapshot doc : value) {
                    String id = doc.getId();
                    String employerId = doc.getString("employerId");
                    String title = doc.getString("title");
                    String requirements = doc.getString("requirements");
                    Object wageObj = doc.get("hourlyWage");
                    String hourlyWage = wageObj != null ? String.valueOf(wageObj) : "N/A";
                    String workDays = doc.getString("workDays");
                    String shiftTime = doc.getString("shiftTime");

                    freshJobs.add(new JobPost(id, employerId, title, requirements, hourlyWage, workDays, shiftTime));
                }
                jobAdapter.setJobs(freshJobs);
                applyFilterAndUpdateUI();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (jobsListener != null) {
            jobsListener.remove();
            jobsListener = null;
        }
    }

    private boolean isMyJob(String employerId) {
        return currentUser != null && currentUser.getUid().equals(employerId);
    }

    private void submitJobRequest(JobPost job) {
        if (currentUser == null) {
            Toast.makeText(getContext(), "You must be logged in to apply", Toast.LENGTH_SHORT).show();
            return;
        }
        if (isMyJob(job.getEmployerId())) {
            Toast.makeText(getContext(), "You can't apply to your own job", Toast.LENGTH_SHORT).show();
            return;
        }

        // Send only one request per user for each job
        db.collection("JobRequests")
                .whereEqualTo("applicantId", currentUser.getUid())
                .whereEqualTo("jobId", job.getId())
                .get()
                .addOnSuccessListener(existing -> {
                    if (existing.isEmpty()) {
                        sendJobRequest(job);
                    } else if (isAdded()) {
                        Toast.makeText(getContext(), "You already applied to this job", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Failed to send request: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void sendJobRequest(JobPost job) {
        db.collection("Users").document(currentUser.getUid()).get()
                .addOnSuccessListener(userDoc -> {
                    StringBuilder detailsBuilder = new StringBuilder();
                    if (userDoc.exists()) {
                        Long age = userDoc.getLong("age");
                        String skills = userDoc.getString("skills");
                        String experience = userDoc.getString("experience");

                        if (age != null) {
                            detailsBuilder.append("Age: ").append(age).append(" | ");
                        }
                        if (skills != null && !skills.isEmpty()) {
                            detailsBuilder.append("Skills: ").append(skills).append(" | ");
                        }
                        if (experience != null && !experience.isEmpty()) {
                            detailsBuilder.append("Exp: ").append(experience);
                        }
                    }

                    String applicantDetails = detailsBuilder.length() > 0
                            ? detailsBuilder.toString()
                            : "No additional profile details";

                    JobRequest request = new JobRequest(
                            null,
                            job.getId(),
                            job.getTitle(),
                            job.getEmployerId(),
                            currentUser.getUid(),
                            currentUser.getEmail(),
                            applicantDetails,
                            "pending",
                            System.currentTimeMillis()
                    );

                    // A fixed document id means a fast double tap can't create two requests
                    String requestId = job.getId() + "_" + currentUser.getUid();
                    db.collection("JobRequests").document(requestId).set(request)
                            .addOnSuccessListener(unused -> {
                                if (isAdded()) {
                                    Toast.makeText(getContext(), "Request sent for " + job.getTitle(), Toast.LENGTH_SHORT).show();
                                }
                            })
                            .addOnFailureListener(e -> {
                                if (isAdded()) {
                                    Toast.makeText(getContext(), "Failed to send request: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Error reading user profile: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }
}