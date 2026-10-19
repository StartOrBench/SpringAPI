package com.example.StartOrBenchAPI.fantasy.invites;

/** Lifecycle of a league invite: PENDING moves to exactly one of the other three. */
public enum InviteStatus {
    PENDING, ACCEPTED, DECLINED, REVOKED
}
