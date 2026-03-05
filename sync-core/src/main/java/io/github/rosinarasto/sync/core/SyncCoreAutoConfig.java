package io.github.rosinarasto.sync.core;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.context.annotation.Import;

@AutoConfiguration
@AutoConfigurationPackage
@Import(SyncCoreBeansConfiguration.class)
public class SyncCoreAutoConfig {
}
