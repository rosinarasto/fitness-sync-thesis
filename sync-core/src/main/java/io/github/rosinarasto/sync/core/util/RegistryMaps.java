package io.github.rosinarasto.sync.core.util;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Small helper for building keyed registry maps from Spring-injected lists.
 */
public final class RegistryMaps {

    private RegistryMaps() {
    }

    /**
     * Builds an unmodifiable map of values keyed by the provided key extractor.
     *
     * @param values list of values (typically injected by Spring)
     * @param keyExtractor function extracting the map key from a value
     * @param duplicateMessage function producing the exception message when a duplicate key is detected
     * @return unmodifiable map of values
     * @throws IllegalStateException when two values produce the same key
     */
    public static <K, V> Map<K, V> toUnmodifiableMap(List<V> values, Function<V, K> keyExtractor, Function<V, String> duplicateMessage) {
        return values.stream()
                .collect(Collectors.toUnmodifiableMap(
                        keyExtractor,
                        Function.identity(),
                        (a, b) -> {
                            throw new IllegalStateException(duplicateMessage.apply(a));
                        }
                ));
    }
}
