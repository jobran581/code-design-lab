package bookscrabble.model;

import static bookscrabble.testing.Assert.*;

import java.util.ArrayList;
import java.util.List;

import bookscrabble.testing.Test;

public class BoardTest {

	/** The board after HORN and FARM of the specification's example. */
	private Board hornFarm() {
		Board b = new Board();
		assertEquals(14, b.tryPlaceWord(Word.of("HORN", 7, 5, false)), "HORN");
		assertEquals(9, b.tryPlaceWord(Word.of("FA_M", 5, 7, true)), "FARM");
		return b;
	}

	private static List<String> texts(List<Word> words) {
		List<String> result = new ArrayList<>();
		for (Word w : words) {
			StringBuilder sb = new StringBuilder();
			for (Tile t : w.getTiles())
				sb.append(t.letter);
			result.add(sb.toString());
		}
		return result;
	}

	@Test
	public void specificationExampleScores() {
		Board b = hornFarm();
		assertEquals(25, b.tryPlaceWord(Word.of("PASTE", 9, 5, false)), "PASTE + FARMS");
		assertEquals(18, b.tryPlaceWord(Word.of("_OB", 8, 7, false)), "MOB + NOT + BE");
		assertEquals(22, b.tryPlaceWord(Word.of("BIT", 10, 4, false)), "BIT + PI + AT");
	}

	@Test
	public void getWordsReturnsTheWordAndItsCrossWords() {
		Board b = hornFarm();
		assertEquals(List.of("PASTE", "FARMS"), texts(b.getWords(Word.of("PASTE", 9, 5, false))), "PASTE");
		b.tryPlaceWord(Word.of("PASTE", 9, 5, false));
		assertEquals(List.of("MOB", "NOT", "BE"), texts(b.getWords(Word.of("_OB", 8, 7, false))), "MOB");
	}

	@Test
	public void getWordsDoesNotChangeTheBoard() {
		Board b = hornFarm();
		b.getWords(Word.of("PASTE", 9, 5, false));
		b.getScore(Word.of("PASTE", 9, 5, false));
		b.boardLegal(Word.of("PASTE", 9, 5, false));
		assertNull(b.getTiles()[9][5], "nothing was placed");
	}

	@Test
	public void firstWordMustCoverTheStar() {
		Board b = new Board();
		assertFalse(b.boardLegal(Word.of("HORN", 7, 8, false)), "starts right after the star");
		assertTrue(b.boardLegal(Word.of("HORN", 7, 4, false)), "ends on the star");
		assertTrue(b.boardLegal(Word.of("HORN", 4, 7, true)), "vertical through the star");
	}

	@Test
	public void starDoublesOnlyTheFirstWord() {
		Board b = new Board();
		assertEquals(14, b.getScore(Word.of("HORN", 7, 5, false)), "first word on the star: x2");
		b.tryPlaceWord(Word.of("HORN", 7, 5, false));
		assertEquals(7, b.getScore(Word.of("HORN", 7, 5, false)), "the star does not count again");
	}

	@Test
	public void letterAndWordBonuses() {
		Board b = new Board();
		// (0,0) is a triple word square and (0,3) a double letter square: S is doubled, the sum tripled
		assertEquals((10 + 1 + 1 + 1 * 2) * 3, b.getScore(Word.of("QATS", 0, 0, false)), "QATS");
		// row 3: (3,3) double word, (3,7) double letter, (3,11) double word
		Word nine = Word.of("AAAAAAAAA", 3, 3, false);
		assertEquals((9 + 1) * 4, b.getScore(nine), "two double-word squares give x4");
	}

	@Test
	public void cannotReplaceExistingTiles() {
		Board b = hornFarm();
		assertFalse(b.boardLegal(Word.of("HORNS", 7, 5, false)), "H is already there");
		assertFalse(b.boardLegal(Word.of("FARM", 5, 7, true)), "R given as a new tile");
	}

