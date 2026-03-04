package io.github.rosinarasto.sync.adapter.strava.service.mapper;

import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivityResponse;
import io.github.rosinarasto.sync.adapter.strava.util.IsoDateTimes;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.time.LocalDateTime;
import java.time.Instant;

/**
 * Maps Strava activity responses to internal DTOs.
 */
@Mapper(componentModel = "spring")
public interface StravaActivityMapper {

    @Mapping(target = "stravaId", source = "id")
    @Mapping(target = "startDate", source = "startDate", qualifiedByName = "stringToInstant")
    @Mapping(target = "startDateLocal", source = "startDateLocal", qualifiedByName = "stringToLocalDateTime")
    @Mapping(target = "calories", source = "calories", defaultValue = "0.0")
    StravaActivityDto toDto(StravaActivityResponse response);

    @Named("stringToInstant")
    static Instant stringToInstant(String value) {
        return IsoDateTimes.parseInstantOrNull(value);
    }

    /**
     * Strava's {@code start_date_local} is typically returned as an ISO-8601 local datetime string.
     * Example: {@code 2020-01-01T10:15:30Z} or {@code 2020-01-01T10:15:30} depending on endpoint.
     */
    @Named("stringToLocalDateTime")
    static LocalDateTime stringToLocalDateTime(String value) {
        return IsoDateTimes.parseLocalDateTimeOrNull(value);
    }
}
