package io.github.rosinarasto.sync.core.jpa.entity;

import io.github.rosinarasto.sync.core.model.SyncTaskType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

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

    public void clearManualOverrides() {
        this.overrideLookBackWindow = null;
        this.overrideIsUpdate = null;
    }
}
