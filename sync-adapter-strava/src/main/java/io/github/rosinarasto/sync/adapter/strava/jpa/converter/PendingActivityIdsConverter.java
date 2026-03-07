package io.github.rosinarasto.sync.adapter.strava.jpa.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stores a list of activity IDs as a comma-separated string.
 */
@Converter
public class PendingActivityIdsConverter implements AttributeConverter<List<Long>, String> {

    @Override
    public String convertToDatabaseColumn(List<Long> attribute) {
        if (attribute == null || attribute.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        for (Long id : attribute) {
            if (id == null) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(',');
            }
            sb.append(id);
        }
        return sb.toString();
    }

    @Override
    public List<Long> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return Collections.emptyList();
        }

        String[] parts = dbData.split(",");
        List<Long> result = new ArrayList<>(parts.length);

        for (String part : parts) {
            if (part == null) {
                continue;
            }
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            result.add(Long.parseLong(trimmed));
        }

        return List.copyOf(result);
    }
}
