package com.example.StartOrBenchAPI.fantasy.invites;

import com.example.StartOrBenchAPI.fantasy.draft.DraftRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.invites.dto.LeagueInviteDto;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.users.UserRepository;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import com.example.StartOrBenchAPI.users.dto.UserRefDto;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Commissioner-to-existing-user league invites. Every method is one transaction that changes the
 * invite and appends the matching league event together. Caller authorization for the commissioner
 * actions happens in the controller; this enforces the state rules.
 * Throws ResponseStatusException: 400 bad request, 404 not found, 409 not allowed in this state.
 */
@Service
public class LeagueInviteService {
    private final LeagueInviteRepository inviteRepo;
    private final FantasyLeagueRepository leagueRepo;
    private final TeamInfoRepository teamInfoRepo;
    private final UserRepository userRepo;
    private final LeagueEventRepository eventRepo;
    private final DraftRepository draftRepo;

    public LeagueInviteService(
            LeagueInviteRepository inviteRepo,
            FantasyLeagueRepository leagueRepo,
            TeamInfoRepository teamInfoRepo,
            UserRepository userRepo,
            LeagueEventRepository eventRepo,
            DraftRepository draftRepo) {
        this.inviteRepo = inviteRepo;
        this.leagueRepo = leagueRepo;
        this.teamInfoRepo = teamInfoRepo;
        this.userRepo = userRepo;
        this.eventRepo = eventRepo;
        this.draftRepo = draftRepo;
    }

    /**
     * Invites the account with this email to a native league. 404 if the league or account doesn't
     * exist; 400 for inviting yourself; 409 for an imported league, a started draft, a full league, someone already in
     * the league, or someone who already has a pending invite.
     */
    @Transactional
    public LeagueInviteDto invite(Long leagueId, UUID inviterId, String email) {
        FantasyLeagueDto league = leagueRepo.findById(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));

        if (!"SOB".equals(league.provider())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Imported leagues can't take invites; their members come from the provider");
        }

        if (draftRepo.isDraftStarted(leagueId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The draft has started; the league is closed to new teams");
        }

        UserRefDto invitee = userRepo.findRefByEmail(email.strip())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No account found with that email"));

        if (invitee.userId().equals(inviterId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can't invite yourself");
        }
        if (teamInfoRepo.isLeagueMember(invitee.userId(), leagueId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That user is already in this league");
        }
        if (inviteRepo.existsPending(leagueId, invitee.userId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That user already has a pending invite");
        }
        if (leagueRepo.countTeams(leagueId) >= league.numTeams()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The league is full");
        }

        UUID inviteId;
        try {
            inviteId = inviteRepo.insert(leagueId, inviterId, invitee.userId());
        } catch (DuplicateKeyException e) {
            // two commissioner requests raced past existsPending; the partial unique index caught it
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That user already has a pending invite");
        }

        eventRepo.record(leagueId, LeagueEventType.INVITE_SENT, inviterId, invitee.userId(), false,
                payload("inviteId", inviteId, "inviterUsername", usernameOf(inviterId),
                        "inviteeUsername", invitee.username()));

        return load(inviteId);
    }

    /**
     * The invited user takes the invite and gets a team in the league. 404 if the invite isn't theirs;
     * 409 if it's no longer pending, they're somehow already in the league, or the league filled up
     * since the invite was sent (a pending invite doesn't reserve a slot).
     */
    @Transactional
    public TeamInfoDto accept(UUID inviteId, UUID userId, String teamName) {
        LeagueInviteDto invite = lockOwnPending(inviteId, userId);
        Long leagueId = invite.leagueId();

        int numTeams = inviteRepo.lockLeagueSlots(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invite not found"));

        if (draftRepo.isDraftStarted(leagueId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The draft has started; the league is closed to new teams");
        }
        if (teamInfoRepo.isLeagueMember(userId, leagueId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You're already in this league");
        }
        if (leagueRepo.countTeams(leagueId) >= numTeams) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The league is full");
        }

        String name = teamName.strip();
        TeamInfoDto team = teamInfoRepo.createTeam(leagueId, userId, name)
                .orElseThrow(() -> new IllegalStateException("Unable to create team for invited user"));
        inviteRepo.setStatus(inviteId, InviteStatus.ACCEPTED);

        // the acceptance itself is commissioner-only; "joined" is the event every member sees
        eventRepo.record(leagueId, LeagueEventType.INVITE_ACCEPTED, userId, userId, true,
                payload("inviteId", inviteId, "inviteeUsername", invite.invitedUsername()));
        eventRepo.record(leagueId, LeagueEventType.MEMBER_JOINED, userId, userId, false,
                payload("username", invite.invitedUsername(), "teamName", name));

        return team;
    }

    /** The invited user turns the invite down. 404 if it isn't theirs; 409 if no longer pending. */
    @Transactional
    public void decline(UUID inviteId, UUID userId) {
        LeagueInviteDto invite = lockOwnPending(inviteId, userId);

        inviteRepo.setStatus(inviteId, InviteStatus.DECLINED);
        eventRepo.record(invite.leagueId(), LeagueEventType.INVITE_DECLINED, userId, userId, true,
                payload("inviteId", inviteId, "inviteeUsername", invite.invitedUsername()));
    }

    /**
     * The commissioner withdraws a pending invite. 404 if the invite isn't one of this league's;
     * 409 if it's no longer pending.
     */
    @Transactional
    public void revoke(Long leagueId, UUID inviteId, UUID revokerId) {
        LeagueInviteDto invite = inviteRepo.lockById(inviteId)
                .filter(i -> i.leagueId().equals(leagueId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invite not found"));
        requirePending(invite);

        inviteRepo.setStatus(inviteId, InviteStatus.REVOKED);
        eventRepo.record(leagueId, LeagueEventType.INVITE_REVOKED, revokerId, invite.invitedUserId(), true,
                payload("inviteId", inviteId, "inviteeUsername", invite.invitedUsername(),
                        "revokedByUsername", usernameOf(revokerId)));
    }

    /** Locks the invite and requires it to be addressed to userId (else 404, so ids can't be probed) and pending. */
    private LeagueInviteDto lockOwnPending(UUID inviteId, UUID userId) {
        LeagueInviteDto invite = inviteRepo.lockById(inviteId)
                .filter(i -> i.invitedUserId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invite not found"));
        requirePending(invite);
        return invite;
    }

    private static void requirePending(LeagueInviteDto invite) {
        if (invite.status() != InviteStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invite is already " + invite.status());
        }
    }

    private LeagueInviteDto load(UUID inviteId) {
        return inviteRepo.findById(inviteId)
                .orElseThrow(() -> new IllegalStateException("Invite vanished after insert"));
    }

    private String usernameOf(UUID userId) {
        return userRepo.findById(userId).map(UserDto::username).orElse(null);
    }

    /** Builds an event payload from key/value pairs, skipping null values. */
    private static Map<String, Object> payload(Object... keysAndValues) {
        Map<String, Object> payload = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            if (keysAndValues[i + 1] != null) {
                payload.put((String) keysAndValues[i], keysAndValues[i + 1].toString());
            }
        }
        return payload;
    }
}
