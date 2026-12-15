package bookscrabble.dictionary;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;

/**
 * Least Frequently Used: evicts the word queried the fewest times; on a tie, the word that
 * entered first. A HashMap finds a word's entry in O(1); a TreeSet ordered by
 * (count, arrival) gives the victim in O(log n). An entry whose count changes is taken out
 * of the TreeSet and put back, so the ordering stays correct.
 */
public class LFU implements CacheReplacementPolicy {

	private static final class Entry {
		final String word;
		final long arrival;
		int count;

		Entry(String word, long arrival) {
			this.word = word;
			this.arrival = arrival;
		}
	}

	private final Map<String, Entry> entries = new HashMap<>();
	private final TreeSet<Entry> byFrequency = new TreeSet<>((a, b) -> a.count != b.count
			? Integer.compare(a.count, b.count)
			: Long.compare(a.arrival, b.arrival));
	private long arrivals = 0;

	@Override
	public void add(String word) {
		Entry e = entries.get(word);
		if (e == null) {
			e = new Entry(word, arrivals++);
			entries.put(word, e);
		} else {
			byFrequency.remove(e); // must leave the TreeSet before its key changes
		}
		e.count++;
		byFrequency.add(e);
	}

	@Override
	public String remove() {
		Entry victim = byFrequency.pollFirst();
		if (victim == null)
			return null;
		entries.remove(victim.word);
		return victim.word;
	}

	@Override
	public void forget(String word) {
		Entry e = entries.remove(word);
		if (e != null)
			byFrequency.remove(e);
	}
}
