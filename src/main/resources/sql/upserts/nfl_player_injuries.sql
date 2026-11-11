insert into nfl_player_injuries (injury_id, player_id, status, short_news, long_news, source)
values (:injuryId, :playerId, :status, :shortNews, :longNews, :source)
on conflict (injury_id) do update set
    player_id  = excluded.player_id,
    status     = excluded.status,
    short_news = excluded.short_news,
    long_news  = excluded.long_news,
    source     = excluded.source,
    updated_at = now()
where nfl_player_injuries.player_id is distinct from excluded.player_id
   or nfl_player_injuries.status is distinct from excluded.status
   or nfl_player_injuries.short_news is distinct from excluded.short_news
   or nfl_player_injuries.long_news is distinct from excluded.long_news
   or nfl_player_injuries.source is distinct from excluded.source;
