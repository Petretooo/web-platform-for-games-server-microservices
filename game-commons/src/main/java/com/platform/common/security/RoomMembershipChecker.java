package com.platform.common.security;

/**
 * Authoritative room-membership check for STOMP authorization: whether the verified principal
 * occupies a slot in the given room. Services back this with their game-service room lookup;
 * unknown rooms and lookup failures deny membership.
 */
@FunctionalInterface
public interface RoomMembershipChecker {

  /**
   * @param username the verified principal's username
   * @param roomId the room to check
   * @return true when the principal is a member of the room
   */
  boolean isMember(String username, String roomId);
}
