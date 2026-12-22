package com.platform.hangman.repository.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaDelete;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Unit tests for {@link HangmanDaoImpl}: every method drives the mocked EntityManager through the
 * exact criteria call chain of the implementation, including the preserved
 * {@code game.gameStats} join path quirk of {@code getRunningGames}.
 */
@SuppressWarnings("unchecked")
class HangmanDaoImplTest {

  private static final String GAME_ID = "game-id";

  private static final String ID_FIELD = "id";

  private static final String JOIN_PATH = "game.gameStats";

  private static final String GAME_ID_PATH = "game.id";

  private static final String GAME_STATS_ID_PATH = "gameStats.gameId";

  private static final String GAME_END_PATH = "gameStats.gameEnd";

  private static final int EXPECTED_RUNNING_GAMES = 1;

  @Mock private EntityManager entityManager;

  @Mock private CriteriaBuilder criteriaBuilder;

  private HangmanDaoImpl hangmanDao;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    hangmanDao = new HangmanDaoImpl();
    ReflectionTestUtils.setField(hangmanDao, "entityManager", entityManager);
  }

  @Test
  void shouldFindGameById() {

    HangmanGame game = new HangmanGame();
    when(entityManager.find(HangmanGame.class, GAME_ID)).thenReturn(game);

    HangmanGame result = hangmanDao.get(GAME_ID);

    assertEquals(game, result);
  }

  @Test
  void shouldRemoveGameById() {

    CriteriaDelete<HangmanGame> criteriaDelete = mock(CriteriaDelete.class);
    Root<HangmanGame> root = mock(Root.class);
    Path path = mock(Path.class);
    Predicate predicate = mock(Predicate.class);
    Query query = mock(Query.class);

    when(entityManager.getCriteriaBuilder()).thenReturn(criteriaBuilder);
    when(criteriaBuilder.createCriteriaDelete(HangmanGame.class)).thenReturn(criteriaDelete);
    when(criteriaDelete.from(HangmanGame.class)).thenReturn(root);
    doReturn(path).when(root).get(ID_FIELD);
    when(criteriaBuilder.equal(path, GAME_ID)).thenReturn(predicate);
    when(entityManager.createQuery(any(CriteriaDelete.class))).thenReturn(query);

    hangmanDao.remove(GAME_ID);

    verify(query).executeUpdate();
  }

  @Test
  void shouldGetRunningGamesWithThePreservedJoinPath() {

    CriteriaQuery<HangmanGame> criteriaQuery = mock(CriteriaQuery.class);
    Root<HangmanGame> root = mock(Root.class);
    Join<HangmanGame, HangmanGameStats> join = mock(Join.class);
    Path gameIdPath = mock(Path.class);
    Path gameStatsIdPath = mock(Path.class);
    Path gameEndPath = mock(Path.class);
    Predicate idPredicate = mock(Predicate.class);
    Predicate endPredicate = mock(Predicate.class);
    TypedQuery<HangmanGame> typedQuery = mock(TypedQuery.class);

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);

    when(entityManager.getCriteriaBuilder()).thenReturn(criteriaBuilder);
    when(criteriaBuilder.createQuery(HangmanGame.class)).thenReturn(criteriaQuery);
    when(criteriaQuery.from(HangmanGame.class)).thenReturn(root);
    doReturn(join).when(root).join(JOIN_PATH);
    doReturn(gameIdPath).when(root).get(GAME_ID_PATH);
    doReturn(gameStatsIdPath).when(join).get(GAME_STATS_ID_PATH);
    when(criteriaBuilder.equal(gameIdPath, gameStatsIdPath)).thenReturn(idPredicate);
    doReturn(gameEndPath).when(join).get(GAME_END_PATH);
    when(criteriaBuilder.isNull(gameEndPath)).thenReturn(endPredicate);
    when(entityManager.createQuery(criteriaQuery)).thenReturn(typedQuery);
    when(typedQuery.getResultList()).thenReturn(List.of(game));

    List<HangmanGame> result = hangmanDao.getRunningGames();

    assertEquals(EXPECTED_RUNNING_GAMES, result.size());
    verify(criteriaQuery).where(idPredicate);
    verify(criteriaQuery).where(endPredicate);
  }
}
