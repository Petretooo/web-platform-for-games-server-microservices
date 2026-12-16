package dotsandboxes.model;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "game_user")
@Setter
@Getter
@AllArgsConstructor
@RequiredArgsConstructor
public class GameUser {
	
	@EmbeddedId
	private GameUserId dotsAndBoxesGameUserId;

}


