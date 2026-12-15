package bookscrabble.dictionary;

import static bookscrabble.testing.Assert.*;

import bookscrabble.testing.Test;

public class CacheTest {

	@Test
	public void lruExampleFromTheSpecification() {
		LRU lru = new LRU();
		for (String w : new String[] { "A", "B", "C", "A" })
			lru.add(w);
		assertEquals("B", lru.remove(), "least recently used");
		assertEquals("C", lru.remove(), "next");
		assertEquals("A", lru.remove(), "last");
		assertNull(lru.remove(), "empty");
	}

	@Test
	public void lfuExampleFromTheSpecification() {
		LFU lfu = new LFU();
		for (String w : new String[] { "A", "B", "B", "A", "B", "C" })
			lfu.add(w);
		assertEquals("C", lfu.remove(), "C was requested once");
		assertEquals("A", lfu.remove(), "then A (2) before B (3)");
		assertEquals("B", lfu.remove(), "last");
		assertNull(lfu.remove(), "empty");
	}

	@Test
	public void lfuTieGoesToTheWordThatEnteredFirst() {
		LFU lfu = new LFU();
		for (String w : new String[] { "X", "Y", "Z", "Z", "Y", "X" })
			lfu.add(w);
		assertEquals("X", lfu.remove(), "all twice: X entered first");
	}

	@Test
	public void forgetStopsTrackingAWord() {
		LRU lru = new LRU();
		lru.add("A");
		lru.add("B");
		lru.forget("A");
		assertEquals("B", lru.remove(), "A was forgotten");
		LFU lfu = new LFU();
		lfu.add("A");
		lfu.add("B");
		lfu.add("B");
		lfu.forget("A");
		assertEquals("B", lfu.remove(), "A was forgotten");
	}

	@Test
	public void cacheManagerEvictsTheVictimOfItsPolicy() {
		CacheManager lru = new CacheManager(2, new LRU());
		CacheManager lfu = new CacheManager(2, new LFU());
		for (String w : new String[] { "A", "B", "B", "A", "B", "C" }) {
			lru.add(w);
			lfu.add(w);
		}
		assertFalse(lru.query("A"), "LRU evicted A (used before the last B)");
		assertTrue(lru.query("B") && lru.query("C"), "LRU keeps B and C");
		assertTrue(lfu.query("A") && lfu.query("B"), "LFU keeps A and B");
		assertFalse(lfu.query("C"), "LFU evicted C");
	}

	@Test
	public void cacheNeverGrowsBeyondItsSize() {
		CacheManager cm = new CacheManager(3, new LFU());
		for (int i = 0; i < 100; i++)
			cm.add("W" + (i % 10));
		assertEquals(3, cm.size(), "size");
	}

	@Test
	public void queryHasNoSideEffects() {
		CacheManager cm = new CacheManager(1, new LRU());
		assertFalse(cm.query("A"), "not there");
		assertEquals(0, cm.size(), "query did not add");
	}

	@Test
	public void addingTheSameWordTwiceKeepsOneCopy() {
		CacheManager cm = new CacheManager(2, new LRU());
		cm.add("A");
		cm.add("A");
		assertEquals(1, cm.size(), "one copy");
	}

	@Test
	public void invalidateRemovesAWord() {
		CacheManager cm = new CacheManager(2, new LRU());
		cm.add("A");
		cm.add("B");
		cm.invalidate("A");
		assertFalse(cm.query("A"), "A removed");
		cm.add("C");
		cm.add("D");
		assertEquals(2, cm.size(), "size still bounded after invalidate");
	}

	@Test
	public void zeroSizeCacheKeepsNothingAndNegativeIsRejected() {
		CacheManager cm = new CacheManager(0, new LRU());
		cm.add("A");
		assertFalse(cm.query("A"), "nothing is kept");
		assertThrows(IllegalArgumentException.class, () -> new CacheManager(-1, new LRU()), "negative size");
	}
}
