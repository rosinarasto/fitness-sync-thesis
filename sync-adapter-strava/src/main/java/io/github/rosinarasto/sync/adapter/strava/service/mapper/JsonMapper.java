package io.github.rosinarasto.sync.adapter.strava.service.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.rosinarasto.sync.adapter.strava.util.BodyTruncator;
import io.github.rosinarasto.sync.core.exception.PermanentApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Class JsonMapper.
 */
public class JsonMapper {

    private static final Logger log = LoggerFactory.getLogger(JsonMapper.class);

    private final ObjectMapper objectMapper;

    public JsonMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Converts raw JSON into a typed object.
     *
     * @param json  raw JSON
     * @param clazz target type
     * @return parsed object
     */
    public <T> T mapJsonToObject(String json, Class<T> clazz) {
        try {
            return objectMapper.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            String jsonSnippet = BodyTruncator.truncate(json);
            log.error("Failed to deserialize JSON into {}. body={}", clazz.getSimpleName(), jsonSnippet, e);
            throw new PermanentApiException(
                    "Failed to deserialize Strava response into " + clazz.getSimpleName() + ", body: " + jsonSnippet,
                    e
            );
        }
    }

}
