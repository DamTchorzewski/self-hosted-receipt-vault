package pl.damreboot.ownledger.spaces.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * What a new account's first space starts with.
 *
 * @param currency ISO 4217 code amounts default to ({@code OWNLEDGER_CURRENCY})
 */
@ConfigurationProperties("ownledger.spaces")
record SpaceDefaults(
        @DefaultValue("Home") String name,
        @DefaultValue("PLN") String currency) {}
