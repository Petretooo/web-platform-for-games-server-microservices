package com.platform.hangman.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Command entering one letter into a hangman game.
 *
 * @param letter the single letter entered into the game
 */
public record SubmitMoveCommand(@NotBlank @Size(max = 1) String letter) {}
