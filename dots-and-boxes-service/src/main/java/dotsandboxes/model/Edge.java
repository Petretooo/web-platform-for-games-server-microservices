package dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;
import org.springframework.hateoas.RepresentationModel;

/**
 * One edge of the dots-and-boxes board: the segment connecting two dots, drawn by one player and
 * rendered at its position on the board. Extends the hateoas representation model — the wire
 * contract of the clients depends on the base-class fields.
 */
@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Edge extends RepresentationModel<Edge> {

  /**
   * The unique id of the edge.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "edge_id")
  @JsonProperty
  String edgeId;

  /**
   * The id of the game the edge belongs to.
   */
  @Column @JsonProperty private String gameId;

  /**
   * The box the edge bounds.
   */
  @ManyToOne
  @JoinColumn(name = "box_id")
  private Box box;

  /**
   * The dot the edge starts at.
   */
  @ManyToOne
  @JoinColumn(name = "from_dot_id")
  private Dot fromDot;

  /**
   * The dot the edge ends at.
   */
  @ManyToOne
  @JoinColumn(name = "to_dot_id")
  private Dot toDot;

  /**
   * Whether the edge is still undrawn (available) or already drawn by a player.
   */
  @Column @JsonProperty private boolean isEdgeAvailable;

  /**
   * The id of the player who drew the edge, null while the edge is undrawn.
   */
  @Column @JsonProperty private String userId;

  /**
   * The position of the edge on the board, in render order.
   */
  @Column @JsonProperty private int orderEdge;
}
