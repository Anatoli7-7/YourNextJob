package com.example.yournextjob;

public class JobPost {

    private String id;
    private String employerId;
    private String title;
    private String requirements;
    private String hourlyWage;
    private String workDays;
    private String shiftTime;

    // Empty constructor required for Firestore deserialization
    public JobPost() {
    }

    public JobPost(String id, String employerId, String title, String requirements,
                   String hourlyWage, String workDays, String shiftTime) {
        this.id = id;
        this.employerId = employerId;
        this.title = title;
        this.requirements = requirements;
        this.hourlyWage = hourlyWage;
        this.workDays = workDays;
        this.shiftTime = shiftTime;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getEmployerId() {
        return employerId;
    }

    public void setEmployerId(String employerId) {
        this.employerId = employerId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getRequirements() {
        return requirements;
    }

    public void setRequirements(String requirements) {
        this.requirements = requirements;
    }

    public String getHourlyWage() {
        return hourlyWage;
    }

    public void setHourlyWage(String hourlyWage) {
        this.hourlyWage = hourlyWage;
    }

    public String getWorkDays() {
        return workDays;
    }

    public void setWorkDays(String workDays) {
        this.workDays = workDays;
    }

    public String getShiftTime() {
        return shiftTime;
    }

    public void setShiftTime(String shiftTime) {
        this.shiftTime = shiftTime;
    }
}