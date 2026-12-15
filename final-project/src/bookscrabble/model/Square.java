package bookscrabble.model;

/** The kinds of squares on the board and their multipliers. */
public enum Square {
	NORMAL(1, 1),
	DOUBLE_LETTER(2, 1),
	TRIPLE_LETTER(3, 1),
	DOUBLE_WORD(1, 2),
	TRIPLE_WORD(1, 3),
	/** The center square: doubles the word, but only for the very first word of the game. */
	STAR(1, 2);

	public final int letterMultiplier;
	public final int wordMultiplier;

	Square(int letterMultiplier, int wordMultiplier) {
		this.letterMultiplier = letterMultiplier;
		this.wordMultiplier = wordMultiplier;
	}
}
