package com.example.yournextjob;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AIHelperActivity extends AppCompatActivity {

    // Paste your Gemini API Key from Google AI Studio below
    private static final String GEMINI_API_KEY = "YOUR_API_KEY";
    private static final String GEMINI_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=";

    private Button btnBackFromAI;
    private TextView tvAiProfileContext;
    private Button btnGenerateCvIntro;
    private Button btnGenerateInterviewQuestions;
    private ProgressBar progressBarAI;
    private TextView tvAiResult;

    private String userAge = "";
    private String userExperience = "";
    private String userSkills = "";

    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_helper);

        btnBackFromAI = findViewById(R.id.btnBackFromAI);
        tvAiProfileContext = findViewById(R.id.tvAiProfileContext);
        btnGenerateCvIntro = findViewById(R.id.btnGenerateCvIntro);
        btnGenerateInterviewQuestions = findViewById(R.id.btnGenerateInterviewQuestions);
        progressBarAI = findViewById(R.id.progressBarAI);
        tvAiResult = findViewById(R.id.tvAiResult);

        btnBackFromAI.setOnClickListener(v -> finish());

        // Read profile values passed from ProfileFragment
        userAge = getIntent().getStringExtra("age");
        userExperience = getIntent().getStringExtra("experience");
        userSkills = getIntent().getStringExtra("skills");

        if (userAge == null) userAge = "";
        if (userExperience == null) userExperience = "";
        if (userSkills == null) userSkills = "";

        updateProfileContextUI();

        // Also sync from Firestore in case fields were saved earlier
        if (TextUtils.isEmpty(userAge) && TextUtils.isEmpty(userExperience) && TextUtils.isEmpty(userSkills)) {
            loadProfileFromFirestore();
        }

        btnGenerateCvIntro.setOnClickListener(v -> {
            String prompt = buildCvIntroPrompt();
            callGeminiApi(prompt);
        });

        btnGenerateInterviewQuestions.setOnClickListener(v -> {
            String prompt = buildInterviewQuestionsPrompt();
            callGeminiApi(prompt);
        });
    }

    private void loadProfileFromFirestore() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            return;
        }

        FirebaseFirestore.getInstance().collection("Users").document(currentUser.getUid()).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        Long age = doc.getLong("age");
                        if (age != null) {
                            userAge = String.valueOf(age);
                        }
                        String exp = doc.getString("experience");
                        if (exp != null) {
                            userExperience = exp;
                        }
                        String skills = doc.getString("skills");
                        if (skills != null) {
                            userSkills = skills;
                        }
                        updateProfileContextUI();
                    }
                });
    }

    private void updateProfileContextUI() {
        String ageDisplay = TextUtils.isEmpty(userAge) ? "Not specified" : userAge;
        String expDisplay = TextUtils.isEmpty(userExperience) ? "First-time job seeker" : userExperience;
        String skillsDisplay = TextUtils.isEmpty(userSkills) ? "Motivated, fast learner" : userSkills;

        tvAiProfileContext.setText(
                "Age: " + ageDisplay + "\n" +
                        "Experience: " + expDisplay + "\n" +
                        "Skills: " + skillsDisplay
        );
    }

    private String buildCvIntroPrompt() {
        String ageInfo = TextUtils.isEmpty(userAge) ? "a teenager" : userAge + " years old";
        String expInfo = TextUtils.isEmpty(userExperience) ? "no prior formal work experience yet" : userExperience;
        String skillsInfo = TextUtils.isEmpty(userSkills) ? "teamwork, punctuality, and eagerness to learn" : userSkills;

        return "You are a helpful career coach for youth and teenagers looking for part-time or entry-level jobs. " +
                "Write a short, confident, and professional 3-sentence CV opening summary (in English) for an applicant with these details:\n" +
                "- Age: " + ageInfo + "\n" +
                "- Experience: " + expInfo + "\n" +
                "- Skills: " + skillsInfo + "\n" +
                "Return only the CV intro paragraph without extra commentary.";
    }

    private String buildInterviewQuestionsPrompt() {
        String ageInfo = TextUtils.isEmpty(userAge) ? "a teenager" : userAge + " years old";
        String expInfo = TextUtils.isEmpty(userExperience) ? "no prior formal work experience yet" : userExperience;
        String skillsInfo = TextUtils.isEmpty(userSkills) ? "teamwork and fast learning" : userSkills;

        return "You are a hiring manager interviewing a young candidate for an entry-level job. " +
                "Based on this applicant's profile:\n" +
                "- Age: " + ageInfo + "\n" +
                "- Experience: " + expInfo + "\n" +
                "- Skills: " + skillsInfo + "\n" +
                "Generate exactly 3 tailored job interview questions numbered 1 to 3, and under each question add a short 1-sentence tip on how to answer it well.";
    }

    private void callGeminiApi(String promptText) {
        if ("YOUR_GEMINI_API_KEY".equals(GEMINI_API_KEY) || TextUtils.isEmpty(GEMINI_API_KEY.trim())) {
            Toast.makeText(this, "Please paste your Gemini API Key in AIHelperActivity.java", Toast.LENGTH_LONG).show();
            return;
        }

        setLoadingState(true);

        executorService.execute(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(GEMINI_ENDPOINT + GEMINI_API_KEY.trim());
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);

                // Build Gemini REST API JSON payload: {"contents":[{"parts":[{"text":"..."}]}]}
                JSONObject textPart = new JSONObject();
                textPart.put("text", promptText);

                JSONArray partsArray = new JSONArray();
                partsArray.put(textPart);

                JSONObject contentObject = new JSONObject();
                contentObject.put("parts", partsArray);

                JSONArray contentsArray = new JSONArray();
                contentsArray.put(contentObject);

                JSONObject requestBody = new JSONObject();
                requestBody.put("contents", contentsArray);

                try (OutputStream os = connection.getOutputStream()) {
                    byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                }

                int responseCode = connection.getResponseCode();
                InputStream stream = (responseCode >= 200 && responseCode < 300)
                        ? connection.getInputStream()
                        : connection.getErrorStream();

                StringBuilder responseBuilder = new StringBuilder();
                if (stream != null) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            responseBuilder.append(line);
                        }
                    }
                }

                if (responseCode >= 200 && responseCode < 300) {
                    String generatedText = parseGeminiResponse(responseBuilder.toString());
                    mainHandler.post(() -> {
                        setLoadingState(false);
                        tvAiResult.setText(generatedText);
                    });
                } else {
                    String errorMsg = "API Error (" + responseCode + "): " + responseBuilder;
                    mainHandler.post(() -> {
                        setLoadingState(false);
                        tvAiResult.setText(errorMsg);
                    });
                }

            } catch (Exception e) {
                mainHandler.post(() -> {
                    setLoadingState(false);
                    tvAiResult.setText("Request failed: " + e.getMessage());
                });
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private String parseGeminiResponse(String jsonString) throws Exception {
        JSONObject root = new JSONObject(jsonString);
        JSONArray candidates = root.getJSONArray("candidates");
        if (candidates.length() > 0) {
            JSONObject firstCandidate = candidates.getJSONObject(0);
            JSONObject content = firstCandidate.getJSONObject("content");
            JSONArray parts = content.getJSONArray("parts");
            if (parts.length() > 0) {
                String rawText = parts.getJSONObject(0).getString("text");
                return rawText.replace("**", "").trim();
            }
        }
        return "No response generated. Please try again.";
    }

    private void setLoadingState(boolean isLoading) {
        progressBarAI.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        btnGenerateCvIntro.setEnabled(!isLoading);
        btnGenerateInterviewQuestions.setEnabled(!isLoading);
        if (isLoading) {
            tvAiResult.setText("Thinking...");
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdown();
    }
}