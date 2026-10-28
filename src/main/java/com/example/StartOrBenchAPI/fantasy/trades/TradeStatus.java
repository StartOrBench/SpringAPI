package com.example.StartOrBenchAPI.fantasy.trades;

/** PENDING moves to ACCEPTED, DECLINED or CANCELLED; an ACCEPTED trade can later become REVERSED.
 * A PENDING trade that ran past its time limit, or lost an asset to the lineup lock, becomes EXPIRED. */
public enum TradeStatus {
    PENDING, ACCEPTED, DECLINED, CANCELLED, REVERSED, EXPIRED
}
