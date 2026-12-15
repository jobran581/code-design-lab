package bookscrabble.dictionary;

/**
 * The tunable parts of a Dictionary. The defaults are the values in the specification
 * (LRU cache of 400, LFU cache of 100, 256-bit Bloom filter with MD5 and SHA1, parallel search).
 */
public class DictionarySettings {

	int existingCacheSize = 400;
	int missingCacheSize = 100;
	int bloomBits = 256;
	String[] hashAlgorithms = { "MD5", "SHA1" };
	CacheReplacementPolicy existingPolicy; // null = new LRU()
	CacheReplacementPolicy missingPolicy;  // null = new LFU()
	FileSearcher searcher;                  // null = new ParIOSearcher()

	public static DictionarySettings defaults() {
		return new DictionarySettings();
	}

	public DictionarySettings existingCache(int size, CacheReplacementPolicy policy) {
		this.existingCacheSize = size;
		this.existingPolicy = policy;
		return this;
	}

	public DictionarySettings missingCache(int size, CacheReplacementPolicy policy) {
		this.missingCacheSize = size;
		this.missingPolicy = policy;
		return this;
	}

	public DictionarySettings bloomFilter(int bits, String... algorithms) {
		this.bloomBits = bits;
		this.hashAlgorithms = algorithms.clone();
		return this;
	}

	public DictionarySettings searcher(FileSearcher searcher) {
		this.searcher = searcher;
		return this;
	}
}
