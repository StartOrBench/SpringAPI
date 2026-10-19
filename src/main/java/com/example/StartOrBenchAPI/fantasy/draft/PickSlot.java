package com.example.StartOrBenchAPI.fantasy.draft;

import java.util.UUID;

/** One scheduled pick of a draft: who picks, in which round and draft slot. */
public record PickSlot(int pickNo, int round, int slot, UUID teamId) {}
