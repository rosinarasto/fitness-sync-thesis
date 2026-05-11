package io.github.rosinarasto.sync.demo;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "demo_weight")
public class DemoWeightEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long athleteId;

    private double kilograms;

    private Instant measuredAt;

    protected DemoWeightEntity() {
    }

    public DemoWeightEntity(Long athleteId, double kilograms, Instant measuredAt) {
        this.athleteId = athleteId;
        this.kilograms = kilograms;
        this.measuredAt = measuredAt;
    }

    public Long getId() {
        return id;
    }

    public Long getAthleteId() {
        return athleteId;
    }

    public double getKilograms() {
        return kilograms;
    }

    public Instant getMeasuredAt() {
        return measuredAt;
    }
}

