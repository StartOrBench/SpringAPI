package com.example.StartOrBenchAPI.fantasy.invites.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Name for the team the invitee gets in the league on accepting. */
public record AcceptInviteDto(@NotBlank @Size(max = 255) String teamName) {}
