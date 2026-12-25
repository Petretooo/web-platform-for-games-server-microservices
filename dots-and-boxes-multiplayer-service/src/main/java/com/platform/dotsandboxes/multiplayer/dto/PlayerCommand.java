package com.platform.dotsandboxes.multiplayer.dto;

/**
 * The player joining or marking ready in a room, sent to the game service's
 * players and ready endpoints (GAME-13).
 */
public record PlayerCommand(String userId) {}
