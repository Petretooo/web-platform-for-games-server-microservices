package hangman.service.rank;

import hangman.dto.RankingDto;
import hangman.dto.RankingDtoList;
import hangman.dto.User;
import hangman.model.HangmanGameStats;
import hangman.model.Ranking;
import hangman.model.UserStats;
import hangman.repository.rank.RankingDao;
import hangman.repository.rank.RankingSpecification;
import hangman.repository.rank.SearchCriteria;
import hangman.repository.rank.SearchOperation;
import hangman.util.UserServiceException;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

/**
 * The hangman leaderboard: one row per finished game records the player, the score, the word and
 * the date, and the top entries of all time and of the current month are resolved against the
 * user service before they travel over the wire.
 *
 * <p>Known quirk (preserved on purpose): the month filter is built through
 * {@link RankingSpecification} whose MATCH_START operation appends only a leading wildcard; the
 * date criteria use GREATER_THAN_EQUAL/LESS_THAN_EQUAL, so the quirk does not affect the month
 * list. Fixing the operation would change other searches, so it is reported instead.
 */
@Service
@Transactional
public class RankServiceImpl implements RankService {

  /**
   * The user-service URL listing every user. Hardcoded service URL kept byte-identical (reported).
   */
  static final String USER_SERVICE_URL = "http://user-service/api/v1/users";

  /**
   * The prefix of the error raised when a ranking row cannot be found.
   */
  static final String NOT_FOUND_PREFIX = "Rank not found: ";

  /**
   * The number of leaderboard rows the top lists are limited to.
   */
  static final int TOP_LIST_SIZE = 10;

  /**
   * The data-access object persisting and reading the ranking rows.
   */
  private final RankingDao rankDao;

  /**
   * The template used to resolve the users of the ranking rows.
   */
  private final RestTemplate restTemplate;

  /**
   * Constructs the service over the ranking DAO and the user template.
   *
   * @param rankDao the data-access object persisting and reading the ranking rows
   * @param restTemplate the template used to resolve the users of the ranking rows
   */
  public RankServiceImpl(RankingDao rankDao, RestTemplate restTemplate) {

    this.rankDao = rankDao;
    this.restTemplate = restTemplate;
  }

  @Override
  public Ranking saveRank(UserStats stat, HangmanGameStats gameStat) {

    boolean statMissing = stat == null;
    if (statMissing) {
      return null;
    }

    Ranking rank = new Ranking();
    rank.setIdUserRank(stat.getUserId());
    rank.setScore(stat.getScore());
    rank.setWord(gameStat.getGame().getCurrentWord());
    rank.setDate(gameStat.getGameStart());

    return rankDao.save(rank);
  }

  @Override
  public void removeFromRank(String rankId) {

    Ranking rank =
        rankDao
            .findById(rankId)
            .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_PREFIX + rankId));
    rankDao.delete(rank);
  }

  @Override
  public RankingDtoList getRankList() {

    List<User> users = fetchUsers();

    List<Ranking> ranks = rankDao.findTop10ByOrderByScoreDesc();
    attachUsersToRanks(ranks, users);

    List<RankingDto> rankingDtos =
        ranks.stream().map(RankingDto::fromRanking).collect(Collectors.toList());

    return toDtoList(rankingDtos);
  }

  @Override
  public RankingDtoList getRankByMonth() {

    LocalDate now = LocalDate.now();
    LocalDate start = now.withDayOfMonth(1);
    LocalDate end = now.withDayOfMonth(now.lengthOfMonth());

    RankingSpecification specification = new RankingSpecification();
    specification.add(new SearchCriteria("date", start, SearchOperation.GREATER_THAN_EQUAL));
    specification.add(new SearchCriteria("date", end, SearchOperation.LESS_THAN_EQUAL));

    List<User> users = fetchUsers();

    List<Ranking> ranks = rankDao.findAll(specification);
    attachUsersToRanks(ranks, users);

    List<RankingDto> rankingDtos =
        ranks.stream()
            .map(RankingDto::fromRanking)
            .sorted(Comparator.comparing(RankingDto::getScore).reversed())
            .limit(TOP_LIST_SIZE)
            .collect(Collectors.toList());

    return toDtoList(rankingDtos);
  }

  private List<User> fetchUsers() {

    ResponseEntity<User[]> response;

    try {
      response = restTemplate.getForEntity(USER_SERVICE_URL, User[].class);
    } catch (Exception e) {
      throw new UserServiceException(e.getMessage());
    }

    return Arrays.asList(response.getBody());
  }

  private void attachUsersToRanks(List<Ranking> ranks, List<User> users) {

    for (Ranking rank : ranks) {

      User user =
          users.stream()
              .filter(u -> u.getUserId().equals(rank.getIdUserRank()))
              .findFirst()
              .orElse(null);

      boolean userFound = user != null;
      if (userFound) {
        rank.setUser(user);
      }
    }

    ranks.removeIf(r -> r.getUser() == null);
  }

  private RankingDtoList toDtoList(List<RankingDto> rankingDtos) {

    RankingDtoList dtoList = new RankingDtoList();
    dtoList.setDtoList(rankingDtos);
    return dtoList;
  }
}
