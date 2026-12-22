package com.platform.hangman.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Command creating one standalone hangman game for a player.
 *
 * @param username the username of the player the game is created for
 */
public record CreateHangmanGameCommand(@NotBlank @Size(max = 20) String username) {}
