package hangman.dto;

import hangman.util.GameRoomStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * A single message a player sends to a game room over the relay channel: who sent it, what they
 * sent (a letter try), when, and what kind of message it is.
 */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@ToString
public class GameRoomTryDto {

  /** The id of the user who sent the message. */
  private String userId;

  /** The display name of the sender. */
  private String senderName;

  /** The message content: the letter tried for a try message. */
  private String message;

  /** The date the message was sent. */
  private String date;

  /** The kind of message (join, try or leave). */
  private GameRoomStatus status;
}
