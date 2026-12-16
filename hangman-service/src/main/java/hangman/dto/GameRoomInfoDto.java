package hangman.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import hangman.util.GameStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
public class GameRoomInfoDto {

	private String gameRoomId;
	private String gameRoomName;
	private String gameTitle;
	// P0 fix: the room's secret word must not be serialized to clients/relays.
	@JsonIgnore
	private String word;
	private RoomUserDto firstUser;
	private RoomUserDto secondUser;
	private String winnerId;
	private String loserId;
	private GameStatus gameStatus;
}
