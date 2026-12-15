package bookscrabble.dictionary;

/** Searches text files for a word. The common abstraction of the serial and parallel searchers. */
public interface FileSearcher {

	/**
	 * True as soon as the word is found in one of the files; false if no readable file contains it
	 * (a file that cannot be read counts as not containing the word) or if the search was stopped.
	 */
	boolean search(String word, String... fileNames);

	/** Stops the searches of this searcher. */
	void stop();
}
