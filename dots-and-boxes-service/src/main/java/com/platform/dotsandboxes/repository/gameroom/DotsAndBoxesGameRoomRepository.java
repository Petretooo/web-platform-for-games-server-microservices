package com.platform.dotsandboxes.repository.gameroom;

import com.platform.dotsandboxes.model.GameRoom;
import java.util.List;
import java.util.Optional;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * The persistence access to the game rooms: the lobbies players join and the moves they play in,
 * stored as Neo4j nodes linked to their game via the {@code PLAYS_ON} relationship.
 */
@Repository
public interface DotsAndBoxesGameRoomRepository extends Neo4jRepository<GameRoom, String> {

  /** Cypher fragment matching one room by its {@code gameRoomId} property. */
  String MATCH_ROOM_BY_GAME_ROOM_ID = "MATCH (room:GameRoom {gameRoomId: $gameRoomId}) ";

  /** Cypher fragment returning the matched room. */
  String RETURN_ROOM = "RETURN room";

  /** Cypher fragment bumping the room version (legacy rooms count as version 0). */
  String VERSION_BUMP = "room.version = coalesce(room.version, 0) + 1 ";

  /** Name of the {@code gameRoomId} query parameter. */
  String PARAM_GAME_ROOM_ID = "gameRoomId";

  /** Name of the {@code expectedVersion} query parameter. */
  String PARAM_EXPECTED_VERSION = "expectedVersion";

  /**
   * Finds one room by its id together with the game it is played on. The room id is the entity
   * id, so the CRUD findById performs the lookup — and SDN expands the {@code PLAYS_ON}
   * relationship automatically, materialising the game for the join, leave, board and move paths.
   * A derived method must not be used here: the derived-query machinery resolves the
   * method-name subjects case-sensitively and {@code GameRoomId} never matches the field-based
   * property {@code gameRoomId}.
   *
   * @param gameRoomId the id of the room to find
   * @return the room with the given id, null when no such room exists
   */
  default GameRoom findByGameRoomId(String gameRoomId) {

    return this.findById(gameRoomId).orElse(null);
  }

  /**
   * Finds every room still accepting moves. An explicit Cypher query for the same reason as
   * above: the derived subject {@code Active} never matches the property {@code active}.
   *
   * @return the rooms whose {@code active} flag is true
   */
  @Query("MATCH (room:GameRoom {active: true}) RETURN room")
  List<GameRoom> findByActiveTrue();

  /**
   * Atomically claims the right to move in one room (GAME-12): the single conditional write that
   * serializes concurrent moves. The claim succeeds only when the room is still active, both
   * players are seated, the sender is a member on turn, and the room version still equals the
   * version the caller validated against - a concurrent move that already bumped the version
   * makes this claim match nothing. On success the version is bumped in the same statement, so
   * exactly one of two parallel claims of the same edge wins; the loser re-reads and retries.
   * Legacy rooms without a version property count as version 0.
   *
   * @param gameRoomId the id of the room to claim
   * @param expectedVersion the room version the caller validated against
   * @param senderId the id of the player claiming the move
   * @return the claimed room, empty when the claim lost or the room is no longer playable
   */
  @Query(
      MATCH_ROOM_BY_GAME_ROOM_ID
          + "WHERE coalesce(room.version, 0) = $expectedVersion "
          + "AND room.active = true "
          + "AND room.firstUser IS NOT NULL AND room.secondUser IS NOT NULL "
          + "AND (toLower(room.firstUser) = toLower($senderId) "
          + "OR toLower(room.secondUser) = toLower($senderId)) "
          + "AND (room.currentTurnUserId IS NULL "
          + "OR toLower(room.currentTurnUserId) = toLower($senderId)) "
          + "SET room.version = coalesce(room.version, 0) + 1 "
          + RETURN_ROOM)
  Optional<GameRoom> claimMove(
      @Param(PARAM_GAME_ROOM_ID) String gameRoomId,
      @Param(PARAM_EXPECTED_VERSION) long expectedVersion,
      @Param("senderId") String senderId);

  /**
   * Closes one room only while it is still active (GAME-12): the conditional write that makes
   * finalization exactly-once - a second close matches nothing and is a no-op instead of
   * overwriting the recorded winner. Bumps the version in the same statement.
   *
   * @param roomId the id of the room to close
   * @return the closed room, empty when the room was already inactive
   */
  @Query(
      "MATCH (room:GameRoom {gameRoomId: $roomId}) "
          + "WHERE room.active = true "
          + "SET room.active = false, room.roomState = 'FINISHED', "
          + VERSION_BUMP
          + RETURN_ROOM)
  Optional<GameRoom> closeRoomIfActive(@Param("roomId") String roomId);

