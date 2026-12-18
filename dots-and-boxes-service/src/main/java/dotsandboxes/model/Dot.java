package dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * One dot of the dots-and-boxes board: the grid corner every edge connects, addressed by its
 * axis coordinates.
 */
@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Dot {

  /**
   * The unique id of the dot.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "dot_id")
  @JsonProperty
  private String dotId;

  /**
   * The column coordinate of the dot, the letter of its name.
   */
  @Column @JsonProperty private String xAxis;

  /**
   * The row coordinate of the dot, the number of its name.
   */
  @Column @JsonProperty private String yAxis;
}
