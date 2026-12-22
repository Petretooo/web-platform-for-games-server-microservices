package com.platform.dotsandboxes.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Command adding one player to a dots-and-boxes room.
 *
 * @param userId the id of the player joining the room
 */
public record AddPlayerCommand(@NotBlank String userId) {}
