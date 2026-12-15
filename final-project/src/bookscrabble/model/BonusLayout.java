package bookscrabble.model;

/** The fixed 15x15 layout of bonus squares (the standard Scrabble board, as in the specification). */
public final class BonusLayout {

	public static final int SIZE = 15;
	public static final int CENTER = 7;

	// one string per row: . normal, d double letter, t triple letter, D double word, T triple word, * star
	private static final String[] ROWS = {
			"T..d...T...d..T",
			".D...t...t...D.",
			"..D...d.d...D..",
			"d..D...d...D..d",
			"....D.....D....",
			".t...t...t...t.",
			"..d...d.d...d..",
			"T..d...*...d..T",
			"..d...d.d...d..",
			".t...t...t...t.",
			"....D.....D....",
			"d..D...d...D..d",
			"..D...d.d...D..",
			".D...t...t...D.",
			"T..d...T...d..T" };

	private static final Square[][] SQUARES = new Square[SIZE][SIZE];

	static {
		for (int r = 0; r < SIZE; r++)
			for (int c = 0; c < SIZE; c++)
				SQUARES[r][c] = toSquare(ROWS[r].charAt(c));
	}

	private BonusLayout() {
	}

	private static Square toSquare(char c) {
		switch (c) {
		case 'd': return Square.DOUBLE_LETTER;
		case 't': return Square.TRIPLE_LETTER;
		case 'D': return Square.DOUBLE_WORD;
		case 'T': return Square.TRIPLE_WORD;
		case '*': return Square.STAR;
		default:  return Square.NORMAL;
		}
	}

	public static Square at(int row, int col) {
		return SQUARES[row][col];
	}

	public static boolean inside(int row, int col) {
		return row >= 0 && row < SIZE && col >= 0 && col < SIZE;
	}
}
