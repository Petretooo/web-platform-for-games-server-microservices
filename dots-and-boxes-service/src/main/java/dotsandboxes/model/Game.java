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
import jakarta.persistence.OneToMany;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;
import org.springframework.hateoas.RepresentationModel;

/**
 * One played dots-and-boxes game: the board the room renders and the two players who took part.
 * Extends the hateoas representation model — the wire contract of the clients depends on the
 * base-class fields.
 */
@Entity
@Setter
@Getter
@NoArgsConstructor
public class Game extends RepresentationModel<Game> {

  /**
   * The unique id of the game.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "game_id")
  @JsonProperty
  private String id;

  /**
   * The username of the winner, null while the game runs.
   */
  @Column @JsonProperty private String winnerUsername;

  /**
   * The two players of the game; hidden from the wire to keep the room payload small.
   */
  @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
  @JoinColumn(name = "game_id")
  @JsonIgnore
  private Set<GameUser> users;
}
