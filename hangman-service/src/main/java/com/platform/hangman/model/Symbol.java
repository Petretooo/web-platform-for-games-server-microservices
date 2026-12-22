package com.platform.hangman.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.GenericGenerator;

/**
 * One letter a player has tried in a hangman game.
 */
@Entity
@Data
@NoArgsConstructor
public class Symbol {

  /** The database identifier of the symbol row, generated as a UUID. */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column
  private String characterId;

  /** The letter that was tried. */
  @Column private char letter;
}
