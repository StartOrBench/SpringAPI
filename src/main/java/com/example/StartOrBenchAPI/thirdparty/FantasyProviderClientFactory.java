package com.example.StartOrBenchAPI.thirdparty;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Resolves the right FantasyProviderClient for a given provider string (e.g. "sleeper", matching
 * fantasy_leagues.provider). Adding a new provider is writing one new @Component implementing
 * FantasyProviderClient — Spring collects every implementation into the List this class is
 * constructed with automatically, so nothing here needs to change.
 */
@Component
public class FantasyProviderClientFactory {

    private final Map<String, FantasyProviderClient> clientsByProvider;

    public FantasyProviderClientFactory(List<FantasyProviderClient> clients) {
        this.clientsByProvider = clients.stream()
                .collect(Collectors.toMap(FantasyProviderClient::providerName, Function.identity()));
    }

    public Optional<FantasyProviderClient> forProvider(String provider) {
        return Optional.ofNullable(clientsByProvider.get(provider));
    }
}
