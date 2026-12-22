package com.platform.hangman.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One letter of the played word as a guessable symbol: its identity and the letter it stands for.
 */
@Setter
@Getter
@NoArgsConstructor
public class Symbol {

  /**
   * The identifier of the symbol.
   */
  private String characterId;

  /**
   * The letter the symbol stands for.
   */
  private char letter;

  /**
   * Constructs the symbol over its identity and letter.
   *
   * @param characterId the identifier of the symbol
   * @param letter the letter the symbol stands for
   */
  @JsonCreator
  public Symbol(
      @JsonProperty("characterId") String characterId, @JsonProperty("letter") char letter) {

    this.characterId = characterId;
    this.letter = letter;
  }
}
