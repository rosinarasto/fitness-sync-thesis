package io.github.rosinarasto.sync.adapter.strava.service.mapper;

import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteDto;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaAthleteResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Maps Strava athlete profile response to internal athlete DTO.
 */
@Mapper(componentModel = "spring")
public interface StravaAthleteMapper {

    @Mapping(target = "id", source = "response.id")
    @Mapping(target = "firstName", source = "response.firstName")
    @Mapping(target = "lastName", source = "response.lastName")
    StravaAthleteDto toDto(StravaAthleteResponse response);
}
