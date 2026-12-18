package dotsandboxes.model;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import lombok.Data;

/**
 * The composite id of a {@link GameBox}: the game and the box the row joins.
 */
@Embeddable
@Data
public class GameBoxId implements Serializable {

  /**
   * The serialization version id of the composite id.
   */
  private static final long serialVersionUID = -8211037076506847219L;

  /**
   * The id of the game the row belongs to.
   */
  private String gameId;

  /**
   * The id of the box the row belongs to.
   */
  private String boxId;
}
