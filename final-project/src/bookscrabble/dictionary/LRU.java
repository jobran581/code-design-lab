package bookscrabble.dictionary;

import java.util.Iterator;
import java.util.LinkedHashSet;

/**
 * Least Recently Used: evicts the word whose last query is the oldest.
 * A LinkedHashSet keeps the words in order of their last use: O(1) add, remove and forget.
 */
public class LRU implements CacheReplacementPolicy {

	private final LinkedHashSet<String> order = new LinkedHashSet<>();

	@Override
	public void add(String word) {
		order.remove(word); // move to the end = most recently used
		order.add(word);
	}

	@Override
	public String remove() {
		Iterator<String> it = order.iterator();
		if (!it.hasNext())
			return null;
		String oldest = it.next();
		it.remove();
		return oldest;
	}

	@Override
	public void forget(String word) {
		order.remove(word);
	}
}
