package com.platform.hangman.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Command adding one player to a hangman room.
 *
 * @param userId the id of the player joining the room
 */
public record AddPlayerCommand(@NotBlank String userId) {}
