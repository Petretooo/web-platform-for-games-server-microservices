package com.platform.hangman.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Command creating one word in the hangman word pool.
 *
 * @param wordName the name of the word to create
 * @param level the difficulty level of the word
 */
public record CreateWordCommand(@NotBlank @Size(max = 100) String wordName, @Min(1) int level) {}
