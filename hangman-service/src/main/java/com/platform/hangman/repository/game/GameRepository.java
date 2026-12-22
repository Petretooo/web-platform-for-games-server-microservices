package com.platform.hangman.repository.game;

import com.platform.hangman.model.HangmanGame;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

/**
 * The Spring Data repository over the hangman games table.
 */
@Repository
public interface GameRepository extends CrudRepository<HangmanGame, String> {}
