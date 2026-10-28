package com.example.StartOrBenchAPI.fantasy.settlement.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Which NFL week to settle. Unknown fields are rejected so a typo can't silently settle the wrong thing. */
public record SettleRequest(
        @NotNull @Min(2000) @Max(2200) Integer season,
        @NotNull @Min(1) @Max(18) Integer week
) {
    /** Spring Boot's Jackson ignores unknown fields by default; this makes any extra field a 400. */
    @JsonAnySetter
    void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unknown field: " + field);
    }
}
