package dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import lombok.Data;

/**
 * The composite id of a {@link GameUser}: the game and the user the row joins.
 */
@Embeddable
@Data
public class GameUserId implements Serializable {

  /**
   * The serialization version id of the composite id.
   */
  private static final long serialVersionUID = 1L;

  /**
   * The id of the game the row belongs to.
   */
  @Column(name = "game_id")
  @JsonProperty
  private String gameId;

  /**
   * The id of the user the row belongs to.
   */
  private String userId;
}
