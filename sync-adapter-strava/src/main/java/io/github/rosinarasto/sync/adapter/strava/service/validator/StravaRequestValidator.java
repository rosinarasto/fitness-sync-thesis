package io.github.rosinarasto.sync.adapter.strava.service.validator;

import org.springframework.stereotype.Component;

@Component
public class StravaRequestValidator {

    public void validateDays(int days) {
        validatePositive(days, "Days must be a positive number.");
    }

    public void validatePageNumber(int pageNumber) {
        validatePositive(pageNumber, "Page number must be a positive number.");
    }

    public void validateActivityId(Long activityId) {
        validateRequired(activityId, "Activity ID must be provided.");
        validatePositive(activityId, "Activity ID must be a positive number.");
    }

    private void validateRequired(Object value, String message) {
        if (value == null) {
            throw new IllegalArgumentException(message);
        }
    }

    private void validatePositive(long value, String message) {
        if (value <= 0) {
            throw new IllegalArgumentException(message);
        }
    }
}