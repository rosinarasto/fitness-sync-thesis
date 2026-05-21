package io.github.rosinarasto.sync.demo;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "demo_sync_event")
public class DemoSyncEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Instant occurredAt;

    private String title;

    private String body;

    protected DemoSyncEventEntity() {
    }

    public DemoSyncEventEntity(Instant occurredAt, String title, String body) {
        this.occurredAt = occurredAt;
        this.title = title;
        this.body = body;
    }

    public Long getId() {
        return id;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }
}

