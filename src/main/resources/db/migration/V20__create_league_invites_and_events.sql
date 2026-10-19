-- Case-insensitive email lookups (invites find users by email) must hit exactly one account.
create unique index if not exists uq_users_email_lower on users (lower(email));

-- A commissioner's invite to an existing user. Status moves PENDING -> ACCEPTED | DECLINED | REVOKED.
create table if not exists league_invites
(
    invite_id    uuid primary key default gen_random_uuid(),
    league_id    bigint      not null references fantasy_leagues (league_id) on delete cascade,
    invited_by   uuid references users (user_id) on delete set null,
    invited_user uuid        not null references users (user_id) on delete cascade,
    status       varchar(20) not null default 'PENDING',
    created_at   timestamptz not null default now(),
    responded_at timestamptz,
    constraint chk_invite_status
        check (status in ('PENDING', 'ACCEPTED', 'DECLINED', 'REVOKED'))
);

-- One live invite per user per league; a declined or revoked invite can be sent again.
create unique index if not exists uq_pending_invite
    on league_invites (league_id, invited_user) where status = 'PENDING';
create index if not exists idx_invites_user on league_invites (invited_user, status);

-- Append-only history of a league's major events. State lives in the owning tables (e.g. league_invites);
-- this is only the record of what happened. Event types are defined in Java, so adding one needs no migration.
create table if not exists league_events
(
    event_id         bigint generated always as identity primary key,
    league_id        bigint       not null references fantasy_leagues (league_id) on delete cascade,
    event_type       varchar(40)  not null,
    actor_user_id    uuid references users (user_id) on delete set null,
    subject_user_id  uuid references users (user_id) on delete set null,
    commissioner_only boolean     not null default false,
    payload          jsonb        not null default '{}'::jsonb,
    created_at       timestamptz  not null default now()
);

create index if not exists idx_league_events_league on league_events (league_id, event_id desc);
