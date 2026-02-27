package io.github.rosinarasto.sync.core.jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;

/**
 * JPA entity representing activities sync config.
 */
@Entity
@Table(name = "activities_sync_config")
public class ActivitiesSyncConfigEntity {

    @Id
    @Column(name = "subject_id")
    private String subjectId;

    private int days = 15;

    @Column(name = "is_update", nullable = false)
    private boolean isUpdate = false;

    private Instant fetchedUntil;

    protected ActivitiesSyncConfigEntity() {
    }

    public ActivitiesSyncConfigEntity(String subjectId) {
        this.subjectId = subjectId;
    }

    public String getSubjectId() {
        return subjectId;
    }

    public int getDays() {
        return days;
    }

    public Instant getFetchedUntil() {
        return fetchedUntil;
    }

    public boolean isUpdate() {
        return isUpdate;
    }

    public void setDays(int days) {
        this.days = days;
    }

    public void setUpdate(boolean update) {
        isUpdate = update;
    }

    public void setFetchedUntil(Instant fetchedUntil) {
        this.fetchedUntil = fetchedUntil;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        ActivitiesSyncConfigEntity that = (ActivitiesSyncConfigEntity) o;
        return days == that.days &&
                isUpdate == that.isUpdate &&
                Objects.equals(fetchedUntil, that.fetchedUntil) &&
                Objects.equals(subjectId, that.subjectId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(subjectId, fetchedUntil, days, isUpdate);
    }

    @Override
    public String toString() {
        return "ActivitySyncConfigEntity{" +
                "subjectId=" + subjectId +
                ", fetchedUntil=" + fetchedUntil +
                ", days=" + days +
                ", update=" + isUpdate +
                '}';
    }
}
