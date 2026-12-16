package hangman.dto;

import java.time.LocalDate;


import com.fasterxml.jackson.annotation.JsonIgnore;

import hangman.model.Ranking;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RankingDto {

		private String id;
		private String idUserRank;
		@JsonIgnore
	private User user;
		private String username;
		private String word;
		private int score;
		private LocalDate date;
	
	public static RankingDto fromRanking(Ranking rank) {
		RankingDto dto = new RankingDto();
		dto.setId(rank.getId());
		dto.setIdUserRank(rank.getIdUserRank());
		dto.setUsername(rank.getUser().getUsername());
		dto.setUser(rank.getUser());
		dto.setScore(rank.getScore());
		dto.setWord(rank.getWord());
		dto.setDate(rank.getDate());
		return dto;
	}
}
