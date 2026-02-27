package io.github.rosinarasto.sync.adapter.strava.service.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Class JsonMapper.
 */
@Service
public class JsonMapper {

    private final Logger logger = LoggerFactory.getLogger(JsonMapper.class);

    private final ObjectMapper objectMapper;

    public JsonMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Converts raw JSON into a typed object.
     *
     * @param json  raw JSON
     * @param clazz target type
     * @return parsed object, or empty when parsing fails
     */
    public <T> Optional<T> mapJsonToObject(String json, Class<T> clazz) {
        try {
            return Optional.of(objectMapper.readValue(json, clazz));
        } catch (JsonProcessingException e) {
            logger.error("Couldn't serialize json {}", json, e);
            return Optional.empty();
        }
    }

}
