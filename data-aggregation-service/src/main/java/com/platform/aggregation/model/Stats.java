package com.platform.aggregation.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * A counted game event: one row per record the streaming topology consumes, carrying the game
 * title, the mode and the popularity weight the row contributes to the aggregates.
 */
@Entity
@Setter
@Getter
@NoArgsConstructor
public class Stats {

  /**
   * Generated UUID identifying the stats row, persisted as stats_id.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "stats_id")
  private String id;

  /**
   * The game the counted event belongs to, stored by enum name.
   */
  @Column private String gameTitle;

  /**
   * The game mode the counted event happened in, stored by enum name.
   */
  @Column private String gameMode;

  /**
   * Popularity weight of the row; every counted event contributes exactly one.
   */
  @Column private long popularityCounter;
}
