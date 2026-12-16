package dotsandboxes.model;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class GameBox {
	
	@EmbeddedId
	private GameBoxId gameBoxId;
	
	@ManyToOne
	@MapsId("gameId")
	@JoinColumn(name="game_id")
	@JsonProperty
	Game game;
	
	@ManyToOne
	@MapsId("boxId")
	@JoinColumn(name="box_id")
	@JsonProperty
	Box box;
	
	@Column
	@JsonProperty
	boolean isBoxAvailable;
	
	@Column
	@JsonProperty
	private String userId;
}
