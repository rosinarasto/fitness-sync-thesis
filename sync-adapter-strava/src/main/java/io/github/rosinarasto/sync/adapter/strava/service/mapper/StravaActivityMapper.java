package io.github.rosinarasto.sync.adapter.strava.service.mapper;

import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivityResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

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
        if (value == null || value.isBlank()) {
            return null;
        }
        return Instant.parse(value);
    }

    /**
     * Strava's {@code start_date_local} is typically returned as an ISO-8601 local datetime string.
     * Example: {@code 2020-01-01T10:15:30Z} or {@code 2020-01-01T10:15:30} depending on endpoint.
     */
    @Named("stringToLocalDateTime")
    static LocalDateTime stringToLocalDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            // If it contains an offset/Z, parse as Instant and drop zone -> LocalDateTime in UTC.
            if (value.endsWith("Z") || value.contains("+") || value.lastIndexOf('-') > "yyyy-MM-dd".length()) {
                return LocalDateTime.ofInstant(Instant.parse(value), java.time.ZoneOffset.UTC);
            }

            return LocalDateTime.parse(value);
        } catch (DateTimeParseException e) {
            // Keep mapper total: if parsing fails, treat it as missing.
            return null;
        }
    }
}
