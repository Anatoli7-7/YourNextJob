package com.example.yournextjob;

public class JobRequest {

    private String id;
    private String jobId;
    private String jobTitle;
    private String employerId;
    private String applicantId;
    private String applicantEmail;
    private String applicantDetails;
    private String status;
    private long timestamp;

    // Empty constructor required for Firestore deserialization
    public JobRequest() {
    }

    public JobRequest(String id, String jobId, String jobTitle, String employerId,
                      String applicantId, String applicantEmail, String applicantDetails,
                      String status, long timestamp) {
        this.id = id;
        this.jobId = jobId;
        this.jobTitle = jobTitle;
        this.employerId = employerId;
        this.applicantId = applicantId;
        this.applicantEmail = applicantEmail;
        this.applicantDetails = applicantDetails;
        this.status = status;
        this.timestamp = timestamp;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getJobId() {
        return jobId;
    }

    public void setJobId(String jobId) {
        this.jobId = jobId;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public String getEmployerId() {
        return employerId;
    }

    public void setEmployerId(String employerId) {
        this.employerId = employerId;
    }

    public String getApplicantId() {
        return applicantId;
    }

    public void setApplicantId(String applicantId) {
        this.applicantId = applicantId;
    }

    public String getApplicantEmail() {
        return applicantEmail;
    }

    public void setApplicantEmail(String applicantEmail) {
        this.applicantEmail = applicantEmail;
    }

    public String getApplicantDetails() {
        return applicantDetails;
    }

    public void setApplicantDetails(String applicantDetails) {
        this.applicantDetails = applicantDetails;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}