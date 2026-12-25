package com.platform.dotsandboxes.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/**
 * One accepted edge move persisted for idempotency (GAME-14): the result produced by the first
 * submission of a {@code moveId} is stored verbatim, so a retry with the same id returns the
 * same result instead of applying the move twice. The node id combines the room and the move id,
 * so the store itself rejects a second submission of the same key.
 */
@Node("ProcessedMove")
@Setter
@Getter
@NoArgsConstructor
public class ProcessedMove {

  /** The unique id of the stored command: {@code <gameRoomId>:<moveId>}. */
  @Id private String id;

  /** The room the move was played in. */
  private String gameRoomId;

  /** The client-generated idempotency key of the move. */
  private String moveId;

  /** The id of the player who submitted the move. */
  private String senderId;

  /** The serialized result returned for the first submission. */
  private String resultJson;

  /** The room version produced by the move. */
  private long resultingVersion;
}
