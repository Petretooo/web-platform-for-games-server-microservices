package com.platform.hangman.dto;

import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import java.time.LocalDate;
import java.util.List;

/**
 * The public hangman game representation returned by the game APIs
 * (API-01). Immutable and built by an explicit mapper from the
 * persisted {@link HangmanGame}. The secret word ({@code currentWord})
 * is never part of this shape — only the masked {@code hiddenWord}
 * travels, preserving the P0 no-leak fix.
 *
 * @param id the database identifier of the game
 * @param numberTries the number of tries the player still has
 * @param hiddenWord the masked view of the answer word
 * @param characters the letters the player has tried so far
 * @param users the users playing this game
 * @param gameStats the statistics recorded for this game, if any
 */
public record HangmanGameResponse(
    String id,
    int numberTries,
    char[] hiddenWord,
    List<SymbolResponse> characters,
    List<GameUserResponse> users,
    HangmanGameStatsResponse gameStats) {

  // Defensive copies (CI-04 SpotBugs EI_EXPOSE_REP): callers must not be
  // able to mutate the arrays/lists after construction or through the
  // accessors.
  public HangmanGameResponse {
    if (hiddenWord != null) {
      hiddenWord = hiddenWord.clone();
    }
    if (characters != null) {
      characters = List.copyOf(characters);
    }
    if (users != null) {
      users = List.copyOf(users);
    }
  }

  @Override
  public char[] hiddenWord() {
    return hiddenWord == null ? null : hiddenWord.clone();
  }

  @Override
  public List<SymbolResponse> characters() {
    return characters == null ? null : List.copyOf(characters);
  }

  @Override
  public List<GameUserResponse> users() {
    return users == null ? null : List.copyOf(users);
  }

  /**
   * One letter a player has tried.
   *
   * @param characterId the database identifier of the symbol row
   * @param letter the letter that was tried
   */
  public record SymbolResponse(String characterId, char letter) {}

  /**
   * One membership of a user in a game.
   *
   * @param gameId the id of the game
   * @param userId the id of the user
   */
  public record GameUserResponse(String gameId, String userId) {}

  /**
   * The statistics recorded for one finished game.
   *
   * @param id the database identifier of the stats row
   * @param isWordFound whether the player revealed the whole word
   * @param wrongTries the number of wrong tries the player made
   * @param gameStart the date the game started
   * @param gameEnd the date the game ended
   * @param gameResult the name of the outcome
   * @param gameId the id of the game these stats belong to
   */
  public record HangmanGameStatsResponse(
      String id,
      boolean isWordFound,
      int wrongTries,
      LocalDate gameStart,
      LocalDate gameEnd,
      String gameResult,
      String gameId) {}

  /**
   * Maps a persisted game to its public representation.
   *
   * @param game the persisted game to map
   * @return the public representation, without the secret word
   */
  public static HangmanGameResponse from(HangmanGame game) {

    List<SymbolResponse> characters =
        game.getCharacters() == null
            ? List.of()
            : game.getCharacters().stream()
                .map(symbol -> new SymbolResponse(symbol.getCharacterId(), symbol.getLetter()))
                .toList();
    List<GameUserResponse> users =
        game.getUsers() == null
            ? List.of()
            : game.getUsers().stream()
                .map(membership ->
                    new GameUserResponse(
                        membership.getHangmanGameUserId().getGameId(),
                        membership.getHangmanGameUserId().getUserId()))
                .toList();
    HangmanGameStats stats = game.getGameStats();
    HangmanGameStatsResponse statsResponse =
        stats == null
            ? null
            : new HangmanGameStatsResponse(
                stats.getId(),
                stats.isWordFound(),
                stats.getWrongTries(),
                stats.getGameStart(),
                stats.getGameEnd(),
                stats.getGameResult(),
                stats.getGameId());
    return new HangmanGameResponse(
        game.getId(),
        game.getNumberTries(),
        game.getHiddenWord(),
        characters,
        users,
        statsResponse);
  }
}
