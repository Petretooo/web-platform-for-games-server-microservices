package com.platform.tictactoe.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Command adding one player to a tic-tac-toe room.
 *
 * @param userId the id of the player joining the room
 */
public record AddPlayerCommand(@NotBlank String userId) {}
