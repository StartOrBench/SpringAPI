package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.fantasy.schedule.ImportedScheduleService;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.FinalScoreDto;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.SchedulePairingDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportRequestDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportResultDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedAccountDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedGameDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedRosterPlayerDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedTeamDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ResolvedPlayerId;
import com.example.StartOrBenchAPI.users.UserRepository;
import com.example.StartOrBenchAPI.users.dto.ProviderAccountDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ThirdPartyImportServiceTest {

    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final int SEASON = 2026;

    @Mock private FantasyProviderClient sleeperClient;
    @Mock private FantasyProviderClient espnClient;
    @Mock private UserRepository userRepo;
    @Mock private ThirdPartyImportRepository importRepo;
    @Mock private ImportedScheduleService scheduleService;

    private ThirdPartyImportService service;

    @BeforeEach
    void setUp() {
        when(sleeperClient.providerName()).thenReturn("sleeper");
        when(espnClient.providerName()).thenReturn("espn");
        when(userRepo.findProviderAccount(USER_ID)).thenReturn(Optional.of(new ProviderAccountDto(null, null, null)));
        when(userRepo.updateSleeperUsername(any(), anyString())).thenReturn(true);
        when(userRepo.updateEspnCredentials(any(), anyString(), anyString())).thenReturn(true);
        service = new ThirdPartyImportService(
                new FantasyProviderClientFactory(List.of(sleeperClient, espnClient)), userRepo, importRepo, scheduleService, SEASON);
    }

    private static ImportedLeagueDto league(long externalId, String... playerIds) {
        List<ImportedRosterPlayerDto> roster = java.util.Arrays.stream(playerIds)
                .map(id -> new ImportedRosterPlayerDto(id, true)).toList();
        return new ImportedLeagueDto(externalId, "League " + externalId, SEASON, 15, 1, 1, 0L, null,
                List.of(new ImportedTeamDto(1, "me", "Mine", "me", 0, 0, BigDecimal.ZERO, roster)));
    }

    private static ImportRequestDto sleeper(String username) {
        return new ImportRequestDto("sleeper", username, null, null, null);
    }

    private static ImportRequestDto espn(Long leagueId, String swid, String s2) {
        return new ImportRequestDto("espn", null, leagueId, swid, s2);
    }

    // --- provider resolution + validation ---

    @Test
    void importAccount_unknownProvider_throwsIllegalArgument() {
        assertThatThrownBy(() -> service.importAccount(USER_ID, new ImportRequestDto("yahoo", "x", null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(importRepo);
    }

    @Test
    void importAccount_providerIsCaseInsensitive() {
        when(sleeperClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("me", List.of()));

        service.importAccount(USER_ID, new ImportRequestDto(" Sleeper ", "zang173", null, null, null));

        verify(sleeperClient).fetchAccount(any(), eq(SEASON));
    }

    @Test
    void importAccount_sleeperWithoutUsernameOrSavedOne_throwsIllegalArgument() {
        assertThatThrownBy(() -> service.importAccount(USER_ID, sleeper(null)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(sleeperClient, never()).fetchAccount(any(), any(Integer.class));
    }

    @Test
    void importAccount_espnWithoutLeagueId_throwsEvenWhenCookiesAreSaved() {
        when(userRepo.findProviderAccount(USER_ID)).thenReturn(Optional.of(new ProviderAccountDto(null, "SWID", "s2")));

        assertThatThrownBy(() -> service.importAccount(USER_ID, espn(null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(espnClient, never()).fetchAccount(any(), any(Integer.class));
    }

    @Test
    void importAccount_espnWithoutCookiesOrSavedOnes_throwsIllegalArgument() {
        assertThatThrownBy(() -> service.importAccount(USER_ID, espn(123L, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // --- filling from the saved profile ---

    @Test
    void importAccount_blankSleeperUsername_isFilledFromProfile() {
        when(userRepo.findProviderAccount(USER_ID)).thenReturn(Optional.of(new ProviderAccountDto("zang173", null, null)));
        when(sleeperClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("me", List.of()));

        service.importAccount(USER_ID, sleeper(" "));

        ArgumentCaptor<ImportRequestDto> sent = ArgumentCaptor.forClass(ImportRequestDto.class);
        verify(sleeperClient).fetchAccount(sent.capture(), eq(SEASON));
        assertThat(sent.getValue().sleeperUsername()).isEqualTo("zang173");
    }

    @Test
    void importAccount_espnCookiesAreFilledFromProfile_leagueIdComesFromRequest() {
        when(userRepo.findProviderAccount(USER_ID)).thenReturn(Optional.of(new ProviderAccountDto(null, "SAVED-SWID", "saved-s2")));
        when(espnClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("SAVED-SWID", List.of()));

        service.importAccount(USER_ID, espn(886531664L, null, null));

        ArgumentCaptor<ImportRequestDto> sent = ArgumentCaptor.forClass(ImportRequestDto.class);
        verify(espnClient).fetchAccount(sent.capture(), eq(SEASON));
        assertThat(sent.getValue().espnLeagueId()).isEqualTo(886531664L);
        assertThat(sent.getValue().swid()).isEqualTo("SAVED-SWID");
        assertThat(sent.getValue().espnS2()).isEqualTo("saved-s2");
    }

    @Test
    void importAccount_requestValuesWinOverSavedOnes() {
        when(userRepo.findProviderAccount(USER_ID)).thenReturn(Optional.of(new ProviderAccountDto("old_name", null, null)));
        when(sleeperClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("me", List.of()));

        service.importAccount(USER_ID, sleeper("new_name"));

        ArgumentCaptor<ImportRequestDto> sent = ArgumentCaptor.forClass(ImportRequestDto.class);
        verify(sleeperClient).fetchAccount(sent.capture(), eq(SEASON));
        assertThat(sent.getValue().sleeperUsername()).isEqualTo("new_name");
    }

    // --- saving to the profile ---

    @Test
    void importAccount_sleeper_savesLowercasedUsernameAfterFetch() {
        when(sleeperClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("me", List.of()));

        service.importAccount(USER_ID, sleeper(" Zang173 "));

        InOrder order = inOrder(sleeperClient, userRepo);
        order.verify(sleeperClient).fetchAccount(any(), eq(SEASON));
        order.verify(userRepo).updateSleeperUsername(USER_ID, "zang173");
    }

    @Test
    void importAccount_espn_savesNormalizedSwidAndTrimmedS2() {
        when(espnClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("ABC-DEF", List.of()));

        service.importAccount(USER_ID, espn(123L, "{abc-def}", " s2cookie "));

        verify(userRepo).updateEspnCredentials(USER_ID, "ABC-DEF", "s2cookie");
    }

    @Test
    void importAccount_fetchFails_savesNothing() {
        when(sleeperClient.fetchAccount(any(), eq(SEASON))).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "no such user"));

        assertThatThrownBy(() -> service.importAccount(USER_ID, sleeper("nobody")))
                .isInstanceOf(ResponseStatusException.class);
        verify(userRepo, never()).updateSleeperUsername(any(), anyString());
        verifyNoInteractions(importRepo);
    }

    @Test
    void importAccount_accountLinkedByAnotherUser_throwsDuplicateKey() {
        when(sleeperClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("me", List.of(league(1L))));
        when(userRepo.updateSleeperUsername(USER_ID, "zang173")).thenThrow(new DuplicateKeyException("uq"));

        assertThatThrownBy(() -> service.importAccount(USER_ID, sleeper("zang173")))
                .isInstanceOf(DuplicateKeyException.class);
        verifyNoInteractions(importRepo);
    }

    // --- importing leagues ---

    @Test
    @SuppressWarnings("unchecked")
    void importAccount_resolvesPlayersOnceAcrossAllLeagues() {
        when(sleeperClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("me",
                List.of(league(1L, "4046", "DAL"), league(2L, "4046", "6794"))));
        Map<String, ResolvedPlayerId> resolved = Map.of("4046", new ResolvedPlayerId(UUID.randomUUID(), null));
        when(importRepo.resolvePlayers(eq("sleeper"), any())).thenReturn(resolved);

        service.importAccount(USER_ID, sleeper("zang173"));

        ArgumentCaptor<Collection<String>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(importRepo, times(1)).resolvePlayers(eq("sleeper"), ids.capture());
        assertThat(ids.getValue()).containsExactlyInAnyOrder("4046", "DAL", "6794");
        verify(importRepo).importLeague(eq(USER_ID), eq("sleeper"), eq("me"), eq(league(1L, "4046", "DAL")), eq(resolved));
        verify(importRepo).importLeague(eq(USER_ID), eq("sleeper"), eq("me"), eq(league(2L, "4046", "6794")), eq(resolved));
    }

    @Test
    void importAccount_oneLeagueFailsToWrite_isSkippedAndTheRestImport() {
        when(sleeperClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("me",
                List.of(league(1L), league(2L), league(3L))));
        when(importRepo.resolvePlayers(anyString(), any())).thenReturn(Map.of());
        when(importRepo.importLeague(any(), anyString(), anyString(), eq(league(2L)), anyMap()))
                .thenThrow(new RuntimeException("constraint violation"));

        ImportResultDto result = service.importAccount(USER_ID, sleeper("zang173"));

        assertThat(result).isEqualTo(new ImportResultDto(2, 1));
        verify(importRepo).importLeague(any(), anyString(), anyString(), eq(league(3L)), anyMap());
    }

    @Test
    void importAccount_noLeagues_savesProfileAndImportsNothing() {
        when(sleeperClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("me", List.of()));

        ImportResultDto result = service.importAccount(USER_ID, sleeper("zang173"));

        assertThat(result).isEqualTo(new ImportResultDto(0, 0));
        verify(userRepo).updateSleeperUsername(USER_ID, "zang173");
        verify(importRepo, never()).importLeague(any(), anyString(), anyString(), any(), anyMap());
    }

    @Test
    void importAccount_usesConfiguredSeason() {
        ThirdPartyImportService nextYear = new ThirdPartyImportService(
                new FantasyProviderClientFactory(List.of(sleeperClient)), userRepo, importRepo, scheduleService, 2027);
        when(sleeperClient.fetchAccount(any(), eq(2027))).thenReturn(new ImportedAccountDto("me", List.of()));

        nextYear.importAccount(USER_ID, sleeper("zang173"));

        verify(sleeperClient).fetchAccount(any(), eq(2027));
    }

    // --- schedule ---

    private static final UUID TEAM_1 = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID TEAM_2 = UUID.fromString("00000000-0000-0000-0000-0000000000a2");

    private ImportedLeagueDto importOneSleeperLeague(List<ImportedGameDto> games) {
        ImportedLeagueDto league = league(42L);
        when(sleeperClient.fetchAccount(any(), eq(SEASON))).thenReturn(new ImportedAccountDto("me", List.of(league)));
        when(importRepo.importLeague(any(), anyString(), anyString(), any(), anyMap())).thenReturn(7L);
        when(sleeperClient.fetchSchedule(any(), eq(league))).thenReturn(games);
        when(importRepo.teamIdsByProviderId(7L)).thenReturn(Map.of(1, TEAM_1, 2, TEAM_2));
        return league;
    }

    @Test
    void importAccount_storesTheLeaguesPairingsUnderOurTeamIds() {
        importOneSleeperLeague(List.of(new ImportedGameDto(1, 1, 2, 0, 0.0, false),
                new ImportedGameDto(2, 2, null, 0, null, false),
                new ImportedGameDto(3, 1, 99, 0, 0.0, false)));     // team 99 wasn't imported (no owner)

        service.importAccount(USER_ID, sleeper("zang173"));

        verify(scheduleService).replacePairings(List.of(
                new SchedulePairingDto(7L, SEASON, 1, TEAM_1, TEAM_2),
                new SchedulePairingDto(7L, SEASON, 2, TEAM_2, null)));
    }

    @Test
    void importAccount_recordsTheFinishedGamesScores() {
        importOneSleeperLeague(List.of(new ImportedGameDto(1, 1, 2, 120.5, 99.25, true),
                new ImportedGameDto(2, 2, null, 101.2, null, true),
                new ImportedGameDto(3, 1, 2, 12.0, 3.5, false)));        // in progress: left to the live job

        service.importAccount(USER_ID, sleeper("zang173"));

        verify(scheduleService).recordFinals(7L, SEASON, List.of(
                new FinalScoreDto(1, TEAM_1, new BigDecimal("120.5"), new BigDecimal("99.25")),
                new FinalScoreDto(2, TEAM_2, new BigDecimal("101.2"), null)));
    }

    @Test
    void importAccount_scheduleFailure_stillImportsTheLeague() {
        importOneSleeperLeague(List.of(new ImportedGameDto(1, 1, 2, 0, 0.0, false)));
        when(scheduleService.replacePairings(anyList())).thenThrow(new IllegalArgumentException("bad pairing"));

        assertThat(service.importAccount(USER_ID, sleeper("zang173"))).isEqualTo(new ImportResultDto(1, 0));
    }

    @Test
    void importAccount_providerScheduleDown_stillImportsTheLeague() {
        ImportedLeagueDto league = importOneSleeperLeague(List.of());
        when(sleeperClient.fetchSchedule(any(), eq(league)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Sleeper down"));

        assertThat(service.importAccount(USER_ID, sleeper("zang173"))).isEqualTo(new ImportResultDto(1, 0));
        verifyNoInteractions(scheduleService);
    }
}
