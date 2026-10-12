package com.example.StartOrBenchAPI.fantasy.draft.dto;

import com.example.StartOrBenchAPI.fantasy.draft.DraftType;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

/** scheduledAt is informational only — nothing starts the draft automatically. */
public record CreateDraftDto(@NotNull DraftType draftType, OffsetDateTime scheduledAt) {}
