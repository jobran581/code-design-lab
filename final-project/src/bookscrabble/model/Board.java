package bookscrabble.model;

import java.util.ArrayList;

/**
 * The 15x15 game board.
 *
 * Board keeps the state (which tile is where) and coordinates the rules, but each rule lives
 * in its own class (Single Responsibility): PlacementValidator ("boardLegal"),
 * WordCollector ("getWords"), ScoreCalculator ("getScore") and a WordValidator for the
 * dictionary. Only tryPlaceWord changes the board.
 */
public class Board implements BoardView {

	public static final int SIZE = BonusLayout.SIZE;

	private final Tile[][] grid = new Tile[SIZE][SIZE];
	private int tileCount = 0;

	private final PlacementValidator placementValidator = new PlacementValidator();
	private final WordCollector wordCollector = new WordCollector();
	private final ScoreCalculator scoreCalculator = new ScoreCalculator();
	private volatile WordValidator dictionary;

	/** A board whose dictionary accepts every word (milestone 1). */
	public Board() {
		this(WordValidator.ACCEPT_ALL);
	}

	/** A board that checks words with the given dictionary, e.g. new Board(dictionary::query). */
	public Board(WordValidator dictionary) {
		this.dictionary = dictionary == null ? WordValidator.ACCEPT_ALL : dictionary;
	}

	public void setDictionary(WordValidator dictionary) {
		this.dictionary = dictionary == null ? WordValidator.ACCEPT_ALL : dictionary;
	}

	// ---------------- read-only view ----------------

	@Override
	public synchronized Tile tileAt(int row, int col) {
		return BonusLayout.inside(row, col) ? grid[row][col] : null;
	}

	@Override
	public synchronized boolean isEmpty() {
		return tileCount == 0;
	}

	/** A copy of the board (null = empty square). Tiles are immutable, so copying the arrays is enough. */
	public synchronized Tile[][] getTiles() {
		Tile[][] copy = new Tile[SIZE][];
		for (int r = 0; r < SIZE; r++)
			copy[r] = grid[r].clone();
		return copy;
	}

	// ---------------- the rules (no side effects) ----------------

	public synchronized boolean boardLegal(Word w) {
		return placementValidator.isLegal(this, w);
	}

	/** Whether the word (with board tiles filled in for nulls) is in the game's dictionary. */
	public boolean dictionaryLegal(Word w) {
		String text = textOf(w);
		return text != null && dictionary.isLegal(text);
	}

	/** All new words that placing w would create, including w itself. */
	public synchronized ArrayList<Word> getWords(Word w) {
		return wordCollector.collect(this, w);
	}

	/** Score of a single word including the bonus squares under it. */
	public synchronized int getScore(Word w) {
		return scoreCalculator.score(this, w);
	}

	// ---------------- the only method that changes the board ----------------

	/**
	 * Places the word if it is legal on the board and every word it creates is in the
	 * dictionary. Returns the total score of all created words, or 0 (and changes nothing).
	 */
	public synchronized int tryPlaceWord(Word w) {
		if (!boardLegal(w))
			return 0;
		ArrayList<Word> words = getWords(w);
		for (Word created : words)
			if (!dictionaryLegal(created))
				return 0;
		int total = 0;
		for (Word created : words)
			total += getScore(created);
		place(w);
		return total;
	}

	private void place(Word w) {
		for (int i = 0; i < w.length(); i++) {
			if (w.tileAt(i) != null) {
				grid[w.rowAt(i)][w.colAt(i)] = w.tileAt(i);
				tileCount++;
			}
		}
	}

	/** The letters of the word (nulls taken from the board), or null if a letter is missing. */
	private synchronized String textOf(Word w) {
		if (w == null)
			return null;
		char[] cs = new char[w.length()];
		for (int i = 0; i < cs.length; i++) {
			Tile t = w.tileAt(i) != null ? w.tileAt(i) : tileAt(w.rowAt(i), w.colAt(i));
			if (t == null)
				return null;
			cs[i] = t.letter;
		}
		return new String(cs);
	}

	/** A simple text picture of the board (for the console demo). */
	@Override
	public synchronized String toString() {
		StringBuilder sb = new StringBuilder("   ");
		for (int c = 0; c < SIZE; c++)
			sb.append(String.format("%3d", c));
		sb.append('\n');
		for (int r = 0; r < SIZE; r++) {
			sb.append(String.format("%2d ", r));
			for (int c = 0; c < SIZE; c++) {
				Tile t = grid[r][c];
				sb.append("  ").append(t != null ? t.letter : (r == BonusLayout.CENTER && c == BonusLayout.CENTER ? '*' : '.'));
			}
			sb.append('\n');
		}
		return sb.toString();
	}
}
