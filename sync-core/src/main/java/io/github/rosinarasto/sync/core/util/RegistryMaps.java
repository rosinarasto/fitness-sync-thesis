package io.github.rosinarasto.sync.core.util;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class RegistryMaps {

    private RegistryMaps() {
    }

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
