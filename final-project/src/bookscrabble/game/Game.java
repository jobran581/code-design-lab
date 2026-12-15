package bookscrabble.game;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import bookscrabble.model.Board;
import bookscrabble.model.Tile;
import bookscrabble.model.Word;

/**
 * The simplified game rules of the specification, on top of Board and Bag:
 *  1-3. each player draws a tile; the order is by letter (smallest first); the tiles go back;
 *  4.   each player draws 7 tiles;
 *  5-6. on his turn a player places a word made of his own tiles, scores, and refills to 7;
 *  7.   a player who cannot (or does not want to) place a word passes;
 *  8.   the game ends after N rounds.
 * The board itself checks placement, dictionary and score (including the first-word star bonus).
 */
public class Game {

	public static final int RACK_SIZE = 7;

	private final Board board;
	private final Tile.Bag bag;
	private final List<Player> players = new ArrayList<>();
	private final int rounds;
	private int turn = 0;   // index into players (already in playing order)
	private int round = 0;  // completed rounds

	public Game(Board board, Tile.Bag bag, int rounds, String... playerNames) {
		if (playerNames.length == 0)
			throw new IllegalArgumentException("at least one player is required");
		if (rounds <= 0)
			throw new IllegalArgumentException("rounds must be positive");
		this.board = board;
		this.bag = bag;
		this.rounds = rounds;
		decideOrder(playerNames);
		for (Player p : players)
			refill(p);
	}

	/** Rules 1-3: draw one tile each, order by letter, return the tiles. Ties keep the joining order. */
	private void decideOrder(String[] names) {
		List<Player> joined = new ArrayList<>();
		List<Tile> drawn = new ArrayList<>();
		for (String n : names) {
			joined.add(new Player(n));
			drawn.add(bag.getRand());
		}
		List<Integer> idx = new ArrayList<>();
		for (int i = 0; i < joined.size(); i++)
			idx.add(i);
		idx.sort(Comparator.comparingInt(i -> drawn.get(i) == null ? Character.MAX_VALUE : drawn.get(i).letter));
		for (int i : idx)
			players.add(joined.get(i));
		for (Tile t : drawn)
			bag.put(t);
	}

	private void refill(Player p) {
		while (p.rack().size() < RACK_SIZE) {
			Tile t = bag.getRand();
			if (t == null)
				return; // the bag is empty
			p.rack().add(t);
		}
	}

	public Player currentPlayer() {
		return players.get(turn);
	}

	/** Players in playing order. */
	public List<Player> getPlayers() {
		return new ArrayList<>(players);
	}

	public Board getBoard() {
		return board;
	}

	public int getRound() {
		return round;
	}

	public boolean isOver() {
		return round >= rounds;
	}

	/**
	 * The current player places a word. Returns the score, or 0 if the move was rejected
	 * (tiles not in the rack, illegal on the board, or not in the dictionary). A rejected
	 * move changes nothing and the player may try again or pass.
	 */
	public int play(Word w) {
		if (isOver())
			throw new IllegalStateException("the game is over");
		Player p = currentPlayer();
		List<Tile> newTiles = new ArrayList<>();
		for (Tile t : w.getTiles())
			if (t != null)
				newTiles.add(t);
		if (!hasTiles(p, newTiles))
			return 0;
		int score = board.tryPlaceWord(w);
		if (score == 0)
			return 0;
		for (Tile t : newTiles)
			p.rack().remove(t);
		p.addScore(score);
		refill(p);
		nextTurn();
		return score;
	}

	/** Rule 7: the current player skips his turn. */
	public void pass() {
		if (isOver())
			throw new IllegalStateException("the game is over");
		nextTurn();
	}

	private boolean hasTiles(Player p, List<Tile> needed) {
		List<Tile> rack = new ArrayList<>(p.rack());
		for (Tile t : needed)
			if (!rack.remove(t)) // remove one occurrence; a letter used twice must be there twice
				return false;
		return true;
	}

	private void nextTurn() {
		turn++;
		if (turn == players.size()) {
			turn = 0;
			round++;
		}
	}

	/** The player(s) with the highest score. */
	public List<Player> leaders() {
		int best = players.stream().mapToInt(Player::getScore).max().orElse(0);
		List<Player> result = new ArrayList<>();
		for (Player p : players)
			if (p.getScore() == best)
				result.add(p);
		return result;
	}
}
