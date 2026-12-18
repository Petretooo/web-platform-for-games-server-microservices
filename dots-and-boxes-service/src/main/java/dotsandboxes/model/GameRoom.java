package dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * One room two players share: the board they play on, both players with their scores and the
 * player whose turn it is.
 */
@Entity
@Setter
@Getter
@NoArgsConstructor
public class GameRoom {

  /**
   * The unique id of the room.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column
  @JsonProperty
  private String gameRoomId;

  /**
   * The display name of the room.
   */
  @Column @JsonProperty private String gameRoomName;

  /**
   * The title of the game played in the room.
   */
  @Column @JsonProperty private String gameTitle;

  /**
   * Whether the room still accepts moves.
   */
  @Column @JsonProperty private boolean active;

  /**
   * The game the room is played on; hidden from the wire to keep the payload small.
   */
  @OneToOne(fetch = FetchType.EAGER, optional = false, cascade = CascadeType.ALL)
  @JoinColumn(name = "game_id", referencedColumnName = "game_id")
  @JsonIgnore
  private Game game;

  /**
   * The id of the player who created the room.
   */
  @Column(name = "first_user_id")
  @JsonProperty
  private String firstUser;

  /**
   * The render symbol of the first player.
   */
  @Column @JsonProperty private String firstUserSymbol;

  /**
   * The number of boxes the first player owns.
   */
  @Column @JsonProperty private int firstUserScore;

  /**
   * The id of the player who joined the room second.
   */
  @Column(name = "second_user_id")
  @JsonProperty
  private String secondUser;

  /**
   * The render symbol of the second player.
   */
  @Column @JsonProperty private String secondUserSymbol;

  /**
   * The number of boxes the second player owns.
   */
  @Column @JsonProperty private int secondUserScore;

  /**
   * The id of the player whose turn it is; null when unassigned (legacy rooms). Server-enforced
   * turn order (Flyway V1.0.9): the first player starts once the room is full, completing a box
   * keeps the turn and a normal move passes it to the opponent.
   */
  @Column(name = "current_turn_user_id")
  @JsonProperty
  private String currentTurnUserId;
}
