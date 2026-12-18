package dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * One square of the dots-and-boxes board: named after its four corner dots, drawn by one player
 * and rendered at its position on the board.
 */
@Entity
@Setter
@Getter
@NoArgsConstructor
public class Box {

  /**
   * The unique id of the box.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "box_id")
  @JsonProperty
  private String boxId;

  /**
   * The name encoding the four corner dots of the box.
   */
  @Column @JsonProperty private String boxName;

  /**
   * The four edges bounding the box.
   */
  @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
  @JoinColumn(name = "box_id")
  @JsonProperty
  private List<Edge> edges;

  /**
   * The position of the box on the board, in render order.
   */
  @Column @JsonProperty private int orderBox;
}
