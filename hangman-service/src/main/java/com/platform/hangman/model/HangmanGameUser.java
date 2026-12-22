package com.platform.hangman.model;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/**
 * The join entity that links a user to a hangman game (composite key of game id and user id).
 */
@Entity
@Table(name = "hangman_game_user")
@Setter
@Getter
@AllArgsConstructor
@RequiredArgsConstructor
public class HangmanGameUser {

  /** The composite key (game id, user id) of this membership row. */
  @EmbeddedId private HangmanGameUserId hangmanGameUserId;
}
