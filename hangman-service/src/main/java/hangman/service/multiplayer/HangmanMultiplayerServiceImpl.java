package hangman.service.multiplayer;

import java.util.Arrays;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import hangman.dto.GameRoomInfoDto;
import hangman.dto.GameRoomResultsDto;
import hangman.dto.GameRoomTryDto;
import hangman.dto.RoomUserDto;
import hangman.dto.User;
import hangman.model.HangmanGame;
import hangman.model.HangmanGameRoom;
import hangman.model.HangmanGameStats;
import hangman.model.UserStats;
import hangman.service.game.HangmanGameService;
import hangman.service.gameroom.HangmanGameRoomService;
import hangman.service.gamestats.GameStatsService;
import hangman.service.rank.RankService;
import hangman.service.userstats.UserStatsService;
import hangman.util.GameStatus;
import hangman.util.UserServiceException;
import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
@Transactional
public class HangmanMultiplayerServiceImpl implements HangmanMultiplayerService {

	@Autowired
	private UserStatsService userStatsService;
	
	@Autowired
	private HangmanGameService gameService;
	
	@Autowired
	private HangmanGameRoomService gameRoomService;
	
	@Autowired
	private GameStatsService gameStatsService;
	
	@Autowired
	private RestTemplate restTemplate;
	
	@Autowired
	private RankService rankService;


	@Override
	public GameRoomResultsDto checkGameRoom(GameRoomInfoDto infoDto, GameRoomTryDto message) {

		// P0 fix: null-safe + membership guard. Previously a missing room NPEd
		// (infoDto.getGameRoomId() was dereferenced outside the null check) and
		// a non-member sender caused NoSuchElementException (500) from .get().
		if (infoDto == null || message == null) {
			return null;
		}

		String userId = message.getUserId();

		RoomUserDto userDto = Arrays.asList(infoDto.getFirstUser(), infoDto.getSecondUser()).stream()
				.filter(player -> player != null && player.getUserId() != null && player.getUserId().equalsIgnoreCase(userId))
				.findFirst().orElse(null);
		RoomUserDto competitorDto = Arrays.asList(infoDto.getFirstUser(), infoDto.getSecondUser()).stream()
				.filter(player -> player != null && player.getUserId() != null && !player.getUserId().equalsIgnoreCase(userId))
				.findFirst().orElse(null);

		// The acting player must be a room member and the room must have an opponent.
		if (userDto == null || competitorDto == null) {
			return null;
		}

		GameRoomResultsDto resultsDto = resultGame(infoDto.getGameRoomId(), userDto, competitorDto);

		return resultsDto;
	}

	private void saveMatchResults(HangmanGame game, GameStatus status) {
		
		HangmanGameStats gameStat = gameStatsService.updateGameStatsBuStatus(game.getId(), status);
		UserStats stat = userStatsService.update(game);
		rankService.saveRank(stat, gameStat);
	}
	
	public GameRoomResultsDto resultGame(String gameRoomId, RoomUserDto userDto, RoomUserDto competitorDto) {
		
		HangmanGameRoom room = this.gameRoomService.getGameRoom(gameRoomId);
		
		// P0 fix: re-read BOTH games from the database. The previous version
		// evaluated win/lose/draw from the client-relayed payload - which both
		// required leaking currentWord over the wire and allowed a fabricated
		// payload (invented numberTries/hiddenWord) to force results.
		HangmanGame userGame = gameService.getGame(userDto.getGameInfo().getId());
		HangmanGame competitorGame = gameService.getGame(competitorDto.getGameInfo().getId());
		
		boolean checkIsDraw = userGame.getNumberTries() <= 0 && competitorGame.getNumberTries() <= 0;
		boolean checkForMoreTries = userGame.getNumberTries() <= 0 && competitorGame.getNumberTries() >= 0;
		boolean checkWon = userGame.getCurrentWord().contentEquals(new String(userGame.getHiddenWord()));
		
		if (checkIsDraw) {
			saveMatchResults(userGame, GameStatus.DRAW);
			saveMatchResults(competitorGame, GameStatus.DRAW);
			room.setActive(false);
			return new GameRoomResultsDto(checkIsDraw);
		}else if(checkForMoreTries) {
			// P1 fix: the caller ran out of tries - declare the competitor the
			// winner, save BOTH players' stats and deactivate the room. The old
			// code returned userOutOfTriesId only: no WON/LOST stats were ever
			// recorded and the room stayed active forever (lobby pollution).
			saveMatchResults(userGame, GameStatus.LOST);
			saveMatchResults(competitorGame, GameStatus.WON);
			room.setActive(false);
			GameRoomResultsDto outOfTries = new GameRoomResultsDto(userDto.getUserId());
			outOfTries.setWinnerId(competitorDto.getUserId());
			outOfTries.setLoserId(userDto.getUserId());
			return outOfTries;
		}else if (checkWon) {
			saveMatchResults(userGame, GameStatus.WON);
			saveMatchResults(competitorGame ,GameStatus.LOST);
			room.setActive(false);
			return new GameRoomResultsDto(userDto.getUserId(), competitorDto.getUserId());
		}else {
			return null;
		}
	}
	
	@Override
	public GameRoomInfoDto makeTry(String gameRoomId, GameRoomTryDto message) {
		
		GameRoomInfoDto infoDto = this.gameRoomService.getGameRoomInfo(gameRoomId);
		
		User user = null;
		
		try {
			user = restTemplate.getForObject("http://user-service/api/v1/users/id/{id}", User.class, message.getUserId());
		} catch (Exception e) {
			throw new UserServiceException(e.getMessage());
		}
		
		RoomUserDto userDto = null;
		
		String userId = user.getUserId();
		
		if(infoDto != null) { 
			userDto = Arrays.asList(infoDto.getFirstUser(), infoDto.getSecondUser()).stream()
					.filter(player -> player.getUserId().equalsIgnoreCase(userId)).findFirst().get();
		}
		HangmanGame game = gameService.getGame(userDto.getGameInfo().getId());
		gameService.enterCharacter(game.getId(), message.getMessage());
		return infoDto;

	}

}
