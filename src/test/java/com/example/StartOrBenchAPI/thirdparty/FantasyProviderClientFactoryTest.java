package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.thirdparty.dto.ImportRequestDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedAccountDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedGameDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FantasyProviderClientFactoryTest {

    private static final class FakeClient implements FantasyProviderClient {
        @Override
        public String providerName() {
            return "sleeper";
        }

        @Override
        public ImportedAccountDto fetchAccount(ImportRequestDto request, int season) {
            return new ImportedAccountDto("sleeper-user", List.of());
        }

        @Override
        public List<ImportedGameDto> fetchSchedule(ImportRequestDto request, ImportedLeagueDto league) {
            return List.of();
        }
    }

    @Test
    void forProvider_noClientsRegistered_returnsEmpty() {
        FantasyProviderClientFactory factory = new FantasyProviderClientFactory(List.of());

        assertThat(factory.forProvider("sleeper")).isEmpty();
    }

    @Test
    void forProvider_matchingClientRegistered_returnsIt() {
        FakeClient client = new FakeClient();
        FantasyProviderClientFactory factory = new FantasyProviderClientFactory(List.of(client));

        assertThat(factory.forProvider("sleeper")).contains(client);
    }

    @Test
    void forProvider_unknownProvider_returnsEmpty() {
        FantasyProviderClientFactory factory = new FantasyProviderClientFactory(List.of(new FakeClient()));

        assertThat(factory.forProvider("espn")).isEmpty();
    }

    @Test
    void forProvider_matchIsExactOnLowercaseName() {
        // fantasy_leagues.provider is lowercase; callers lowercase user input before looking up
        FantasyProviderClientFactory factory = new FantasyProviderClientFactory(List.of(new FakeClient()));

        assertThat(factory.forProvider("SLEEPER")).isEmpty();
    }
}
