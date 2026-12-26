package com.platform.hangman.repository.symbol;

import com.platform.hangman.model.Symbol;

/**
 * The hand-written data access over the tried letters of the hangman games.
 */
@FunctionalInterface
public interface SymbolDao {

  /**
   * Persists one tried letter.
   *
   * @param entity the tried letter to persist
   */
  void save(Symbol entity);
}
