package bookscrabble.game;

import java.util.ArrayList;
import java.util.List;

import bookscrabble.model.Tile;

/** A player: a name, a rack of up to 7 tiles and a score. */
public class Player {

	private final String name;
	private final List<Tile> rack = new ArrayList<>();
	private int score;

	public Player(String name) {
		this.name = name;
	}

	public String getName() {
		return name;
	}

	public int getScore() {
		return score;
	}

	/** A copy of the rack. */
	public List<Tile> getRack() {
		return new ArrayList<>(rack);
	}

	void addScore(int points) {
		score += points;
	}

	List<Tile> rack() {
		return rack;
	}

	@Override
	public String toString() {
		return name + " " + rack + " score=" + score;
	}
}
