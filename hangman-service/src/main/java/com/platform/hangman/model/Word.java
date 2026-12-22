package com.platform.hangman.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.GenericGenerator;
import org.springframework.hateoas.RepresentationModel;

/**
 * A word available for hangman games, with a difficulty level.
 */
@Entity
@Data
@NoArgsConstructor
public class Word extends RepresentationModel<Word> {

  /** The database identifier of the word row, generated as a UUID. */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column
  private String wordId;

  /** The word itself. */
  @Column(name = "word")
  private String wordName;

  /** The difficulty level of the word. */
  @Column(name = "level_difficulty")
  private int levelDifficulty;
}
