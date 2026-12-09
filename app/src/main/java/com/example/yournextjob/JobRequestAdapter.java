package com.example.yournextjob;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class JobRequestAdapter extends RecyclerView.Adapter<JobRequestAdapter.RequestViewHolder> {

    public interface OnAcceptClickListener {
        void onAcceptClick(JobRequest request);
    }

    private final List<JobRequest> requestList;
    private final OnAcceptClickListener acceptClickListener;

    public JobRequestAdapter(List<JobRequest> requestList, OnAcceptClickListener acceptClickListener) {
        this.requestList = requestList;
        this.acceptClickListener = acceptClickListener;
    }

    @NonNull
    @Override
    public RequestViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_job_request, parent, false);
        return new RequestViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RequestViewHolder holder, int position) {
        JobRequest request = requestList.get(position);

        holder.tvRequestJobTitle.setText("Job: " + (request.getJobTitle() != null ? request.getJobTitle() : "Unknown"));
        holder.tvApplicantEmail.setText("Applicant: " + (request.getApplicantEmail() != null ? request.getApplicantEmail() : "Unknown"));
        holder.tvApplicantDetails.setText(request.getApplicantDetails() != null ? request.getApplicantDetails() : "");

        String status = request.getStatus() != null ? request.getStatus() : "pending";
        holder.tvRequestStatus.setText("Status: " + status.toUpperCase());

        if ("accepted".equalsIgnoreCase(status)) {
            holder.btnAcceptRequest.setEnabled(false);
            holder.btnAcceptRequest.setText("Accepted");
        } else {
            holder.btnAcceptRequest.setEnabled(true);
            holder.btnAcceptRequest.setText("Accept");
            holder.btnAcceptRequest.setOnClickListener(v -> {
                if (acceptClickListener != null) {
                    acceptClickListener.onAcceptClick(request);
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return requestList.size();
    }

    static class RequestViewHolder extends RecyclerView.ViewHolder {
        TextView tvRequestJobTitle;
        TextView tvApplicantEmail;
        TextView tvApplicantDetails;
        TextView tvRequestStatus;
        Button btnAcceptRequest;

        public RequestViewHolder(@NonNull View itemView) {
            super(itemView);
            tvRequestJobTitle = itemView.findViewById(R.id.tvRequestJobTitle);
            tvApplicantEmail = itemView.findViewById(R.id.tvApplicantEmail);
            tvApplicantDetails = itemView.findViewById(R.id.tvApplicantDetails);
            tvRequestStatus = itemView.findViewById(R.id.tvRequestStatus);
            btnAcceptRequest = itemView.findViewById(R.id.btnAcceptRequest);
        }
    }
}