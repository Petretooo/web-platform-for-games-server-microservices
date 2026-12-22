package com.platform.tictactoe.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Command closing a tic-tac-toe room by recording its winner.
 *
 * @param winnerUsername the username of the player who won the room
 */
public record CloseRoomCommand(@NotBlank @Size(max = 20) String winnerUsername) {}
