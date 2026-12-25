package com.platform.common.stomp;

/**
 * The STOMP protocol contract shared by the four STOMP services (RT-01): the payload version,
 * destination prefixes, status vocabularies and size limits every client and server must agree
 * on. The human-readable contract lives in {@code docs/STOMP-PROTOCOL-CONTRACT.md} and the
 * machine-readable fixtures in {@code docs/stomp-contract/fixtures.json}; both are guarded by
 * the per-service {@code StompContractFixturesTest} suites, so this class, the fixtures and the
 * live {@code @MessageMapping} destinations cannot drift apart silently.
 *
 * <p>Version 1 keeps the existing wire shapes: payloads are bare DTOs, not wrapped in an
 * envelope. The {@code version}, {@code sequence} and {@code actor} fields are reserved for the
 * envelope RT-03 will introduce on reconnect; until then they are optional, clients and servers
 * ignore unknown fields, and a payload carrying a {@code version} other than {@link #VERSION} is
 * dropped by the frontend broadcast gate instead of being applied.
 */
public final class StompProtocol {

  /**
   * The contract version. Payloads without a {@code version} field are version 1.
   */
  public static final int VERSION = 1;

  /**
   * Prefix of destinations clients send messages to; the broker strips it before dispatching to
   * the {@code @MessageMapping} handlers.
   */
  public static final String APPLICATION_DESTINATION_PREFIX = "/app";

  /**
   * Prefix of user-specific destinations, scoped to the connected principal by the broker.
   */
  public static final String USER_DESTINATION_PREFIX = "/user";

  /**
   * Maximum STOMP SEND payload in bytes (SEC-13): game moves and chat messages are small; a
   * larger frame is abuse and is rejected by {@code StompChannelInterceptor} before any handler
   * sees it. Chat text is additionally capped at 500 characters by the chat service (CHAT-05).
   */
  public static final int MAX_SEND_PAYLOAD_BYTES = 16_384;

  /**
   * The room-message statuses every game and chat payload carries in its {@code status} field.
   * An unknown status is rejected safely: the enum deserialization fails and the sender receives
   * a STOMP ERROR frame, with no broadcast and no state change.
   */
  public static final String[] ROOM_STATUSES = {"JOIN", "MESSAGE", "LEAVE"};

  /**
   * The lobby statuses a client sends in a lobby payload's {@code senderStatus} field. Lobby
   * handlers treat any other value as a no-op and leave the lobby untouched.
   */
  public static final String[] LOBBY_STATUSES = {"JOIN", "READY"};

  private StompProtocol() {}
}
