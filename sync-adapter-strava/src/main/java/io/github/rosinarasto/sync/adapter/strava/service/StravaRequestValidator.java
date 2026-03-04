package io.github.rosinarasto.sync.adapter.strava.service;

import org.springframework.stereotype.Component;

@Component
public class StravaRequestValidator {

    public void validateDays(int days) {
        if (days <= 0) {
            throw new IllegalArgumentException("Days must be a positive number.");
        }
    }

    public void validatePageNumber(int pageNumber) {
        if (pageNumber <= 0) {
            throw new IllegalArgumentException("Page number must be a positive number.");
        }
    }

    public void validateActivityId(Long activityId) {
        if (activityId == null) {
            throw new IllegalArgumentException("Activity ID must be provided.");
        }
    }
}