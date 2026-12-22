package com.platform.dotsandboxes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Command closing a dots-and-boxes room by recording its winner.
 *
 * @param winnerUsername the username of the player who won the room
 */
public record CloseRoomCommand(@NotBlank @Size(max = 20) String winnerUsername) {}
