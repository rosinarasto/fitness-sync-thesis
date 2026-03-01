package io.github.rosinarasto.sync.adapter.strava.service.mapper;

import io.github.rosinarasto.sync.adapter.strava.model.ActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivityResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.time.Instant;

/**
 * Maps Strava activity responses to internal DTOs.
 */
@Mapper(componentModel = "spring")
public interface StravaActivityMapper {

    @Mapping(target = "stravaId", source = "id")
    @Mapping(target = "startDate", source = "startDate", qualifiedByName = "stringToInstant")
    @Mapping(target = "calories", source = "calories", defaultValue = "0.0")
    ActivityDto toDto(StravaActivityResponse response);

    @Named("stringToInstant")
    static Instant stringToInstant(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Instant.parse(value);
    }
}
