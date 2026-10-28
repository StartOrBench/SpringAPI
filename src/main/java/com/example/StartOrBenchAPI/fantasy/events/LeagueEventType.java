package com.example.StartOrBenchAPI.fantasy.events;

/** Kinds of league history events. Stored as text, so adding one needs no migration. */
public enum LeagueEventType {
    LEAGUE_CREATED,
    INVITE_SENT,
    INVITE_ACCEPTED,
    INVITE_DECLINED,
    INVITE_REVOKED,
    MEMBER_JOINED,
    DRAFT_STARTED,
    DRAFT_COMPLETED,
    SCHEDULE_GENERATED,
    SCHEDULE_GENERATION_FAILED,
    WEEK_SETTLED,
    TRADE_PROPOSED,
    TRADE_ACCEPTED,
    TRADE_DECLINED,
    TRADE_CANCELLED,
    TRADE_REVERSED,
    TRADE_EXPIRED
}
