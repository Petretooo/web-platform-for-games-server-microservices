package com.platform.hangman.repository.game;

import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaDelete;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import java.util.List;
import org.springframework.stereotype.Repository;

/**
 * The EntityManager implementation of {@link HangmanGameDao}.
 *
 * <p>Known quirk (preserved on purpose): {@link #getRunningGames()} joins the path
 * {@code game.gameStats} from the {@link com.platform.hangman.model.HangmanGame} root, but {@code HangmanGame}
 * has no {@code game} attribute — the query is expected to fail at runtime whenever the endpoint
 * is exercised. Fixing it would change the endpoint behavior, so it is reported instead.
 */
@Repository
public class HangmanDaoImpl implements HangmanGameDao {

  @PersistenceContext private EntityManager entityManager;

  @Override
  public HangmanGame get(String id) {
    return entityManager.find(HangmanGame.class, id);
  }

  @Override
  public HangmanGame getForUpdate(String id) {
    return entityManager.find(HangmanGame.class, id, LockModeType.PESSIMISTIC_WRITE);
  }

  @Override
  public void remove(String gameId) {
    CriteriaBuilder criteriaBuilder = entityManager.getCriteriaBuilder();
    CriteriaDelete<HangmanGame> criteriaDelete =
        criteriaBuilder.createCriteriaDelete(HangmanGame.class);
    Root<HangmanGame> root = criteriaDelete.from(HangmanGame.class);
    criteriaDelete.where(criteriaBuilder.equal(root.get("id"), gameId));
    entityManager.createQuery(criteriaDelete).executeUpdate();
  }

  @Override
  public List<HangmanGame> getRunningGames() {
    CriteriaBuilder criteriaBuilder = entityManager.getCriteriaBuilder();
    CriteriaQuery<HangmanGame> queryCriteria = criteriaBuilder.createQuery(HangmanGame.class);
    Root<HangmanGame> games = queryCriteria.from(HangmanGame.class);
    Join<HangmanGame, HangmanGameStats> joinStats = games.join("game.gameStats");
    queryCriteria.select(games);
    queryCriteria.where(
        criteriaBuilder.equal(games.get("game.id"), joinStats.get("gameStats.gameId")));
    queryCriteria.where(criteriaBuilder.isNull(joinStats.get("gameStats.gameEnd")));
    TypedQuery<HangmanGame> joinedResult = entityManager.createQuery(queryCriteria);
    return joinedResult.getResultList();
  }
}
