package com.platform.hangman.service.rank;

import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.RankingDto;
import com.platform.hangman.dto.RankingDtoList;
import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.model.Ranking;
import com.platform.hangman.model.UserStats;
import com.platform.hangman.repository.rank.RankingDao;
import com.platform.hangman.repository.rank.RankingSpecification;
import com.platform.hangman.repository.rank.SearchCriteria;
import com.platform.hangman.repository.rank.SearchOperation;
import com.platform.hangman.util.UserServiceException;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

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
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RankServiceImpl implements RankService {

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
  private final UserServiceClient userServiceClient;

  @Transactional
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

  @Transactional
  @Override
  public void removeFromRank(String rankId) {

    Ranking rank =
        rankDao
            .findById(rankId)
            .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_PREFIX + rankId));
    rankDao.delete(rank);
  }

  @Override
  public RankingDtoList getAllTimeRankings() {

    List<User> users = fetchUsers();

    List<Ranking> ranks = rankDao.findTop10ByOrderByScoreDesc();
    attachUsersToRanks(ranks, users);

    List<RankingDto> rankingDtos =
        ranks.stream().map(RankingDto::fromRanking).collect(Collectors.toList());

    return toDtoList(rankingDtos);
  }

  @Override
  public RankingDtoList getMonthlyRankings() {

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
            .sorted(Comparator.comparing(RankingDto::score).reversed())
            .limit(TOP_LIST_SIZE)
            .collect(Collectors.toList());

    return toDtoList(rankingDtos);
  }

  private List<User> fetchUsers() {
    try {
      return userServiceClient.findAll();
    } catch (RestClientException e) {
      throw new UserServiceException(e.getMessage(), e);
    }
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
