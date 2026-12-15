package bookscrabble.model;

/**
 * Decides whether a word (capital letters) is legal according to the game's dictionary.
 * The Board depends on this abstraction, not on the concrete Dictionary
 * (e.g. new Board(dictionary::query)), so the model layer does not depend on the search layer.
 */
@FunctionalInterface
public interface WordValidator {

	boolean isLegal(String word);

	/** Milestone 1 behavior: every word is legal. */
	WordValidator ACCEPT_ALL = w -> true;
}