  /**
   * Seats one player in the first free slot (RT-04) as a version compare-and-swap: the single
   * conditional write that serializes simultaneous joins. The claim succeeds only when the room
   * is still active and non-terminal, the player is not already seated, a slot is free, and the
   * room version still equals the caller's read - a concurrent join that already bumped the
   * version makes this claim match nothing, so the caller re-reads and retries against the new
   * state instead of overwriting the other player's slot. On success the slot, its readiness
   * flag, the turn (first player starts once the room is full) and the lifecycle state
   * (CREATED/READY demote to WAITING) are set and the version is bumped in the same statement.
   * Legacy rooms without a version property count as version 0.
   *
   * @param gameRoomId the id of the room to join
   * @param expectedVersion the room version the caller validated against
   * @param userId the id of the player joining
   * @return the seated room, empty when the claim lost, the room is full, or the player is
   *     already seated
   */
  @Query(
      MATCH_ROOM_BY_GAME_ROOM_ID
          + "WHERE coalesce(room.version, 0) = $expectedVersion AND room.active = true "
          + "AND coalesce(room.roomState, 'CREATED') NOT IN ['FINISHED', 'ABANDONED', 'EXPIRED'] "
          + "AND NOT (toLower(coalesce(room.firstUser, '')) = toLower($userId) "
          + "OR toLower(coalesce(room.secondUser, '')) = toLower($userId)) "
          + "AND (room.firstUser IS NULL OR room.secondUser IS NULL) "
          + "SET room.firstUser = CASE WHEN room.firstUser IS NULL THEN $userId "
          + "ELSE room.firstUser END, "
          + "room.secondUser = CASE WHEN room.firstUser IS NULL THEN room.secondUser "
          + "WHEN room.secondUser IS NULL THEN $userId ELSE room.secondUser END, "
          + "room.firstUserReady = CASE WHEN room.firstUser IS NULL THEN false "
          + "ELSE coalesce(room.firstUserReady, false) END, "
          + "room.secondUserReady = CASE WHEN room.firstUser IS NULL "
          + "THEN coalesce(room.secondUserReady, false) "
          + "WHEN room.secondUser IS NULL THEN false "
          + "ELSE coalesce(room.secondUserReady, false) END, "
          + "room.currentTurnUserId = CASE WHEN room.firstUser IS NULL "
          + "THEN room.currentTurnUserId WHEN room.secondUser IS NULL THEN room.firstUser "
          + "ELSE room.currentTurnUserId END, "
          + "room.roomState = CASE WHEN coalesce(room.roomState, 'CREATED') IN ['CREATED', 'READY'] "
          + "THEN 'WAITING' ELSE room.roomState END, "
          + VERSION_BUMP
          + RETURN_ROOM)
  Optional<GameRoom> joinRoomClaim(
      @Param(PARAM_GAME_ROOM_ID) String gameRoomId,
      @Param(PARAM_EXPECTED_VERSION) long expectedVersion,
      @Param("userId") String userId);

  /**
   * Persists one player's readiness (GAME-13) as a version compare-and-swap: the flag is set
   * only when the room is still active and the version still matches the caller's read, so a
   * concurrent move or close cannot be overwritten by a stale readiness write.
   *
   * @param gameRoomId the id of the room
   * @param expectedVersion the room version the caller validated against
   * @param userId the id of the player marking themselves ready
   * @return the updated room, empty when the claim lost or the room is no longer playable
   */
  @Query(
      MATCH_ROOM_BY_GAME_ROOM_ID
          + "WHERE coalesce(room.version, 0) = $expectedVersion AND room.active = true "
          + "AND (toLower(room.firstUser) = toLower($userId) "
          + "OR toLower(room.secondUser) = toLower($userId)) "
          + "SET room.firstUserReady = CASE WHEN toLower(room.firstUser) = toLower($userId) "
          + "THEN true ELSE coalesce(room.firstUserReady, false) END, "
          + "room.secondUserReady = CASE WHEN toLower(room.secondUser) = toLower($userId) "
          + "THEN true ELSE coalesce(room.secondUserReady, false) END, "
          + VERSION_BUMP
          + RETURN_ROOM)
  Optional<GameRoom> markReadyClaim(
      @Param(PARAM_GAME_ROOM_ID) String gameRoomId,
      @Param(PARAM_EXPECTED_VERSION) long expectedVersion,
      @Param("userId") String userId);

  /**
   * Moves a room from one lifecycle state to another (GAME-13) as a version compare-and-swap
   * guarded by the current state, so only the expected transition is applied.
   *
   * @param gameRoomId the id of the room
   * @param expectedVersion the room version the caller validated against
   * @param fromState the state the room must currently be in
   * @param toState the state to move to
   * @param active whether the room stays active in the new state
   * @return the updated room, empty when the claim lost
   */
  @Query(
      MATCH_ROOM_BY_GAME_ROOM_ID
          + "WHERE coalesce(room.version, 0) = $expectedVersion "
          + "AND coalesce(room.roomState, 'CREATED') = $fromState "
          + "SET room.roomState = $toState, room.active = $active, "
          + VERSION_BUMP
          + RETURN_ROOM)
  Optional<GameRoom> transitionRoomState(
      @Param(PARAM_GAME_ROOM_ID) String gameRoomId,
      @Param(PARAM_EXPECTED_VERSION) long expectedVersion,
      @Param("fromState") String fromState,
      @Param("toState") String toState,
      @Param("active") boolean active);
}
