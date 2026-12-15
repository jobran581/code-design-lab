package bookscrabble.model;

import static bookscrabble.testing.Assert.*;

import bookscrabble.testing.Test;

public class WordTest {

	@Test
	public void gettersAndPositions() {
		Word w = Word.of("FA_M", 5, 7, true);
		assertEquals(5, w.getRow(), "row");
		assertEquals(7, w.getCol(), "col");
		assertTrue(w.isVertical(), "vertical");
		assertEquals(4, w.length(), "length");
		assertNull(w.tileAt(2), "the R comes from the board");
		assertEquals(8, w.rowAt(3), "row of the 4th letter");
		assertEquals(7, w.colAt(3), "col of the 4th letter");
	}

	@Test
	public void equalsComparesTilesAndPlacement() {
		assertEquals(Word.of("HORN", 7, 5, false), Word.of("HORN", 7, 5, false), "same word");
		assertFalse(Word.of("HORN", 7, 5, false).equals(Word.of("HORN", 7, 5, true)), "different direction");
		assertFalse(Word.of("HORN", 7, 5, false).equals(Word.of("HORN", 7, 6, false)), "different column");
		assertFalse(Word.of("HORN", 7, 5, false).equals(Word.of("HOR_", 7, 5, false)), "different tiles");
	}

	@Test
	public void wordIsImmutable() {
		Tile[] ts = { Tile.Bag.tileOf('A'), Tile.Bag.tileOf('T') };
		Word w = new Word(ts, 7, 7, false);
		ts[0] = Tile.Bag.tileOf('Z');
		w.getTiles()[1] = Tile.Bag.tileOf('Z');
		assertEquals(Word.of("AT", 7, 7, false), w, "changing the arrays does not change the word");
	}

	@Test
	public void ofRejectsNonLetters() {
		assertThrows(IllegalArgumentException.class, () -> Word.of("A1", 7, 7, false), "digit");
	}
}
