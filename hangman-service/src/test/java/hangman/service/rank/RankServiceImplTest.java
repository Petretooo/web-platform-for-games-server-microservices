package hangman.service.rank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hangman.dto.RankingDtoList;
import hangman.dto.User;
import hangman.model.HangmanGame;
import hangman.model.HangmanGameStats;
import hangman.model.Ranking;
import hangman.model.UserStats;
import hangman.repository.rank.RankingDao;
import hangman.repository.rank.RankingSpecification;
import hangman.util.UserServiceException;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

class RankServiceImplTest {

  private static final String RANK_ID = "rankId";

  private static final int SCORE = 437;
  private static final int HIGH_SCORE = 200;
  private static final int LOW_SCORE = 100;

  private static final int TWO = 2;

  private static final String WORD = "word";
  private static final LocalDate GAME_START_DATE = LocalDate.of(2024, 1, 15);

  private static final String FIRST_USER_ID = "firstUserId";
  private static final String FIRST_USER = "firstUser";
  private static final String FIRST_USER_EMAIL = "firstUserEmail";
  private static final String FIRST_USER_PASSWORD = "firstUserPassword";

  private static final String SECOND_USER_ID = "secondUserId";
  private static final String SECOND_USER = "secondUser";
  private static final String SECOND_USER_EMAIL = "secondUserEmail";
  private static final String SECOND_USER_PASSWORD = "secondUserPassword";

  private static final String UNKNOWN_USER_ID = "unknownUserId";

  private static final String NOT_FOUND_MESSAGE = "Rank not found: " + RANK_ID;
  private static final String USER_SERVICE_FAILURE = "user service failure";

  @Mock private RankingDao rankDao;

  @Mock private RestTemplate restTemplate;

  @InjectMocks private RankServiceImpl rankService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  @Test
  void shouldSaveRank() {

    UserStats stat = new UserStats();
    stat.setUserId(FIRST_USER_ID);
    stat.setScore(SCORE);

    HangmanGameStats gameStat = new HangmanGameStats();
    HangmanGame game = new HangmanGame();
    game.setCurrentWord(WORD);
    gameStat.setGame(game);
    gameStat.setGameStart(GAME_START_DATE);

    Ranking expectedRank = new Ranking();
    expectedRank.setIdUserRank(stat.getUserId());
    expectedRank.setScore(stat.getScore());
    expectedRank.setWord(gameStat.getGame().getCurrentWord());
    expectedRank.setDate(gameStat.getGameStart());

    when(rankDao.save(any(Ranking.class))).thenReturn(expectedRank);

    Ranking result = rankService.saveRank(stat, gameStat);

    assertNotNull(result);
    assertEquals(expectedRank, result);

    ArgumentCaptor<Ranking> rankCaptor = ArgumentCaptor.forClass(Ranking.class);
    verify(rankDao).save(rankCaptor.capture());
    Ranking savedRank = rankCaptor.getValue();
    assertEquals(FIRST_USER_ID, savedRank.getIdUserRank());
    assertEquals(SCORE, savedRank.getScore());
    assertEquals(WORD, savedRank.getWord());
    assertEquals(GAME_START_DATE, savedRank.getDate());
  }

  @Test
  void shouldReturnNullWhenSaveRankStatMissing() {

    HangmanGameStats gameStat = new HangmanGameStats();

    Ranking result = rankService.saveRank(null, gameStat);

    assertNull(result);
    verify(rankDao, never()).save(any(Ranking.class));
  }

  @Test
  void shouldRemoveFromRank() {

    Ranking rank = new Ranking();
    when(rankDao.findById(RANK_ID)).thenReturn(Optional.of(rank));

    rankService.removeFromRank(RANK_ID);

    verify(rankDao, times(1)).delete(rank);
  }

  @Test
  void shouldThrowWhenRemoveFromRankMissing() {

    when(rankDao.findById(RANK_ID)).thenReturn(Optional.empty());

    EntityNotFoundException exception =
        assertThrows(EntityNotFoundException.class, () -> rankService.removeFromRank(RANK_ID));

    assertEquals(NOT_FOUND_MESSAGE, exception.getMessage());
  }

  @Test
  void shouldThrowUserServiceExceptionWhenFetchUsersFails() {

    when(restTemplate.getForEntity(anyString(), eq(User[].class)))
        .thenThrow(new RuntimeException(USER_SERVICE_FAILURE));

    UserServiceException exception =
        assertThrows(UserServiceException.class, () -> rankService.getRankList());

    assertEquals(USER_SERVICE_FAILURE, exception.getMessage());
  }

  @Test
  void shouldGetRankList() {

    User[] users = {
      user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID),
      user(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD, SECOND_USER_ID)
    };

    List<Ranking> ranks =
        new ArrayList<>(
            Arrays.asList(
                ranking(FIRST_USER_ID, SCORE),
                ranking(SECOND_USER_ID, SCORE),
                ranking(UNKNOWN_USER_ID, SCORE)));

    when(restTemplate.getForEntity(anyString(), eq(User[].class)))
        .thenReturn(ResponseEntity.ok(users));
    when(rankDao.findTop10ByOrderByScoreDesc()).thenReturn(ranks);

    RankingDtoList result = rankService.getRankList();

    assertNotNull(result);
    assertNotNull(result.getDtoList());
    assertEquals(TWO, result.getDtoList().size());
    assertEquals(FIRST_USER, result.getDtoList().get(0).getUsername());
    assertEquals(SECOND_USER, result.getDtoList().get(1).getUsername());
  }

  @Test
  void shouldGetRankByMonth() {

    User[] users = {
      user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID),
      user(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD, SECOND_USER_ID)
    };

    List<Ranking> ranks =
        new ArrayList<>(
            Arrays.asList(ranking(FIRST_USER_ID, LOW_SCORE), ranking(SECOND_USER_ID, HIGH_SCORE)));

    when(restTemplate.getForEntity(anyString(), eq(User[].class)))
        .thenReturn(ResponseEntity.ok(users));
    when(rankDao.findAll(any(RankingSpecification.class))).thenReturn(ranks);

    RankingDtoList result = rankService.getRankByMonth();

    assertNotNull(result);
    assertNotNull(result.getDtoList());
    assertEquals(TWO, result.getDtoList().size());
    assertEquals(HIGH_SCORE, result.getDtoList().get(0).getScore());
    assertEquals(SECOND_USER_ID, result.getDtoList().get(0).getIdUserRank());
  }

  private Ranking ranking(String userId, int score) {

    Ranking rank = new Ranking();
    rank.setIdUserRank(userId);
    rank.setScore(score);

    return rank;
  }

  private User user(String username, String email, String password, String userId) {

    User user = new User(username, email, password);
    user.setUserId(userId);

    return user;
  }
}
