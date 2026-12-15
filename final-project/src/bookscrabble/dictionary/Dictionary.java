package bookscrabble.dictionary;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The game's dictionary: the words that appear in the chosen books.
 *
 * A query passes through filters, cheapest first:
 *   1. cache of words known to exist (LRU)  -> true
 *   2. cache of words known to be missing (LFU) -> false
 *   3. Bloom filter -> its answer (may be a false positive), which is then cached.
 * A challenge searches the book files themselves (slow but exact) and corrects the caches.
 */
public class Dictionary implements AutoCloseable {

	/** Which filter produced an answer (for the demo and tests). */
	public enum Source { EXISTING_CACHE, MISSING_CACHE, BLOOM_FILTER, FILE_SEARCH, INVALID_INPUT }

	/** An answer and where it came from. */
	public static final class Answer {
		public final boolean exists;
		public final Source source;

		Answer(boolean exists, Source source) {
			this.exists = exists;
			this.source = source;
		}

		@Override
		public String toString() {
			return exists + " (" + source + ")";
		}
	}

	private final String[] fileNames;
	private final CacheManager existing;
	private final CacheManager missing;
	private final BloomFilter bloom;
	private final FileSearcher searcher;

	/** A dictionary with the specification's default settings. */
	public Dictionary(String... fileNames) {
		this(DictionarySettings.defaults(), fileNames);
	}

	public Dictionary(DictionarySettings s, String... fileNames) {
		if (fileNames == null || fileNames.length == 0)
			throw new IllegalArgumentException("at least one book file is required");
		this.fileNames = fileNames.clone();
		this.existing = new CacheManager(s.existingCacheSize, s.existingPolicy != null ? s.existingPolicy : new LRU());
		this.missing = new CacheManager(s.missingCacheSize, s.missingPolicy != null ? s.missingPolicy : new LFU());
		this.bloom = new BloomFilter(s.bloomBits, s.hashAlgorithms);
		this.searcher = s.searcher != null ? s.searcher : new ParIOSearcher();
		for (String file : this.fileNames)
			load(file);
	}

	/** Adds every word of the book to the Bloom filter. A missing book fails fast. */
	private void load(String file) {
		try (BufferedReader in = Files.newBufferedReader(Paths.get(file), StandardCharsets.UTF_8)) {
			String line;
			while ((line = in.readLine()) != null)
				for (String w : WordTokenizer.words(line))
					bloom.add(w);
		} catch (IOException e) {
			throw new UncheckedIOException("cannot read book file: " + file, e);
		}
	}

	/** Is the word in the books? Fast, but may be a Bloom-filter false positive. */
	public boolean query(String word) {
		return explain(word).exists;
	}

	/** Like query, but also tells which filter answered. */
	public Answer explain(String word) {
		String w = WordTokenizer.normalize(word);
		if (w == null)
			return new Answer(false, Source.INVALID_INPUT);
		if (existing.query(w)) {
			existing.add(w); // record the use, so LRU/LFU see popular words
			return new Answer(true, Source.EXISTING_CACHE);
		}
		if (missing.query(w)) {
			missing.add(w);
			return new Answer(false, Source.MISSING_CACHE);
		}
		boolean exists = bloom.contains(w);
		remember(w, exists);
		return new Answer(exists, Source.BLOOM_FILTER);
	}

	/** Searches the book files themselves (exact). The caches are corrected with the result. */
	public boolean challenge(String word) {
		String w = WordTokenizer.normalize(word);
		if (w == null)
			return false;
		boolean exists = searcher.search(w, fileNames);
		if (exists)
			bloom.add(w); // the books contain it (perhaps a book changed after loading): keep the filter consistent
		remember(w, exists);
		return exists;
	}

	/** Puts the word in the right cache and makes sure it is not in the other one. */
	private void remember(String w, boolean exists) {
		if (exists) {
			missing.invalidate(w);
			existing.add(w);
		} else {
			existing.invalidate(w);
			missing.add(w);
		}
	}

	public double bloomFillRatio() {
		return bloom.fillRatio();
	}

	/** Stops the file searches (as the specification requires) and releases the thread pool. */
	@Override
	public void close() {
		searcher.stop();
	}
}
