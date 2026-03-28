package io.github.rosinarasto.sync.adapter.strava.service.validator;

import io.github.rosinarasto.sync.core.util.Validation;

import java.time.Duration;

public class StravaRequestValidator {

    public void validateLookBackWindow(Duration lookBackWindow) {
        Validation.requireNonNull(lookBackWindow, "Look-back window must be provided.");
        if (lookBackWindow.isZero() || lookBackWindow.isNegative()) {
            throw new IllegalArgumentException("Look-back window must be a positive duration.");
        }
    }

    public void validatePageNumber(int pageNumber) {
        Validation.requirePositive(pageNumber, "Page number must be a positive number.");
    }

    public void validateActivityId(Long activityId) {
        Validation.requireNonNull(activityId, "Activity ID must be provided.");
        Validation.requirePositive(activityId, "Activity ID must be a positive number.");
    }
}