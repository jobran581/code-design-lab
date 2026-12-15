package bookscrabble.model;

/**
 * "boardLegal": checks that a Word may be placed on the board geometrically,
 * without looking at the dictionary or the score.
 */
public class PlacementValidator {

	/** Minimum length of a placed word. Single letters are not words in this game. */
	public static final int MIN_WORD_LENGTH = 2;

	public boolean isLegal(BoardView board, Word w) {
		return w != null
				&& w.length() >= MIN_WORD_LENGTH
				&& insideBoard(w)
				&& placesAtLeastOneTile(w)
				&& matchesBoard(board, w)
				&& isComplete(board, w)
				&& (board.isEmpty() ? coversStar(w) : leansOnExistingTile(board, w));
	}

	/** The whole word is inside the 15x15 board. */
	private boolean insideBoard(Word w) {
		return BonusLayout.inside(w.rowAt(0), w.colAt(0))
				&& BonusLayout.inside(w.rowAt(w.length() - 1), w.colAt(w.length() - 1));
	}

	/** A move must put at least one new tile on the board. */
	private boolean placesAtLeastOneTile(Word w) {
		for (int i = 0; i < w.length(); i++)
			if (w.tileAt(i) != null)
				return true;
		return false;
	}

	/**
	 * New tiles go only on empty squares (no replacing existing tiles), and every null
	 * ("take it from the board") really has a tile under it.
	 */
	private boolean matchesBoard(BoardView board, Word w) {
		for (int i = 0; i < w.length(); i++) {
			boolean occupied = board.tileAt(w.rowAt(i), w.colAt(i)) != null;
			if (w.tileAt(i) != null && occupied)
				return false; // would replace an existing tile
			if (w.tileAt(i) == null && !occupied)
				return false; // a gap in the word
		}
		return true;
	}

	/**
	 * The squares right before and right after the word (in its direction) are empty;
	 * otherwise the real word on the board would be longer than the Word described.
	 */
	private boolean isComplete(BoardView board, Word w) {
		int dr = w.isVertical() ? 1 : 0, dc = w.isVertical() ? 0 : 1;
		int beforeR = w.getRow() - dr, beforeC = w.getCol() - dc;
		int afterR = w.rowAt(w.length() - 1) + dr, afterC = w.colAt(w.length() - 1) + dc;
		return board.tileAt(beforeR, beforeC) == null && board.tileAt(afterR, afterC) == null;
	}

	/** The first word must pass through the center (star) square. */
	private boolean coversStar(Word w) {
		for (int i = 0; i < w.length(); i++)
			if (w.rowAt(i) == BonusLayout.CENTER && w.colAt(i) == BonusLayout.CENTER)
				return true;
		return false;
	}

	/** Like a crossword: the word overlaps an existing tile or touches one with a new tile. */
	private boolean leansOnExistingTile(BoardView board, Word w) {
		for (int i = 0; i < w.length(); i++) {
			int r = w.rowAt(i), c = w.colAt(i);
			if (w.tileAt(i) == null)
				return true; // overlaps an existing tile
			if (board.tileAt(r - 1, c) != null || board.tileAt(r + 1, c) != null
					|| board.tileAt(r, c - 1) != null || board.tileAt(r, c + 1) != null)
				return true; // adjacent to an existing tile
		}
		return false;
	}
}
