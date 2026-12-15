package bookscrabble.dictionary;

/**
 * Strategy: decides which word a CacheManager evicts when it is full.
 * add/remove are the interface given in the specification; forget was added so that
 * a word proven wrong by a challenge can be removed from a cache (see requirements-review.md).
 */
public interface CacheReplacementPolicy {

	/** A query was made for this word. */
	void add(String word);

	/** Chooses the word to evict, and stops tracking it. Returns null if nothing is tracked. */
	String remove();

	/** Stops tracking a specific word (it was removed from the cache for another reason). */
	void forget(String word);
}
