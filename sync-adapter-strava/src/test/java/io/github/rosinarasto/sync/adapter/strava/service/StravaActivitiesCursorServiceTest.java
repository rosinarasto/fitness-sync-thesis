package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaActivitiesCursorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StravaActivitiesCursorServiceTest {

    private static final Long DEFAULT_ATHLETE_ID = 123L;
    private static final Instant NOW = Instant.parse("2024-01-01T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    StravaActivitiesCursorRepository repository;

    private StravaActivitiesCursorService service;

    @BeforeEach
    void setUp() {
        service = new StravaActivitiesCursorService(repository, CLOCK);
    }

    @Test
    void getOrCreate_createsNewCursorWhenMissing() {
        when(repository.findWithPendingIdsByAthleteId(DEFAULT_ATHLETE_ID)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        StravaActivitiesCursorEntity created = service.getOrCreate(DEFAULT_ATHLETE_ID, 7, true);

        assertEquals(DEFAULT_ATHLETE_ID, created.getAthleteId());
        assertEquals(7, created.getDays());
        assertTrue(created.isUpdate());
        assertEquals(StravaActivitiesCursorPhase.LIST_IDS, created.getPhase());
        assertEquals(1, created.getNextPage());
        assertEquals(List.of(), created.getPendingIds());
        assertEquals(0, created.getPendingIndex());
        assertFalse(created.isLastPage());
        assertNull(created.getMaxStartDate());
        assertEquals(NOW, created.getCreatedAt());
        assertEquals(NOW, created.getUpdatedAt());
    }

    @Test
    void getOrCreate_resetsExistingCursorWhenDaysOrUpdateChange() {
        StravaActivitiesCursorEntity existing = getStravaActivitiesCursorEntity();

        when(repository.findWithPendingIdsByAthleteId(DEFAULT_ATHLETE_ID)).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        StravaActivitiesCursorEntity result = service.getOrCreate(DEFAULT_ATHLETE_ID, 7, true);

        // same instance, reset in-place
        assertEquals(existing, result);
        assertEquals(7, result.getDays());
        assertTrue(result.isUpdate());
        assertEquals(StravaActivitiesCursorPhase.LIST_IDS, result.getPhase());
        assertEquals(1, result.getNextPage());
        assertEquals(List.of(), result.getPendingIds());
        assertEquals(0, result.getPendingIndex());
        assertFalse(result.isLastPage());
        assertNull(result.getMaxStartDate());
        assertEquals(NOW, result.getUpdatedAt());
    }

    @Test
    void save_updatesUpdatedAt() {
        StravaActivitiesCursorEntity cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(DEFAULT_ATHLETE_ID);
        cursor.setUpdatedAt(Instant.parse("2023-01-01T00:00:00Z"));

        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.save(cursor);

        assertEquals(NOW, cursor.getUpdatedAt());
        verify(repository).save(cursor);
    }

    @Test
    void deleteAll_delegatesToRepository() {
        Collection<Long> ids = List.of(1L, 2L, 3L);

        service.deleteAll(ids);

        verify(repository).deleteAllByAthleteIdIn(ids);
    }

    private StravaActivitiesCursorEntity getStravaActivitiesCursorEntity() {
        StravaActivitiesCursorEntity existing = new StravaActivitiesCursorEntity();
        existing.setAthleteId(DEFAULT_ATHLETE_ID);
        existing.setDays(15);
        existing.setUpdate(false);
        existing.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        existing.setNextPage(5);
        existing.setPendingIds(List.of(1L, 2L));
        existing.setPendingIndex(1);
        existing.setLastPage(true);
        existing.setMaxStartDate(Instant.parse("2023-01-01T00:00:00Z"));
        existing.setCreatedAt(Instant.parse("2023-01-01T00:00:00Z"));
        existing.setUpdatedAt(Instant.parse("2023-01-01T00:00:00Z"));
        return existing;
    }
}
