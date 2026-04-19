package io.github.rosinarasto.sync.core.jpa.entity;

import io.github.rosinarasto.sync.core.model.SyncTaskType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.Transient;

import java.time.Duration;
import java.time.Instant;

/**
 * Sync task status entity for the {@link SyncTaskType#ACTIVITIES} task type.
 */
@Entity
@DiscriminatorValue("ACTIVITIES")
public class ActivitiesSyncTaskStatusEntity extends SyncTaskStatusBaseEntity {

    @Column(name = "override_look_back_window")
    private Duration overrideLookBackWindow;

    @Column(name = "override_is_update")
    private Boolean overrideIsUpdate;

    @Column(name = "fetched_until")
    private Instant fetchedUntil;

    @Column(name = "last_discovery_at")
    private Instant lastDiscoveryAt;

    @Column(name = "consecutive_empty_discoveries")
    private int consecutiveEmptyDiscoveries = 0;

    @Transient
    private Instant nextBlockedUntilHint;

    @Transient
    private Integer nextPriorityBoostHint;

    protected ActivitiesSyncTaskStatusEntity() {
    }

    public ActivitiesSyncTaskStatusEntity(Long athleteId) {
        super(athleteId, SyncTaskType.ACTIVITIES);
    }

    public Duration getOverrideLookBackWindow() {
        return overrideLookBackWindow;
    }

    public void setOverrideLookBackWindow(Duration overrideLookBackWindow) {
        this.overrideLookBackWindow = overrideLookBackWindow;
    }

    public Boolean getOverrideIsUpdate() {
        return overrideIsUpdate;
    }

    public void setOverrideIsUpdate(Boolean overrideIsUpdate) {
        this.overrideIsUpdate = overrideIsUpdate;
    }

    public Instant getFetchedUntil() {
        return fetchedUntil;
    }

    public void setFetchedUntil(Instant fetchedUntil) {
        this.fetchedUntil = fetchedUntil;
    }

    public Instant getLastDiscoveryAt() {
        return lastDiscoveryAt;
    }

    public void setLastDiscoveryAt(Instant lastDiscoveryAt) {
        this.lastDiscoveryAt = lastDiscoveryAt;
    }

    public int getConsecutiveEmptyDiscoveries() {
        return consecutiveEmptyDiscoveries;
    }

    public void setConsecutiveEmptyDiscoveries(int consecutiveEmptyDiscoveries) {
        this.consecutiveEmptyDiscoveries = consecutiveEmptyDiscoveries;
    }

    public Instant getNextBlockedUntilHint() {
        return nextBlockedUntilHint;
    }

    public void setNextBlockedUntilHint(Instant nextBlockedUntilHint) {
        this.nextBlockedUntilHint = nextBlockedUntilHint;
    }

    public Integer getNextPriorityBoostHint() {
        return nextPriorityBoostHint;
    }

    public void setNextPriorityBoostHint(Integer nextPriorityBoostHint) {
        this.nextPriorityBoostHint = nextPriorityBoostHint;
    }

    public void markDiscoveryFoundData(Instant discoveredAt) {
        this.lastDiscoveryAt = discoveredAt;
        this.consecutiveEmptyDiscoveries = 0;
        this.nextBlockedUntilHint = null;
    }

    public void markDiscoveryEmpty(Instant discoveredAt, Instant blockedUntilHint) {
        this.lastDiscoveryAt = discoveredAt;
        this.consecutiveEmptyDiscoveries++;
        this.nextBlockedUntilHint = blockedUntilHint;
    }

    public void clearNextBlockedUntilHint() {
        this.nextBlockedUntilHint = null;
    }

    public void clearNextPriorityBoostHint() {
        this.nextPriorityBoostHint = null;
    }

    public void resetDiscoveryBackoff() {
        this.consecutiveEmptyDiscoveries = 0;
        this.nextBlockedUntilHint = null;
        this.nextPriorityBoostHint = null;
    }

    public void clearManualOverrides() {
        this.overrideLookBackWindow = null;
        this.overrideIsUpdate = null;
    }
}
