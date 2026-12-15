package bookscrabble.model;

/**
 * Read-only view of the board. The rule components (validation, word collection, scoring)
 * depend only on this, so they cannot change the board and can be tested with any view.
 */
public interface BoardView {

	/** The tile at (row, col), or null if the square is empty or outside the board. */
	Tile tileAt(int row, int col);

	/** True while no tile has been placed yet (the next word is the first word of the game). */
	boolean isEmpty();
}
