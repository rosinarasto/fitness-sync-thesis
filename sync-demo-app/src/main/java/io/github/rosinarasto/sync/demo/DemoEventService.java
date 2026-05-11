package io.github.rosinarasto.sync.demo;

import org.springframework.stereotype.Service;

import java.time.Clock;

@Service
public class DemoEventService {

    private final Clock clock;
    private final DemoSyncEventRepository repository;

    public DemoEventService(Clock clock, DemoSyncEventRepository repository) {
        this.clock = clock;
        this.repository = repository;
    }

    public void record(String title, String body) {
        repository.save(new DemoSyncEventEntity(clock.instant(), title, body));
    }
}

