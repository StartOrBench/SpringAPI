create table nfl_player_injuries (
                                     injury_id bigint primary key,
                                     espn_player_id bigint references nfl_player_id_link(espn_id),
                                     status text not null,
                                     shortNews text,
                                     longNews text,
                                     source text,
                                     updatedAt timestamptz default now()
);