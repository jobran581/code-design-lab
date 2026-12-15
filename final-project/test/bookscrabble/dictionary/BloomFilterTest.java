package bookscrabble.dictionary;

import static bookscrabble.testing.Assert.*;

import bookscrabble.testing.Test;

public class BloomFilterTest {

	@Test
	public void addedWordsAreAlwaysFound() {
		BloomFilter bf = new BloomFilter(256, "MD5", "SHA1");
		String[] words = "the quick brown fox jumps over the lazy dog".split(" ");
		for (String w : words)
			bf.add(w);
		for (String w : words)
			assertTrue(bf.contains(w), "no false negatives: " + w);
	}

	@Test
	public void bigFilterHasNoFalsePositivesOnSmallInput() {
		BloomFilter bf = new BloomFilter(1 << 16, "MD5", "SHA1");
		for (String w : "the quick brown fox jumps over the lazy dog".split(" "))
			bf.add(w);
		int falsePositives = 0;
		for (int i = 0; i < 1000; i++)
			if (bf.contains("word" + i))
				falsePositives++;
		assertTrue(falsePositives <= 1, "false positives: " + falsePositives);
	}

	@Test
	public void toStringShowsTheBits() {
		BloomFilter bf = new BloomFilter(256, "MD5", "SHA1");
		assertEquals("", bf.toString(), "no bits on yet");
		bf.add("hello");
		String bits = bf.toString();
		assertTrue(bits.matches("[01]+"), "only 0 and 1");
		assertTrue(bits.endsWith("1"), "ends at the last bit that is on");
		long ones = bits.chars().filter(c -> c == '1').count();
		assertTrue(ones >= 1 && ones <= 2, "one bit per hash function (they may collide)");
		assertTrue(bits.length() <= 256, "within the size");
	}

	@Test
	public void invalidArgumentsAreRejected() {
		assertThrows(IllegalArgumentException.class, () -> new BloomFilter(256, "NOT-A-HASH"), "unknown algorithm");
		assertThrows(IllegalArgumentException.class, () -> new BloomFilter(0, "MD5"), "size 0");
		assertThrows(IllegalArgumentException.class, () -> new BloomFilter(256), "no algorithm");
	}
}