	@Test
	public void nullMustHaveATileUnderIt() {
		Board b = hornFarm();
		assertFalse(b.boardLegal(Word.of("B_T", 10, 4, false)), "gap in the word");
	}

	@Test
	public void wordMustBeInsideTheBoard() {
		Board b = new Board();
		assertFalse(b.boardLegal(Word.of("HORNS", 7, 11, false)), "past the right edge");
		assertFalse(b.boardLegal(Word.of("HORN", -1, 7, true)), "above the top");
	}

	@Test
	public void laterWordsMustTouchTheBoard() {
		Board b = hornFarm();
		assertFalse(b.boardLegal(Word.of("PI", 0, 0, false)), "far away");
		assertTrue(b.boardLegal(Word.of("AT", 6, 4, false)), "T is adjacent to the H below it");
	}

	@Test
	public void wordMustBeComplete() {
		Board b = hornFarm();
		// O is at (7,6): a vertical word ending right above it would really be longer
		assertFalse(b.boardLegal(Word.of("BE", 5, 6, true)), "ends right before an existing tile");
		assertFalse(b.boardLegal(Word.of("AT", 7, 9, false)), "starts right after HORN");
	}

	@Test
	public void needsAtLeastOneNewTileAndTwoLetters() {
		Board b = hornFarm();
		assertFalse(b.boardLegal(Word.of("____", 7, 5, false)), "only existing tiles");
		assertFalse(b.boardLegal(Word.of("A", 6, 6, false)), "single letter");
		assertFalse(b.boardLegal(null), "null word");
	}

	@Test
	public void rejectedMoveScoresZeroAndChangesNothing() {
		Board b = hornFarm();
		Tile[][] before = b.getTiles();
		assertEquals(0, b.tryPlaceWord(Word.of("PI", 0, 0, false)), "illegal move");
		Tile[][] after = b.getTiles();
		for (int r = 0; r < Board.SIZE; r++)
			for (int c = 0; c < Board.SIZE; c++)
				assertSame(before[r][c], after[r][c], "square " + r + "," + c);
	}

	@Test
	public void dictionaryRejectsTheWordOrAnyCrossWord() {
		Board b = new Board(w -> !w.equals("FARMS"));
		b.tryPlaceWord(Word.of("HORN", 7, 5, false));
		b.tryPlaceWord(Word.of("FA_M", 5, 7, true));
		assertTrue(b.dictionaryLegal(Word.of("PASTE", 9, 5, false)), "PASTE itself is fine");
		assertEquals(0, b.tryPlaceWord(Word.of("PASTE", 9, 5, false)), "but it would create FARMS");
	}

	@Test
	public void getTilesReturnsACopy() {
		Board b = hornFarm();
		Tile[][] copy = b.getTiles();
		copy[0][0] = Tile.Bag.tileOf('Z');
		copy[7][5] = null;
		assertNull(b.getTiles()[0][0], "the board did not get a Z");
		assertNotNull(b.getTiles()[7][5], "the board still has its H");
	}

	@Test
	public void bonusLayoutIsSymmetricAndComplete() {
		int[] counts = new int[Square.values().length];
		for (int r = 0; r < Board.SIZE; r++)
			for (int c = 0; c < Board.SIZE; c++) {
				counts[BonusLayout.at(r, c).ordinal()]++;
				assertEquals(BonusLayout.at(r, c), BonusLayout.at(c, r), "symmetric at " + r + "," + c);
				assertEquals(BonusLayout.at(r, c), BonusLayout.at(14 - r, c), "mirror at " + r + "," + c);
			}
		assertEquals(24, counts[Square.DOUBLE_LETTER.ordinal()], "double letter squares");
		assertEquals(12, counts[Square.TRIPLE_LETTER.ordinal()], "triple letter squares");
		assertEquals(16, counts[Square.DOUBLE_WORD.ordinal()], "double word squares");
		assertEquals(8, counts[Square.TRIPLE_WORD.ordinal()], "triple word squares");
		assertEquals(1, counts[Square.STAR.ordinal()], "star");
	}
}
