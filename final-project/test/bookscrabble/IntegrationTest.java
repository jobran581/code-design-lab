package bookscrabble;

import static bookscrabble.testing.Assert.*;

import bookscrabble.dictionary.Dictionary;
import bookscrabble.dictionary.DictionarySettings;
import bookscrabble.model.Board;
import bookscrabble.model.Word;
import bookscrabble.testing.Test;

/** The whole specification example, with the real Dictionary built from the sample books. */
public class IntegrationTest {

	static final String[] BOOKS = { "books/the-old-farm.txt", "books/the-baker.txt", "books/numbers-and-stars.txt" };

	@Test
	public void specificationExampleWithTheBookDictionary() {
		DictionarySettings s = DictionarySettings.defaults().bloomFilter(1 << 16, "MD5", "SHA1");
		try (Dictionary d = new Dictionary(s, BOOKS)) {
			Board b = new Board(d::query);
			assertEquals(14, b.tryPlaceWord(Word.of("HORN", 7, 5, false)), "HORN");
			assertEquals(0, b.tryPlaceWord(Word.of("FA_X", 5, 7, true)), "FARX is not in the books");
			assertEquals(9, b.tryPlaceWord(Word.of("FA_M", 5, 7, true)), "FARM");
			assertEquals(25, b.tryPlaceWord(Word.of("PASTE", 9, 5, false)), "PASTE + FARMS");
			assertEquals(18, b.tryPlaceWord(Word.of("_OB", 8, 7, false)), "MOB + NOT + BE");
			assertEquals(22, b.tryPlaceWord(Word.of("BIT", 10, 4, false)), "BIT + PI + AT");
		}
	}

	@Test
	public void crossWordNotInTheBooksRejectsTheMove() {
		DictionarySettings s = DictionarySettings.defaults().bloomFilter(1 << 16, "MD5", "SHA1");
		try (Dictionary d = new Dictionary(s, BOOKS)) {
			Board b = new Board(d::query);
			b.tryPlaceWord(Word.of("HORN", 7, 5, false));
			// "AT" is a book word, but its T would sit above the H and create "TH"
			assertEquals(0, b.tryPlaceWord(Word.of("AT", 6, 4, false)), "TH is not a word");
		}
	}
}
