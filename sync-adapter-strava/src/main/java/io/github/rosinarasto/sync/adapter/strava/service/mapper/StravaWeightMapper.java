package io.github.rosinarasto.sync.adapter.strava.service.mapper;

import io.github.rosinarasto.sync.adapter.strava.model.StravaAthleteResponse;
import io.github.rosinarasto.sync.adapter.strava.model.StravaAthleteWeightDto;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Maps Strava athlete profile response to internal weight DTO.
 */
@Mapper(componentModel = "spring")
public interface StravaWeightMapper {

    @Mapping(target = "athleteId", source = "athleteId")
    @Mapping(target = "weight", source = "response.weight")
    @Mapping(target = "date", expression = "java(LocalDate.now(clock))")
    StravaAthleteWeightDto toDto(String athleteId, StravaAthleteResponse response, @Context Clock clock);
}
