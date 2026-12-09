package com.example.yournextjob;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FlashcardsFragment extends Fragment {

    private static final int DAILY_REMINDER_REQUEST_CODE = 1001;
    private static final int TEST_REMINDER_REQUEST_CODE = 1002;
    private static final String PREFS_NAME = "ReminderPrefs";
    private static final String KEY_DAILY_REMINDER_SET = "isDailyReminderSet";

    private TextView tvProgress;
    private TextView tvCardSideLabel;
    private TextView tvCardContent;
    private MaterialCardView cardFlashcard;
    private Button btnNextCard;
    private Button btnDailyReminder;
    private Button btnTestReminder;

    private List<Flashcard> flashcards;
    private int currentIndex = 0;
    private boolean isShowingAnswer = false;
    private int studiedCount = 0;

    private boolean pendingTestReminder = false;
    private boolean isDailyReminderSet = false;

    private FirebaseFirestore db;
    private FirebaseUser currentUser;

    // Runtime permission launcher for POST_NOTIFICATIONS on Android 13+
    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    if (pendingTestReminder) {
                        scheduleTestReminder();
                    } else {
                        scheduleDailyReminder();
                    }
                } else if (isAdded()) {
                    Toast.makeText(getContext(), "Notification permission denied", Toast.LENGTH_SHORT).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_flashcards, container, false);

        tvProgress = view.findViewById(R.id.tvProgress);
        tvCardSideLabel = view.findViewById(R.id.tvCardSideLabel);
        tvCardContent = view.findViewById(R.id.tvCardContent);
        cardFlashcard = view.findViewById(R.id.cardFlashcard);
        btnNextCard = view.findViewById(R.id.btnNextCard);
        btnDailyReminder = view.findViewById(R.id.btnDailyReminder);
        btnTestReminder = view.findViewById(R.id.btnTestReminder);

        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        // Load saved daily reminder state and update button label
        SharedPreferences prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        isDailyReminderSet = prefs.getBoolean(KEY_DAILY_REMINDER_SET, false);
        updateDailyReminderButtonUI();

        initFlashcards();
        loadUserProgress();
        displayCurrentCard();

        cardFlashcard.setOnClickListener(v -> {
            isShowingAnswer = !isShowingAnswer;
            displayCurrentCard();
        });

        btnNextCard.setOnClickListener(v -> {
            studiedCount++;
            updateProgressUI();
            saveProgressToFirestore();

            currentIndex = (currentIndex + 1) % flashcards.size();
            isShowingAnswer = false;
            displayCurrentCard();
        });

        // Toggle between setting and unsetting the daily reminder
        btnDailyReminder.setOnClickListener(v -> {
            if (isDailyReminderSet) {
                cancelDailyReminder();
            } else {
                handleReminderRequest(false);
            }
        });

        btnTestReminder.setOnClickListener(v -> handleReminderRequest(true));

        return view;
    }

    private void updateDailyReminderButtonUI() {
        if (isDailyReminderSet) {
            btnDailyReminder.setText("Unset Daily Reminder");
        } else {
            btnDailyReminder.setText("Set Daily Reminder");
        }
    }

    private void saveDailyReminderState(boolean isSet) {
        if (!isAdded()) {
            return;
        }
        isDailyReminderSet = isSet;
        SharedPreferences prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_DAILY_REMINDER_SET, isSet).apply();
        updateDailyReminderButtonUI();
    }

    private void handleReminderRequest(boolean isTestReminder) {
        if (!isAdded()) {
            return;
        }
        pendingTestReminder = isTestReminder;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
        }

        if (isTestReminder) {
            scheduleTestReminder();
        } else {
            scheduleDailyReminder();
        }
    }

    private void scheduleDailyReminder() {
        if (!isAdded()) {
            return;
        }
        Context context = requireContext();
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra(ReminderReceiver.EXTRA_TITLE, "Daily Interview Prep");
        intent.putExtra(ReminderReceiver.EXTRA_MESSAGE, "Practice a few flashcards today to boost your job readiness!");
        intent.putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, DAILY_REMINDER_REQUEST_CODE);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                DAILY_REMINDER_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Schedule daily reminder for 18:00 (or tomorrow at 18:00 if 18:00 already passed)
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 18);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1);
        }

        alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY,
                pendingIntent
        );

        saveDailyReminderState(true);
        Toast.makeText(context, "Daily practice reminder set for 18:00!", Toast.LENGTH_SHORT).show();
    }

    private void cancelDailyReminder() {
        if (!isAdded()) {
            return;
        }
        Context context = requireContext();
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        Intent intent = new Intent(context, ReminderReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                DAILY_REMINDER_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        if (alarmManager != null && pendingIntent != null) {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }

        saveDailyReminderState(false);
        Toast.makeText(context, "Daily reminder unset", Toast.LENGTH_SHORT).show();
    }

    private void scheduleTestReminder() {
        if (!isAdded()) {
            return;
        }
        Context context = requireContext();
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra(ReminderReceiver.EXTRA_TITLE, "Flashcards Reminder");
        intent.putExtra(ReminderReceiver.EXTRA_MESSAGE, "Come back and practice your job interview questions!");
        intent.putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, TEST_REMINDER_REQUEST_CODE);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                TEST_REMINDER_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        long triggerAtMillis = System.currentTimeMillis() + 5000L;
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);

        Toast.makeText(context, "Test reminder scheduled in 5 seconds!", Toast.LENGTH_SHORT).show();
    }

    private void initFlashcards() {
        flashcards = new ArrayList<>();
        flashcards.add(new Flashcard(
                "What should you do if you are going to be late for a shift?",
                "Notify your manager as early as possible by phone or message and give an estimated arrival time."
        ));
        flashcards.add(new Flashcard(
                "How should you answer 'Tell me about yourself' in a first job interview?",
                "Keep it brief: mention your grade/studies, strengths (reliability, teamwork), and why you want this role."
        ));
        flashcards.add(new Flashcard(
                "What is the minimum wage rule you should check before starting a job?",
                "Verify the legal hourly minimum wage for your exact age group and ensure payslips match your hours."
        ));
        flashcards.add(new Flashcard(
                "How do you handle an upset customer?",
                "Stay calm, listen without interrupting, apologize for the inconvenience, and ask a supervisor for help if needed."
        ));
        flashcards.add(new Flashcard(
                "What should you bring to your first day at a new job?",
                "Your ID card, bank account details for salary transfer, a pen/notebook, and appropriate dress code attire."
        ));
    }

    private void displayCurrentCard() {
        Flashcard current = flashcards.get(currentIndex);
        if (isShowingAnswer) {
            tvCardSideLabel.setText("ANSWER");
            tvCardContent.setText(current.getAnswer());
        } else {
            tvCardSideLabel.setText("QUESTION");
            tvCardContent.setText(current.getQuestion());
        }
    }

    private void updateProgressUI() {
        tvProgress.setText("Cards Studied: " + studiedCount);
    }

    private void loadUserProgress() {
        if (currentUser == null) {
            return;
        }

        db.collection("Users").document(currentUser.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (!isAdded()) {
                        return;
                    }
                    if (documentSnapshot.exists() && documentSnapshot.contains("flashcardsStudied")) {
                        Long count = documentSnapshot.getLong("flashcardsStudied");
                        if (count != null) {
                            studiedCount = count.intValue();
                            updateProgressUI();
                        }
                    }
                });
    }

    private void saveProgressToFirestore() {
        if (currentUser == null) {
            return;
        }

        Map<String, Object> progressData = new HashMap<>();
        progressData.put("flashcardsStudied", studiedCount);

        db.collection("Users").document(currentUser.getUid())
                .set(progressData, SetOptions.merge())
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Failed to sync progress", Toast.LENGTH_SHORT).show();
                    }
                });
    }
}