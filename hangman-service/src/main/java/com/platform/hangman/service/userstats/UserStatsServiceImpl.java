package com.platform.hangman.service.userstats;

import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.model.HangmanGameUser;
import com.platform.hangman.model.UserStats;
import com.platform.hangman.repository.gamestats.GameStatsDao;
import com.platform.hangman.repository.userstats.UserStatsDao;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The per-user hangman stats: one row per game records the player, the answer word and the earned
 * score, the score is calculated from the uncovered letters, the wrongly spent tries and the word
 * length when the game finishes, and the rows are read and removed by their id.
 */
@Service
@Transactional(readOnly = true)
public class UserStatsServiceImpl implements UserStatsService {

  /**
   * The prefix of the error raised when user stats cannot be found.
   */
  static final String NOT_FOUND_PREFIX = "User stats not found: ";

  /**
   * The character every uncovered position of the hidden word starts as; positions still hidden
   * earn no letter score.
   */
  static final char HIDDEN_CHAR = '_';

  /**
   * The score earned by every uncovered letter of the word. Wire contract of the scoring: must not
   * change.
   */
  static final int SCORE_PER_LETTER = 25;

  /**
   * The score earned by the word length, per character. Wire contract of the scoring: must not
   * change.
   */
  static final int SCORE_PER_WORD_CHAR = 3;

  /**
   * The bonus for finishing with no wrong tries. Wire contract of the scoring: must not change.
   */
  static final int BONUS_NO_WRONG_TRIES = 550;

  /**
   * The bonus for finishing with one wrong try. Wire contract of the scoring: must not change.
   */
  static final int BONUS_ONE_WRONG_TRY = 450;

  /**
   * The bonus for finishing with two wrong tries. Wire contract of the scoring: must not change.
   */
  static final int BONUS_TWO_WRONG_TRIES = 350;

  /**
   * The bonus for finishing with three wrong tries. Wire contract of the scoring: must not change.
   */
  static final int BONUS_THREE_WRONG_TRIES = 250;

  /**
   * The bonus for finishing with four wrong tries. Wire contract of the scoring: must not change.
   */
  static final int BONUS_FOUR_WRONG_TRIES = 150;

  /**
   * The data-access object persisting and reading the user stats.
   */
  private final UserStatsDao userStatsDao;

  /**
   * The data-access object reading the game stats the score is calculated from.
   */
  private final GameStatsDao gameStatsDao;

  /**
   * Constructs the service over the user stats DAO and the game stats DAO.
   *
   * @param userStatsDao the data-access object persisting and reading the user stats
   * @param gameStatsDao the data-access object reading the game stats the score is calculated from
   */
  public UserStatsServiceImpl(UserStatsDao userStatsDao, GameStatsDao gameStatsDao) {

    this.userStatsDao = userStatsDao;
    this.gameStatsDao = gameStatsDao;
  }

  @Override
  public UserStats getByGameStatsId(String gameStatsId) {

    return userStatsDao
        .findById(gameStatsId)
        .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_PREFIX + gameStatsId));
  }

  @Transactional
  @Override
  public UserStats saveForUser(User user, String word) {

    UserStats userStat = new UserStats();
    userStat.setUserId(user.getUserId());
    userStat.setWord(word);

    return userStatsDao.save(userStat);
  }

  @Transactional
  @Override
  public UserStats updateForGame(HangmanGame game) {

    HangmanGameStats gameStat = gameStatsDao.findByGameId(game.getId());
    Set<HangmanGameUser> users = game.getUsers();

    for (HangmanGameUser user : users) {

      List<UserStats> userStats =
          userStatsDao.findByIdUserStats(user.getHangmanGameUserId().getUserId());

      for (UserStats candidate : userStats) {

        boolean unscoredForThisWord =
            candidate.getScore() == 0 && candidate.getWord().equals(game.getCurrentWord());
        if (unscoredForThisWord) {
          candidate.setScore(scoreCalc(gameStat, game.getHiddenWord()));
          return candidate;
        }
      }
    }

    return null;
  }

  @Transactional
  @Override
  public void removeByGameStatsId(String gameStatsId) {

    UserStats userStat =
        userStatsDao
            .findById(gameStatsId)
            .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_PREFIX + gameStatsId));
    userStatsDao.delete(userStat);
  }

  private int scoreCalc(HangmanGameStats gameStats, char... hiddenWord) {

    int score = 0;
    for (char c : hiddenWord) {
      boolean stillHidden = c == HIDDEN_CHAR;
      if (stillHidden) {
        continue;
      }
      score += SCORE_PER_LETTER;
    }

    score += wrongTriesBonus(gameStats.getWrongTries());

    score += hiddenWord.length * SCORE_PER_WORD_CHAR;

    return score;
  }

  private int wrongTriesBonus(int wrongTries) {

    switch (wrongTries) {
      case 0:
        return BONUS_NO_WRONG_TRIES;
      case 1:
        return BONUS_ONE_WRONG_TRY;
      case 2:
        return BONUS_TWO_WRONG_TRIES;
      case 3:
        return BONUS_THREE_WRONG_TRIES;
      case 4:
        return BONUS_FOUR_WRONG_TRIES;
      default:
        return 0;
    }
  }
}
