package bookscrabble.dictionary;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * A Bloom filter: "no" is always right, "yes" may be a false positive.
 * Each hash algorithm (by MessageDigest name, e.g. "MD5", "SHA1") turns on one bit per word.
 */
public class BloomFilter {

	private final int size;
	private final BitSet bits;
	private final List<MessageDigest> hashes = new ArrayList<>();

	public BloomFilter(int size, String... algs) {
		if (size <= 0)
			throw new IllegalArgumentException("size must be positive");
		if (algs == null || algs.length == 0)
			throw new IllegalArgumentException("at least one hash algorithm is required");
		this.size = size;
		this.bits = new BitSet(size);
		for (String alg : algs) {
			try {
				hashes.add(MessageDigest.getInstance(alg));
			} catch (NoSuchAlgorithmException e) {
				throw new IllegalArgumentException("unknown hash algorithm: " + alg, e);
			}
		}
	}

	/** Bit index of the word for one hash function: |intValue of the digest| mod size. */
	private int index(MessageDigest md, String word) {
		byte[] digest = md.digest(word.getBytes(StandardCharsets.UTF_8));
		int idx = Math.abs(new BigInteger(digest).intValue()) % size;
		return idx < 0 ? idx + size : idx; // Math.abs(Integer.MIN_VALUE) is still negative
	}

	// synchronized: MessageDigest objects are not thread safe
	public synchronized void add(String word) {
		for (MessageDigest md : hashes)
			bits.set(index(md, word));
	}

	public synchronized boolean contains(String word) {
		for (MessageDigest md : hashes)
			if (!bits.get(index(md, word)))
				return false; // one bit off: the word was certainly never added
		return true;
	}

	/** Fraction of bits that are on (the closer to 1, the more false positives). */
	public synchronized double fillRatio() {
		return bits.cardinality() / (double) size;
	}

	public int size() {
		return size;
	}

	/** The bits as 0/1 characters, up to the last bit that is on (BitSet grows on demand). */
	@Override
	public synchronized String toString() {
		StringBuilder sb = new StringBuilder(bits.length());
		for (int i = 0; i < bits.length(); i++)
			sb.append(bits.get(i) ? '1' : '0');
		return sb.toString();
	}
}
