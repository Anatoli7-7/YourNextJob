package com.example.yournextjob;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class NewJobPostActivity extends AppCompatActivity {

    private EditText etTitle, etRequirements, etHourlyWage, etWorkDays;
    private Button btnPublish;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_new_job_post);
        ScreenInsets.apply(this);

        db = FirebaseFirestore.getInstance();

        etTitle = findViewById(R.id.et_job_title);
        etRequirements = findViewById(R.id.et_requirements);
        etHourlyWage = findViewById(R.id.et_hourly_wage);
        etWorkDays = findViewById(R.id.et_work_days);
        btnPublish = findViewById(R.id.btn_publish_job);

        btnPublish.setOnClickListener(v -> publishJobToFirestore());
    }

    private void publishJobToFirestore() {
        String title = etTitle.getText().toString().trim();
        String requirements = etRequirements.getText().toString().trim();
        String hourlyWage = etHourlyWage.getText().toString().trim();
        String workDays = etWorkDays.getText().toString().trim();

        if (title.isEmpty() || requirements.isEmpty() || hourlyWage.isEmpty() || workDays.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "You must be logged in", Toast.LENGTH_SHORT).show();
            return;
        }
        String employerId = currentUser.getUid();

        JobPost newJob = new JobPost(null, employerId, title, requirements, hourlyWage, workDays, "Flexible");

        db.collection("JobPosts").add(newJob)
                .addOnSuccessListener(documentReference -> {
                    Toast.makeText(NewJobPostActivity.this, "Job published successfully!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(NewJobPostActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }
}