package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class FantasyProviderClientFactoryTest {

    private static final class FakeClient implements FantasyProviderClient {
        @Override
        public String providerName() {
            return "SLEEPER";
        }

        @Override
        public Optional<ImportedLeagueDto> fetchLeague(String externalId, int season) {
            return Optional.empty();
        }
    }

    @Test
    void forProvider_noClientsRegistered_returnsEmpty() {
        FantasyProviderClientFactory factory = new FantasyProviderClientFactory(List.of());

        assertThat(factory.forProvider("SLEEPER")).isEmpty();
    }

    @Test
    void forProvider_matchingClientRegistered_returnsIt() {
        FakeClient client = new FakeClient();
        FantasyProviderClientFactory factory = new FantasyProviderClientFactory(List.of(client));

        assertThat(factory.forProvider("SLEEPER")).contains(client);
    }

    @Test
    void forProvider_unknownProvider_returnsEmpty() {
        FantasyProviderClientFactory factory = new FantasyProviderClientFactory(List.of(new FakeClient()));

        assertThat(factory.forProvider("ESPN")).isEmpty();
    }
}
