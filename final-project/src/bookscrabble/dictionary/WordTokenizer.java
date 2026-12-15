package bookscrabble.dictionary;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The single definition of "a word in a book", used both when loading the Bloom filter and
 * when searching the files, so the two can never disagree: a maximal run of English letters,
 * compared in capital letters (like the tiles). "Don't" gives DON and T.
 */
public final class WordTokenizer {

	private WordTokenizer() {
	}

	public static List<String> words(String line) {
		List<String> result = new ArrayList<>();
		for (String w : line.split("[^A-Za-z]+"))
			if (!w.isEmpty())
				result.add(w.toUpperCase(Locale.ROOT));
		return result;
	}

	/** The word in the form stored in the dictionary, or null if it is not a valid game word. */
	public static String normalize(String word) {
		if (word == null || word.isEmpty() || !word.matches("[A-Za-z]+"))
			return null;
		return word.toUpperCase(Locale.ROOT);
	}
}
