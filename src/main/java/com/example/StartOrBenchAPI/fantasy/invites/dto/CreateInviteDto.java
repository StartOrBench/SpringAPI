package com.example.StartOrBenchAPI.fantasy.invites.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Email of an existing account to invite. */
public record CreateInviteDto(@NotBlank @Email String email) {}
