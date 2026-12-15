package bookscrabble.dictionary;

import java.util.HashSet;

/**
 * A bounded set of words with O(1) lookup. Which word to evict when it is full is not decided
 * here but by the injected CacheReplacementPolicy (Strategy), so new policies can be added
 * without changing this class.
 */
public class CacheManager {

	private final int maxSize;
	private final CacheReplacementPolicy crp;
	private final HashSet<String> words = new HashSet<>();

	public CacheManager(int size, CacheReplacementPolicy crp) {
		if (size < 0)
			throw new IllegalArgumentException("cache size must be >= 0");
		if (crp == null)
			throw new IllegalArgumentException("a replacement policy is required");
		this.maxSize = size;
		this.crp = crp;
	}

	/** Is the word in the cache? (no side effects) */
	public synchronized boolean query(String word) {
		return words.contains(word);
	}

	/** Records a use of the word and keeps it in the cache, evicting the policy's victim if needed. */
	public synchronized void add(String word) {
		crp.add(word);
		words.add(word);
		if (words.size() > maxSize)
			words.remove(crp.remove());
	}

	/** Removes a word that turned out to be wrong for this cache. */
	public synchronized void invalidate(String word) {
		if (words.remove(word))
			crp.forget(word);
	}

	public synchronized int size() {
		return words.size();
	}

	public int capacity() {
		return maxSize;
	}
}
