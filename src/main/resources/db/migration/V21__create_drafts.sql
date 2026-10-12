-- Native-league drafts. One draft per league. fantasy_leagues.draft_id is NOT used: imported leagues store
-- the provider's draft id there; this table links back through league_id instead.
create table if not exists drafts
(
    draft_id     bigint generated always as identity primary key,
    league_id    bigint      not null unique references fantasy_leagues (league_id) on delete cascade,
    draft_type   varchar(10) not null,
    status       varchar(20) not null default 'NOT_STARTED',
    rounds       int         not null,
    scheduled_at timestamptz,            -- informational only: nothing starts a draft automatically
    created_at   timestamptz not null default now(),
    started_at   timestamptz,
    completed_at timestamptz,
    constraint chk_draft_type check (draft_type in ('SNAKE', 'LINEAR')),
    constraint chk_draft_status check (status in ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED')),
    constraint chk_draft_rounds check (rounds > 0)
);

-- First-round pick order: slot 1 picks first. Replaced wholesale while the draft hasn't started.
create table if not exists draft_order
(
    draft_id bigint not null references drafts (draft_id) on delete cascade,
    slot     int    not null,
    team_id  uuid   not null references fantasy_team_info (user_team_id) on delete cascade,
    primary key (draft_id, slot),
    constraint uq_draft_order_team unique (draft_id, team_id),
    constraint chk_slot check (slot > 0)
);

-- Every pick of the draft, created up front when it starts; a pick is "made" once player_id or def_id is set.
-- The unique constraints make drafting the same player twice in one draft impossible.
create table if not exists draft_picks
(
    draft_id  bigint      not null references drafts (draft_id) on delete cascade,
    pick_no   int         not null,
    round     int         not null,
    slot      int         not null,
    team_id   uuid        not null references fantasy_team_info (user_team_id) on delete cascade,
    player_id uuid references nfl_player_info (player_id),
    def_id    uuid references nfl_defenses (def_id),
    picked_by uuid references users (user_id) on delete set null,
    picked_at timestamptz,
    primary key (draft_id, pick_no),
    constraint uq_draft_player unique (draft_id, player_id),
    constraint uq_draft_def unique (draft_id, def_id),
    constraint chk_one_asset check (player_id is null or def_id is null)
);

create index if not exists idx_draft_picks_team on draft_picks (team_id);
