create table nfl_player_injuries (
                                     injury_id bigint primary key,
                                     player_id uuid references nfl_player_id_link(player_id),
                                     status text not null,
                                     short_news text,
                                     long_news text,
                                     source text,
                                     updated_at timestamptz default now()
);