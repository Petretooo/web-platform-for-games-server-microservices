package com.platform.hangman.dto;

import com.platform.hangman.model.HangmanGame;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * One player slot inside a room's state: who the player is, whether it is their turn, their game
 * state, and the letters they have not tried yet.
 */
@Setter
@Getter
public class RoomUserDto {

  /** The id of the player. */
  private String userId;

  /** Whether it is this player's turn. */
  private boolean userTurn;

  /** The player's hangman game state (masked word, tries, tried letters). */
  private HangmanGame gameInfo;

  /** The letters the player has not tried yet. */
  private List<Character> unusedCharacters;
}
