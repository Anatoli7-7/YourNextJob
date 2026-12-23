package com.example.yournextjob;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class EmployerDashboardActivity extends AppCompatActivity {

    private Button btnBackFromEmployer;
    private EditText etEmployerJobTitle;
    private EditText etEmployerHourlyWage;
    private EditText etEmployerRequirements;
    private CheckBox cbSun, cbMon, cbTue, cbWed, cbThu, cbFri, cbSat;
    private CheckBox cbEmpMorning, cbEmpAfternoon, cbEmpEvening;
    private Button btnEmployerPublishJob;
    private Button btnEmployerOpenMap;

    private RecyclerView recyclerViewRequests;
    private TextView tvNoRequests;
    private JobRequestAdapter requestAdapter;
    private List<JobRequest> requestList;

    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    private ListenerRegistration requestsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_employer_dashboard);
        ScreenInsets.apply(this);

        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        btnBackFromEmployer = findViewById(R.id.btnBackFromEmployer);
        btnBackFromEmployer.setOnClickListener(v -> finish());

        etEmployerJobTitle = findViewById(R.id.etEmployerJobTitle);
        etEmployerHourlyWage = findViewById(R.id.etEmployerHourlyWage);
        etEmployerRequirements = findViewById(R.id.etEmployerRequirements);
        cbSun = findViewById(R.id.cbSun);
        cbMon = findViewById(R.id.cbMon);
        cbTue = findViewById(R.id.cbTue);
        cbWed = findViewById(R.id.cbWed);
        cbThu = findViewById(R.id.cbThu);
        cbFri = findViewById(R.id.cbFri);
        cbSat = findViewById(R.id.cbSat);
        cbEmpMorning = findViewById(R.id.cbEmpMorning);
        cbEmpAfternoon = findViewById(R.id.cbEmpAfternoon);
        cbEmpEvening = findViewById(R.id.cbEmpEvening);
        btnEmployerPublishJob = findViewById(R.id.btnEmployerPublishJob);

        recyclerViewRequests = findViewById(R.id.recyclerViewRequests);
        tvNoRequests = findViewById(R.id.tvNoRequests);
        requestList = new ArrayList<>();

        recyclerViewRequests.setLayoutManager(new LinearLayoutManager(this));
        requestAdapter = new JobRequestAdapter(requestList, this::acceptJobRequest);
        recyclerViewRequests.setAdapter(requestAdapter);

        btnEmployerPublishJob.setOnClickListener(v -> publishJob());

        btnEmployerOpenMap = findViewById(R.id.btnEmployerOpenMap);
        btnEmployerOpenMap.setOnClickListener(v -> {
            Intent intent = new Intent(EmployerDashboardActivity.this, MapActivity.class);
            startActivity(intent);
        });

        listenForIncomingRequests();
    }

    private void publishJob() {
        if (currentUser == null) {
            Toast.makeText(this, "You must be logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        String title = etEmployerJobTitle.getText().toString().trim();
        String hourlyWage = etEmployerHourlyWage.getText().toString().trim();
        String requirements = etEmployerRequirements.getText().toString().trim();
        String workDays = getSelectedWorkDays();
        String shiftTime = getSelectedShiftTimes();

        if (title.isEmpty() || hourlyWage.isEmpty() || requirements.isEmpty() || workDays.isEmpty()) {
            Toast.makeText(this, "Please fill all fields and select at least one day", Toast.LENGTH_SHORT).show();
            return;
        }

        if (shiftTime.isEmpty()) {
            shiftTime = "Flexible";
        }

        JobPost newJob = new JobPost(
                null,
                currentUser.getUid(),
                title,
                requirements,
                hourlyWage,
                workDays,
                shiftTime
        );

        db.collection("JobPosts").add(newJob)
                .addOnSuccessListener(docRef -> {
                    Toast.makeText(this, "Job published to feed!", Toast.LENGTH_SHORT).show();
                    clearJobForm();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to publish job: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private String getSelectedWorkDays() {
        List<String> days = new ArrayList<>();
        if (cbSun.isChecked()) days.add("Sun");
        if (cbMon.isChecked()) days.add("Mon");
        if (cbTue.isChecked()) days.add("Tue");
        if (cbWed.isChecked()) days.add("Wed");
        if (cbThu.isChecked()) days.add("Thu");
        if (cbFri.isChecked()) days.add("Fri");
        if (cbSat.isChecked()) days.add("Sat");
        return String.join(", ", days);
    }

    private String getSelectedShiftTimes() {
        List<String> shifts = new ArrayList<>();
        if (cbEmpMorning.isChecked()) shifts.add("Morning");
        if (cbEmpAfternoon.isChecked()) shifts.add("Afternoon");
        if (cbEmpEvening.isChecked()) shifts.add("Evening");
        return String.join(", ", shifts);
    }

    private void clearJobForm() {
        etEmployerJobTitle.setText("");
        etEmployerHourlyWage.setText("");
        etEmployerRequirements.setText("");
        cbSun.setChecked(false);
        cbMon.setChecked(false);
        cbTue.setChecked(false);
        cbWed.setChecked(false);
        cbThu.setChecked(false);
        cbFri.setChecked(false);
        cbSat.setChecked(false);
        cbEmpMorning.setChecked(false);
        cbEmpAfternoon.setChecked(false);
        cbEmpEvening.setChecked(false);
    }

    private void listenForIncomingRequests() {
        if (currentUser == null) {
            return;
        }

        requestsListener = db.collection("JobRequests")
                .whereEqualTo("employerId", currentUser.getUid())
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Toast.makeText(this, "Error listening for requests: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (value != null) {
                        requestList.clear();
                        for (QueryDocumentSnapshot doc : value) {
                            JobRequest req = doc.toObject(JobRequest.class);
                            req.setId(doc.getId());
                            requestList.add(req);
                        }

                        Collections.sort(requestList, (a, b) -> Long.compare(b.getTimestamp(), a.getTimestamp()));

                        requestAdapter.notifyDataSetChanged();
                        tvNoRequests.setVisibility(requestList.isEmpty() ? View.VISIBLE : View.GONE);
                    }
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (requestsListener != null) {
            requestsListener.remove();
        }
    }

    private void acceptJobRequest(JobRequest request) {
        if (request.getId() == null) {
            return;
        }

        db.collection("JobRequests").document(request.getId())
                .update("status", "accepted")
                .addOnSuccessListener(unused ->
                        Toast.makeText(this, "Applicant accepted!", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to update status: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}