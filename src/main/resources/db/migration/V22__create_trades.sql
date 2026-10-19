-- Trades between two teams of one native league. A trade is PENDING until the recipient accepts or declines or
-- the proposer cancels it; an accepted trade can later be REVERSED by the commissioner.
create table if not exists trade_requests
(
    trade_id          uuid primary key default gen_random_uuid(),
    league_id         bigint      not null references fantasy_leagues (league_id) on delete cascade,
    proposer_team_id  uuid        not null references fantasy_team_info (user_team_id) on delete cascade,
    recipient_team_id uuid        not null references fantasy_team_info (user_team_id) on delete cascade,
    proposed_by       uuid references users (user_id) on delete set null,
    status            varchar(20) not null default 'PENDING',
    message           varchar(500),
    created_at        timestamptz not null default now(),
    responded_at      timestamptz,   -- when it was accepted, declined or cancelled
    reversed_at       timestamptz,
    reversed_by       uuid references users (user_id) on delete set null,
    constraint chk_trade_status
        check (status in ('PENDING', 'ACCEPTED', 'DECLINED', 'CANCELLED', 'REVERSED')),
    constraint chk_trade_teams check (proposer_team_id <> recipient_team_id)
);

create index if not exists idx_trades_league on trade_requests (league_id, created_at desc);

-- What moves in a trade: each row is one player or defense, and the team that gives it up.
create table if not exists trade_items
(
    item_id      bigint generated always as identity primary key,
    trade_id     uuid not null references trade_requests (trade_id) on delete cascade,
    from_team_id uuid not null references fantasy_team_info (user_team_id) on delete cascade,
    player_id    uuid references nfl_player_info (player_id),
    def_id       uuid references nfl_defenses (def_id),
    constraint chk_trade_item_asset check (num_nonnulls(player_id, def_id) = 1),
    constraint uq_trade_item_player unique (trade_id, player_id),
    constraint uq_trade_item_def unique (trade_id, def_id)
);

create index if not exists idx_trade_items_player on trade_items (player_id) where player_id is not null;
create index if not exists idx_trade_items_def on trade_items (def_id) where def_id is not null;
