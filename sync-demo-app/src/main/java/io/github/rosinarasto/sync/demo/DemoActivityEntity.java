package io.github.rosinarasto.sync.demo;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "demo_activity")
public class DemoActivityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long athleteId;

    private String externalId;

    private String name;

    private double distanceKm;

    private Instant startedAt;

    protected DemoActivityEntity() {
    }

    public DemoActivityEntity(Long athleteId, String externalId, String name, double distanceKm, Instant startedAt) {
        this.athleteId = athleteId;
        this.externalId = externalId;
        this.name = name;
        this.distanceKm = distanceKm;
        this.startedAt = startedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getAthleteId() {
        return athleteId;
    }

    public String getExternalId() {
        return externalId;
    }

    public String getName() {
        return name;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public Instant getStartedAt() {
        return startedAt;
    }
}

