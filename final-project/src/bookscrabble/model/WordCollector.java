package bookscrabble.model;

import java.util.ArrayList;

/**
 * "getWords": all the words a placement would create - the word itself plus every
 * perpendicular word formed through one of its NEW tiles. The returned Words are full
 * (no null tiles), so they can be checked and scored on their own.
 */
public class WordCollector {

	public ArrayList<Word> collect(BoardView board, Word w) {
		ArrayList<Word> words = new ArrayList<>();
		words.add(fill(board, w));
		for (int i = 0; i < w.length(); i++) {
			if (w.tileAt(i) == null)
				continue; // existing tiles do not create new cross words
			Word cross = crossWord(board, w, i);
			if (cross != null)
				words.add(cross);
		}
		return words;
	}

	/** The same word with every null replaced by the tile on the board. */
	private Word fill(BoardView board, Word w) {
		Tile[] ts = new Tile[w.length()];
		for (int i = 0; i < ts.length; i++)
			ts[i] = w.tileAt(i) != null ? w.tileAt(i) : board.tileAt(w.rowAt(i), w.colAt(i));
		return new Word(ts, w.getRow(), w.getCol(), w.isVertical());
	}

	/** The perpendicular word through the new tile i, or null if it would be a single letter. */
	private Word crossWord(BoardView board, Word w, int i) {
		boolean vertical = !w.isVertical();
		int dr = vertical ? 1 : 0, dc = vertical ? 0 : 1;
		int r = w.rowAt(i), c = w.colAt(i);

		// walk back to the first tile of the cross word
		int startR = r, startC = c;
		while (board.tileAt(startR - dr, startC - dc) != null) {
			startR -= dr;
			startC -= dc;
		}
		// walk forward collecting tiles (the new tile is not on the board yet)
		ArrayList<Tile> ts = new ArrayList<>();
		int cr = startR, cc = startC;
		while (true) {
			Tile t = (cr == r && cc == c) ? w.tileAt(i) : board.tileAt(cr, cc);
			if (t == null)
				break;
			ts.add(t);
			cr += dr;
			cc += dc;
		}
		if (ts.size() < 2)
			return null;
		return new Word(ts.toArray(new Tile[0]), startR, startC, vertical);
	}
}
