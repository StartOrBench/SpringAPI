package com.example.StartOrBenchAPI.fantasy.invites;

import com.example.StartOrBenchAPI.fantasy.draft.DraftRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.invites.dto.LeagueInviteDto;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.JoinPolicy;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.Visibility;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.users.UserRepository;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import com.example.StartOrBenchAPI.users.dto.UserRefDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeagueInviteServiceTest {

    @Mock private LeagueInviteRepository inviteRepo;
    @Mock private FantasyLeagueRepository leagueRepo;
    @Mock private TeamInfoRepository teamInfoRepo;
    @Mock private UserRepository userRepo;
    @Mock private LeagueEventRepository eventRepo;
    @Mock private DraftRepository draftRepo;

    private LeagueInviteService service;

    private static final Long LEAGUE = 7L;
    private static final UUID COMMISSIONER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID INVITEE = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID STRANGER = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID INVITE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    @BeforeEach
    void setUp() {
        service = new LeagueInviteService(inviteRepo, leagueRepo, teamInfoRepo, userRepo, eventRepo, draftRepo);
    }

    private FantasyLeagueDto league(String provider, int numTeams) {
        return new FantasyLeagueDto(LEAGUE, null, provider, COMMISSIONER, 2026, "Test League", Visibility.PRIVATE,
                JoinPolicy.COMMISSIONER_INVITE, 15, numTeams, null, null, null, NOW, NOW);
    }

    private LeagueInviteDto invite(InviteStatus status) {
        return new LeagueInviteDto(INVITE, LEAGUE, INVITEE, "bob", COMMISSIONER, status, OffsetDateTime.now(), null);
    }

    private UserDto commissionerUser() {
        return new UserDto(COMMISSIONER, "c@x.com", "C", "C", "carol", "hash", NOW, NOW);
    }

    private void assertStatus(Throwable t, HttpStatus expected) {
        assertThat(t).isInstanceOf(ResponseStatusException.class);
        assertThat(((ResponseStatusException) t).getStatusCode()).isEqualTo(expected);
    }

    // ---- invite ----

    private void stubInvitable() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10)));
        when(userRepo.findRefByEmail("bob@x.com")).thenReturn(Optional.of(new UserRefDto(INVITEE, "bob")));
    }

    @Test
    void invite_happyPath_insertsInviteAndRecordsPublicEvent() {
        stubInvitable();
        when(leagueRepo.countTeams(LEAGUE)).thenReturn(3);
        when(inviteRepo.insert(LEAGUE, COMMISSIONER, INVITEE)).thenReturn(INVITE);
        when(inviteRepo.findById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.PENDING)));
        when(userRepo.findById(COMMISSIONER)).thenReturn(Optional.of(commissionerUser()));

        LeagueInviteDto result = service.invite(LEAGUE, COMMISSIONER, "  bob@x.com ");

        assertThat(result.status()).isEqualTo(InviteStatus.PENDING);
        ArgumentCaptor<Map<String, Object>> payload = ArgumentCaptor.forClass(Map.class);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.INVITE_SENT), eq(COMMISSIONER), eq(INVITEE),
                eq(false), payload.capture());
        assertThat(payload.getValue()).containsEntry("inviteeUsername", "bob")
                .containsEntry("inviterUsername", "carol")
                .doesNotContainValue("bob@x.com");
    }

    @Test
    void invite_noSuchLeague_404() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.invite(LEAGUE, COMMISSIONER, "bob@x.com"))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void invite_importedLeague_409() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("sleeper", 10)));

        assertThatThrownBy(() -> service.invite(LEAGUE, COMMISSIONER, "bob@x.com"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(inviteRepo, never()).insert(any(), any(), any());
    }

    @Test
    void invite_noAccountForEmail_404() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10)));
        when(userRepo.findRefByEmail("ghost@x.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.invite(LEAGUE, COMMISSIONER, "ghost@x.com"))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void invite_self_400() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10)));
        when(userRepo.findRefByEmail("me@x.com")).thenReturn(Optional.of(new UserRefDto(COMMISSIONER, "carol")));

        assertThatThrownBy(() -> service.invite(LEAGUE, COMMISSIONER, "me@x.com"))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void invite_alreadyMember_409() {
        stubInvitable();
        when(teamInfoRepo.isLeagueMember(INVITEE, LEAGUE)).thenReturn(true);

        assertThatThrownBy(() -> service.invite(LEAGUE, COMMISSIONER, "bob@x.com"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(inviteRepo, never()).insert(any(), any(), any());
    }

    @Test
    void invite_alreadyPending_409() {
        stubInvitable();
        when(inviteRepo.existsPending(LEAGUE, INVITEE)).thenReturn(true);

        assertThatThrownBy(() -> service.invite(LEAGUE, COMMISSIONER, "bob@x.com"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    @Test
    void invite_leagueFull_409() {
        stubInvitable();
        when(leagueRepo.countTeams(LEAGUE)).thenReturn(10);

        assertThatThrownBy(() -> service.invite(LEAGUE, COMMISSIONER, "bob@x.com"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(inviteRepo, never()).insert(any(), any(), any());
    }

    @Test
    void invite_racingDuplicateInsert_409AndNoEvent() {
        stubInvitable();
        when(leagueRepo.countTeams(LEAGUE)).thenReturn(3);
        when(inviteRepo.insert(LEAGUE, COMMISSIONER, INVITEE)).thenThrow(new DuplicateKeyException("uq_pending_invite"));

        assertThatThrownBy(() -> service.invite(LEAGUE, COMMISSIONER, "bob@x.com"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(eventRepo, never()).record(any(), any(), any(), any(), anyBoolean(), any());
    }

    @Test
    void invite_draftAlreadyStarted_409() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10)));
        when(draftRepo.isDraftStarted(LEAGUE)).thenReturn(true);

        assertThatThrownBy(() -> service.invite(LEAGUE, COMMISSIONER, "bob@x.com"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(inviteRepo, never()).insert(any(), any(), any());
    }

    // ---- accept ----

    @Test
    void accept_draftStartedSinceInviteSent_409AndNoTeam() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.PENDING)));
        when(inviteRepo.lockLeagueSlots(LEAGUE)).thenReturn(Optional.of(10));
        when(draftRepo.isDraftStarted(LEAGUE)).thenReturn(true);

        assertThatThrownBy(() -> service.accept(INVITE, INVITEE, "Team"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(teamInfoRepo, never()).createTeam(any(), any(), any());
    }

    @Test
    void accept_happyPath_createsTeamMarksAcceptedAndRecordsBothEvents() {
        TeamInfoDto team = new TeamInfoDto(UUID.randomUUID(), INVITEE, LEAGUE, BigDecimal.ZERO, 0, 0, "Bobs Team", "bob");
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.PENDING)));
        when(inviteRepo.lockLeagueSlots(LEAGUE)).thenReturn(Optional.of(10));
        when(leagueRepo.countTeams(LEAGUE)).thenReturn(9);
        when(teamInfoRepo.createTeam(LEAGUE, INVITEE, "Bobs Team")).thenReturn(Optional.of(team));

        assertThat(service.accept(INVITE, INVITEE, " Bobs Team ")).isEqualTo(team);

        verify(inviteRepo).setStatus(INVITE, InviteStatus.ACCEPTED);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.INVITE_ACCEPTED), eq(INVITEE), eq(INVITEE),
                eq(true), any());
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.MEMBER_JOINED), eq(INVITEE), eq(INVITEE),
                eq(false), any());
    }

    @Test
    void accept_someoneElsesInvite_404() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.PENDING)));

        assertThatThrownBy(() -> service.accept(INVITE, STRANGER, "Team"))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
        verify(teamInfoRepo, never()).createTeam(any(), any(), any());
    }

    @Test
    void accept_unknownInvite_404() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.accept(INVITE, INVITEE, "Team"))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void accept_notPending_409() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.REVOKED)));

        assertThatThrownBy(() -> service.accept(INVITE, INVITEE, "Team"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(teamInfoRepo, never()).createTeam(any(), any(), any());
    }

    @Test
    void accept_leagueFilledSinceInviteSent_409AndInviteStaysPending() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.PENDING)));
        when(inviteRepo.lockLeagueSlots(LEAGUE)).thenReturn(Optional.of(10));
        when(leagueRepo.countTeams(LEAGUE)).thenReturn(10);

        assertThatThrownBy(() -> service.accept(INVITE, INVITEE, "Team"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(inviteRepo, never()).setStatus(any(), any());
    }

    @Test
    void accept_alreadyInLeague_409() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.PENDING)));
        when(inviteRepo.lockLeagueSlots(LEAGUE)).thenReturn(Optional.of(10));
        when(teamInfoRepo.isLeagueMember(INVITEE, LEAGUE)).thenReturn(true);

        assertThatThrownBy(() -> service.accept(INVITE, INVITEE, "Team"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    // ---- decline ----

    @Test
    void decline_happyPath_marksDeclinedAndRecordsCommissionerOnlyEvent() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.PENDING)));

        service.decline(INVITE, INVITEE);

        verify(inviteRepo).setStatus(INVITE, InviteStatus.DECLINED);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.INVITE_DECLINED), eq(INVITEE), eq(INVITEE),
                eq(true), any());
    }

    @Test
    void decline_someoneElsesInvite_404() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.PENDING)));

        assertThatThrownBy(() -> service.decline(INVITE, STRANGER))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
        verify(inviteRepo, never()).setStatus(any(), any());
    }

    @Test
    void decline_alreadyAccepted_409() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.ACCEPTED)));

        assertThatThrownBy(() -> service.decline(INVITE, INVITEE))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    // ---- revoke ----

    @Test
    void revoke_happyPath_marksRevokedAndRecordsCommissionerOnlyEvent() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.PENDING)));
        when(userRepo.findById(COMMISSIONER)).thenReturn(Optional.of(commissionerUser()));

        service.revoke(LEAGUE, INVITE, COMMISSIONER);

        verify(inviteRepo).setStatus(INVITE, InviteStatus.REVOKED);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.INVITE_REVOKED), eq(COMMISSIONER), eq(INVITEE),
                eq(true), any());
    }

    @Test
    void revoke_inviteBelongsToAnotherLeague_404() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.PENDING)));

        assertThatThrownBy(() -> service.revoke(999L, INVITE, COMMISSIONER))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
        verify(inviteRepo, never()).setStatus(any(), any());
    }

    @Test
    void revoke_alreadyDeclined_409() {
        when(inviteRepo.lockById(INVITE)).thenReturn(Optional.of(invite(InviteStatus.DECLINED)));

        assertThatThrownBy(() -> service.revoke(LEAGUE, INVITE, COMMISSIONER))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }
}
