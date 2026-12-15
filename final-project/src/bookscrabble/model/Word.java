package bookscrabble.model;

import java.util.Arrays;
import java.util.Objects;

/**
 * A possible placement of a word on the board (a value object - it never places anything).
 *
 * tiles[i] == null means "the tile already on the board at this position is part of the word".
 * Example (from the specification): placing FARM through the existing R of HORN is
 * new Word({F, A, null, M}, 5, 7, true).
 */
public final class Word {

	private final Tile[] tiles;
	private final int row;
	private final int col;
	private final boolean vertical;

	public Word(Tile[] tiles, int row, int col, boolean vertical) {
		this.tiles = tiles == null ? new Tile[0] : tiles.clone(); // defensive copy: Word stays immutable
		this.row = row;
		this.col = col;
		this.vertical = vertical;
	}

	/** A copy of the tiles (null = existing board tile). */
	public Tile[] getTiles() {
		return tiles.clone();
	}

	public int getRow() {
		return row;
	}

	public int getCol() {
		return col;
	}

	public boolean isVertical() {
		return vertical;
	}

	public int length() {
		return tiles.length;
	}

	/** Row of the i-th letter of the word. */
	public int rowAt(int i) {
		return vertical ? row + i : row;
	}

	/** Column of the i-th letter of the word. */
	public int colAt(int i) {
		return vertical ? col : col + i;
	}

	/** The i-th tile (may be null). */
	public Tile tileAt(int i) {
		return tiles[i];
	}

	@Override
	public boolean equals(Object o) {
		if (this == o)
			return true;
		if (!(o instanceof Word))
			return false;
		Word w = (Word) o;
		return row == w.row && col == w.col && vertical == w.vertical && Arrays.equals(tiles, w.tiles);
	}

	@Override
	public int hashCode() {
		return 31 * Objects.hash(row, col, vertical) + Arrays.hashCode(tiles);
	}

	/** Letters of the word, with '_' for tiles that are taken from the board. */
	@Override
	public String toString() {
		StringBuilder sb = new StringBuilder();
		for (Tile t : tiles)
			sb.append(t == null ? '_' : t.letter);
		return sb + "@(" + row + "," + col + (vertical ? ",V)" : ",H)");
	}

	/**
	 * Convenience for tests, demos and input parsing: builds a Word from text using the
	 * shared flyweight tiles; '_' marks a letter that is already on the board.
	 */
	public static Word of(String text, int row, int col, boolean vertical) {
		Tile[] ts = new Tile[text.length()];
		for (int i = 0; i < ts.length; i++) {
			char c = text.charAt(i);
			if (c == '_')
				continue; // stays null: taken from the board
			ts[i] = Tile.Bag.tileOf(c);
			if (ts[i] == null)
				throw new IllegalArgumentException("not an English letter: '" + c + "'");
		}
		return new Word(ts, row, col, vertical);
	}
}
