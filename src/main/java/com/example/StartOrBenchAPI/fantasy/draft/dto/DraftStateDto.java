package com.example.StartOrBenchAPI.fantasy.draft.dto;

import java.util.List;

/**
 * Everything a client needs to render a draft. currentPick is the pick on the clock (null before the
 * draft starts and after it completes); picks are the made picks after the requested pick number, so a
 * polling client sends the highest pick_no it has and gets only what's new.
 */
public record DraftStateDto(
        DraftDto draft,
        List<DraftOrderEntryDto> order,
        DraftPickDto currentPick,
        List<DraftPickDto> picks
) {}
