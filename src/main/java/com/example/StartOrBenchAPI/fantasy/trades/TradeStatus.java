package com.example.StartOrBenchAPI.fantasy.trades;

/** PENDING moves to ACCEPTED, DECLINED or CANCELLED; an ACCEPTED trade can later become REVERSED. */
public enum TradeStatus {
    PENDING, ACCEPTED, DECLINED, CANCELLED, REVERSED
}
