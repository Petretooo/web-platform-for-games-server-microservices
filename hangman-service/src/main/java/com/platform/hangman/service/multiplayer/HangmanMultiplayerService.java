package com.platform.hangman.service.multiplayer;

import com.platform.hangman.dto.GameRoomInfoDto;
import com.platform.hangman.dto.GameRoomResultsDto;
import com.platform.hangman.dto.GameRoomTryDto;

/**
 * The contract for the multiplayer hangman matches: checking the relayed room state and try, and
 * recording the try inside the room.
 */
public interface HangmanMultiplayerService {

  /**
   * Checks the relayed room state and try and returns the recorded match result. The games are
   * re-read from the database so the win/lose evaluation is server-side only.
   *
   * @param infoDto the relayed room state
   * @param message the relayed try
   * @return the match result
   */
  GameRoomResultsDto checkGameRoom(GameRoomInfoDto infoDto, GameRoomTryDto message);

  /**
   * Records the relayed try inside the room and returns the updated room state.
   *
   * @param gameRoomId the id of the room the try is made in
   * @param message the try that was made
   * @return the updated room state
   */
  GameRoomInfoDto makeTry(String gameRoomId, GameRoomTryDto message);
}
