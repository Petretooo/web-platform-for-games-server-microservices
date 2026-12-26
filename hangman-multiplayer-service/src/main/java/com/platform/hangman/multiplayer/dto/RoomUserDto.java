package com.platform.hangman.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.platform.hangman.multiplayer.model.HangmanGame;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One user occupying a hangman room: whose turn it is, the game state the user sees and the
 * letters the user has yet to guess.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RoomUserDto {

  /**
   * The identifier of the user.
   */
  private String userId;

  /**
   * True while it is the user's turn to play.
   */
  private boolean userTurn;

  /**
   * The game state the user sees.
   */
  private HangmanGame gameInfo;

  /**
   * The letters the user has yet to guess.
   */
  private List<Character> unusedCharacters;

  /**
   * Constructs the room user over the values deserialized from the game service.
   *
   * @param userId the identifier of the user
   * @param userTurn true while it is the user's turn to play
   * @param gameInfo the game state the user sees
   * @param unusedCharacters the letters the user has yet to guess
   */
  @JsonCreator
  public RoomUserDto(
      @JsonProperty("userId") String userId,
      @JsonProperty("userTurn") boolean userTurn,
      @JsonProperty("gameInfo") HangmanGame gameInfo,
      @JsonProperty("unusedCharacters") List<Character> unusedCharacters) {

    this.userId = userId;
    this.userTurn = userTurn;
    this.gameInfo = gameInfo;
    this.unusedCharacters = copyList(unusedCharacters);
  }

  private static List<Character> copyList(List<Character> value) {

    return value == null ? null : new java.util.ArrayList<>(value);
  }
}
