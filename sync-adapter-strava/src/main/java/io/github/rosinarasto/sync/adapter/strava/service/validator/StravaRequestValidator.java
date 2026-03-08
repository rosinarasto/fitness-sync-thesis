package io.github.rosinarasto.sync.adapter.strava.service.validator;

import io.github.rosinarasto.sync.core.util.Validation;

public class StravaRequestValidator {

    public void validateDays(int days) {
        Validation.requirePositive(days, "Days must be a positive number.");
    }

    public void validatePageNumber(int pageNumber) {
        Validation.requirePositive(pageNumber, "Page number must be a positive number.");
    }

    public void validateActivityId(Long activityId) {
        Validation.requireNonNull(activityId, "Activity ID must be provided.");
        Validation.requirePositive(activityId, "Activity ID must be a positive number.");
    }
}