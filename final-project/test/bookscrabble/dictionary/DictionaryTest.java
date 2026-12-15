package bookscrabble.dictionary;

import static bookscrabble.testing.Assert.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import bookscrabble.dictionary.Dictionary.Source;
import bookscrabble.testing.Test;

public class DictionaryTest {

	static final String[] BOOKS = { "books/the-old-farm.txt", "books/the-baker.txt", "books/numbers-and-stars.txt" };

	private static DictionarySettings big() {
		return DictionarySettings.defaults().bloomFilter(1 << 16, "MD5", "SHA1");
	}

	@Test
	public void wordsOfTheBooksAreFound() {
		try (Dictionary d = new Dictionary(BOOKS)) {
			for (String w : new String[] { "HORN", "farm", "Paste", "PI", "AT", "BE" })
				assertTrue(d.query(w), w + " is in the books");
		}
	}

	@Test
	public void queryGoesThroughCacheThenBloomFilter() {
		try (Dictionary d = new Dictionary(big(), BOOKS)) {
			assertEquals(Source.BLOOM_FILTER, d.explain("HORN").source, "first time");
			assertEquals(Source.EXISTING_CACHE, d.explain("HORN").source, "second time");
			assertFalse(d.explain("ZEBRA").exists, "ZEBRA is not in the books");
			assertEquals(Source.MISSING_CACHE, d.explain("ZEBRA").source, "second time from the missing-words cache");
		}
	}

	@Test
	public void invalidInputIsNotAWord() {
		try (Dictionary d = new Dictionary(big(), BOOKS)) {
			assertEquals(Source.INVALID_INPUT, d.explain("123").source, "digits");
			assertFalse(d.query(""), "empty");
			assertFalse(d.query(null), "null");
			assertFalse(d.query("ho rn"), "space");
			assertFalse(d.challenge("h0rn"), "challenge with a digit");
		}
	}

	@Test
	public void challengeCorrectsAFalsePositive() {
		// with the default 256 bits almost every bit is on, so invented words pass the Bloom filter
		try (Dictionary d = new Dictionary(BOOKS)) {
			String fp = null;
			for (char a = 'Q'; a <= 'Z' && fp == null; a++)
				for (char b = 'Q'; b <= 'Z' && fp == null; b++)
					if (d.query("" + a + b + "Q"))
						fp = "" + a + b + "Q";
			assertNotNull(fp, "a false positive exists with 256 bits");
			assertEquals(Source.EXISTING_CACHE, d.explain(fp).source, "the wrong answer was cached");
			assertFalse(d.challenge(fp), "the files do not contain it");
			assertEquals(Source.MISSING_CACHE, d.explain(fp).source, "moved to the missing-words cache");
			assertFalse(d.query(fp), "now answered correctly");
		}
	}

	@Test
	public void challengeConfirmsARealWord() {
		try (Dictionary d = new Dictionary(big(), BOOKS)) {
			assertTrue(d.challenge("biscuits"), "in the-baker.txt");
			assertEquals(Source.EXISTING_CACHE, d.explain("BISCUITS").source, "cached after the challenge");
		}
	}

	@Test
	public void bookUpdatedAfterLoadingIsFixedByAChallenge() throws IOException {
		Path p = Files.createTempFile("book", ".txt");
		p.toFile().deleteOnExit();
		Files.write(p, "alpha beta".getBytes(StandardCharsets.UTF_8));
		DictionarySettings s = big().existingCache(1, new LRU());
		try (Dictionary d = new Dictionary(s, p.toString())) {
			assertFalse(d.query("GAMMA"), "not in the book yet");
			Files.write(p, "alpha beta gamma".getBytes(StandardCharsets.UTF_8));
			assertTrue(d.challenge("GAMMA"), "the file now contains it");
			assertTrue(d.query("ALPHA"), "ALPHA pushes GAMMA out of the 1-word cache");
			assertEquals(true, d.explain("GAMMA").exists, "GAMMA is still known: not stuck in the missing-words cache");
		}
	}

	@Test
	public void missingBookFailsFast() {
		assertThrows(UncheckedIOException.class, () -> new Dictionary("books/no-such-book.txt"), "missing file");
		assertThrows(IllegalArgumentException.class, () -> new Dictionary(), "no files");
	}

	@Test
	public void customPoliciesAndSearcherCanBeInjected() throws IOException {
		Path p = Files.createTempFile("book", ".txt");
		p.toFile().deleteOnExit();
		Files.write(p, "alpha beta gamma".getBytes(StandardCharsets.UTF_8));
		int[] searches = { 0 };
		FileSearcher counting = new FileSearcher() {
			final IOSearcher inner = new IOSearcher();

			@Override
			public boolean search(String word, String... fileNames) {
				searches[0]++;
				return inner.search(word, fileNames);
			}

			@Override
			public void stop() {
				inner.stop();
			}
		};
		DictionarySettings s = big().existingCache(1, new LFU()).missingCache(1, new LRU()).searcher(counting);
		try (Dictionary d = new Dictionary(s, p.toString())) {
			assertTrue(d.challenge("gamma"), "found through the injected searcher");
			assertEquals(1, searches[0], "the injected searcher was used");
		}
	}

	@Test
	public void concurrentQueriesGiveConsistentAnswers() throws Exception {
		try (Dictionary d = new Dictionary(big(), BOOKS)) {
			ExecutorService pool = Executors.newFixedThreadPool(8);
			List<Future<Boolean>> results = new ArrayList<>();
			for (int i = 0; i < 400; i++) {
				String w = (i % 2 == 0) ? "FARM" : "ZEBRA";
				results.add(pool.submit(() -> d.query(w) == w.equals("FARM")));
			}
			for (Future<Boolean> f : results)
				assertTrue(f.get(), "every concurrent answer is correct");
			pool.shutdown();
		}
	}
}
