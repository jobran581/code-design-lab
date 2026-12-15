package bookscrabble.model;

/**
 * "getScore": the score of one word, including the bonus squares under it.
 *
 * Rules (they reproduce every score in the specification's example):
 *  - letter bonuses (x2/x3) multiply the letter's value;
 *  - the word gets the sum, multiplied by every word bonus under it (two x2 squares = x4);
 *  - bonus squares count for every tile of the word, also tiles that were already on the board;
 *  - the star doubles the word only for the first word of the game (board still empty).
 */
public class ScoreCalculator {

	public int score(BoardView board, Word w) {
		int sum = 0;
		int wordMultiplier = 1;
		for (int i = 0; i < w.length(); i++) {
			int r = w.rowAt(i), c = w.colAt(i);
			Tile t = w.tileAt(i) != null ? w.tileAt(i) : board.tileAt(r, c);
			if (t == null)
				continue;
			Square sq = BonusLayout.at(r, c);
			if (sq == Square.STAR && !board.isEmpty())
				sq = Square.NORMAL; // the star bonus belongs to the first word only
			sum += t.score * sq.letterMultiplier;
			wordMultiplier *= sq.wordMultiplier;
		}
		return sum * wordMultiplier;
	}
}
