package hangman.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import hangman.model.Ranking;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/**
 * One row of the hangman leaderboard as sent to clients. The full {@link User} object is
 * {@code @JsonIgnore}-d (only its username travels on the wire) and the row is built from a
 * persisted {@link Ranking} through the {@link #fromRanking} factory.
 */
@Getter
@Setter
public class RankingDto {

  /** The database identifier of the rank entry. */
  private String id;

  /** The id of the user the rank entry belongs to. */
  private String idUserRank;

  /** The user behind the rank entry; never serialized, only the username travels. */
  @JsonIgnore private User user;

  /** The username of the ranked user. */
  private String username;

  /** The word the user solved to earn the score. */
  private String word;

  /** The score the user earned. */
  private int score;

  /** The date the score was earned. */
  private LocalDate date;

  /**
   * Builds the wire row from a persisted ranking, copying the username of its user.
   *
   * @param rank the persisted ranking to convert
   * @return the leaderboard row for the ranking
   */
  public static RankingDto fromRanking(Ranking rank) {
    RankingDto dto = new RankingDto();
    dto.setId(rank.getId());
    dto.setIdUserRank(rank.getIdUserRank());
    dto.setUsername(rank.getUser().getUsername());
    dto.setUser(rank.getUser());
    dto.setScore(rank.getScore());
    dto.setWord(rank.getWord());
    dto.setDate(rank.getDate());
    return dto;
  }
}
