package io.github.rosinarasto.sync.demo;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "demo_athlete")
public class DemoAthleteEntity {

    @Id
    private Long athleteId;

    private String displayName;

    private int remainingActivityBacklog;

    private long nextActivitySequence;

    private double currentWeightKg;

    private boolean failNextActivities;

    private boolean failNextWeight;

    protected DemoAthleteEntity() {
    }

    public DemoAthleteEntity(Long athleteId, String displayName, int remainingActivityBacklog, double currentWeightKg) {
        this.athleteId = athleteId;
        this.displayName = displayName;
        this.remainingActivityBacklog = remainingActivityBacklog;
        this.currentWeightKg = currentWeightKg;
        this.nextActivitySequence = 1;
    }

    public Long getAthleteId() {
        return athleteId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getRemainingActivityBacklog() {
        return remainingActivityBacklog;
    }

    public void setRemainingActivityBacklog(int remainingActivityBacklog) {
        this.remainingActivityBacklog = remainingActivityBacklog;
    }

    public long getNextActivitySequence() {
        return nextActivitySequence;
    }

    public void setNextActivitySequence(long nextActivitySequence) {
        this.nextActivitySequence = nextActivitySequence;
    }

    public double getCurrentWeightKg() {
        return currentWeightKg;
    }

    public void setCurrentWeightKg(double currentWeightKg) {
        this.currentWeightKg = currentWeightKg;
    }

    public boolean isFailNextActivities() {
        return failNextActivities;
    }

    public void setFailNextActivities(boolean failNextActivities) {
        this.failNextActivities = failNextActivities;
    }

    public boolean isFailNextWeight() {
        return failNextWeight;
    }

    public void setFailNextWeight(boolean failNextWeight) {
        this.failNextWeight = failNextWeight;
    }
}

