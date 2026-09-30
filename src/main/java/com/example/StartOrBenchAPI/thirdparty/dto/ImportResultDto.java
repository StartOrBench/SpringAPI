package com.example.StartOrBenchAPI.thirdparty.dto;

/** Response of POST /import: how many fetched leagues were written, and how many failed to write. */
public record ImportResultDto(
        int leaguesImported,
        int leaguesSkipped
) {
}
