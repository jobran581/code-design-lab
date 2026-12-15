package bookscrabble.dictionary;

import static bookscrabble.testing.Assert.*;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import bookscrabble.testing.Test;

public class SearcherTest {

	private static String file(String content) throws IOException {
		Path p = Files.createTempFile("book", ".txt");
		p.toFile().deleteOnExit();
		Files.write(p, content.getBytes(StandardCharsets.UTF_8));
		return p.toString();
	}

	/** A large file (about 4 MB) whose only interesting word is at the very end. */
	private static String bigFile(String lastWord) throws IOException {
		Path p = Files.createTempFile("bigbook", ".txt");
		p.toFile().deleteOnExit();
		try (Writer w = Files.newBufferedWriter(p, StandardCharsets.UTF_8)) {
			for (int i = 0; i < 100_000; i++)
				w.write("lorem ipsum dolor sit amet consectetur\n");
			w.write(lastWord + "\n");
		}
		return p.toString();
	}

	@Test
	public void serialSearchFindsWholeWordsCaseInsensitively() throws IOException {
		String a = file("The farmer has a farm.\n"), b = file("Nothing here.\n");
		IOSearcher s = new IOSearcher();
		assertTrue(s.search("FARM", a, b), "FARM is a word in file a");
		assertTrue(s.search("nothing", a, b), "lower case input, word in file b");
		assertFalse(s.search("FAR", a, b), "FAR is only part of FARMER/FARM");
		assertFalse(s.search("ZEBRA", a, b), "not in any file");
	}

	@Test
	public void missingFileCountsAsNotContainingTheWord() throws IOException {
		String a = file("horn\n");
		assertTrue(new IOSearcher().search("HORN", "no/such/file.txt", a), "serial: continues to the next file");
		try (ParIOSearcher p = new ParIOSearcher()) {
			assertTrue(p.search("HORN", "no/such/file.txt", a), "parallel: same answer");
			assertFalse(p.search("HORN", "no/such/file.txt"), "only a missing file");
		}
	}

	@Test
	public void invalidInputReturnsFalse() throws IOException {
		String a = file("horn\n");
		assertFalse(new IOSearcher().search("", a), "empty word");
		assertFalse(new IOSearcher().search(null, a), "null word");
		try (ParIOSearcher p = new ParIOSearcher()) {
			assertFalse(p.search("HORN"), "no files");
		}
	}

	@Test
	public void parallelSearchGivesTheSameAnswersAsSerial() throws IOException {
		String[] files = { file("one two three\n"), file("four five\n"), file("six\nseven\n") };
		IOSearcher serial = new IOSearcher();
		try (ParIOSearcher parallel = new ParIOSearcher()) {
			for (String w : new String[] { "one", "five", "seven", "eight", "SIX" })
				assertEquals(serial.search(w, files), parallel.search(w, files), "same answer for " + w);
		}
	}

	@Test
	public void parallelSearchStopsTheOthersOnceFound() throws IOException {
		String small = file("target\n");
		String big1 = bigFile("nothing"), big2 = bigFile("nothing");
		try (ParIOSearcher p = new ParIOSearcher()) {
			long t0 = System.nanoTime();
			assertTrue(p.search("TARGET", big1, small, big2), "found in the small file");
			long ms = (System.nanoTime() - t0) / 1_000_000;
			assertTrue(ms < 2000, "returned without waiting for the big files (" + ms + " ms)");
		}
	}

	@Test
	public void foundInOneFileStopsTheSearchesOfTheOtherFiles() throws Exception {
		// fake per-file searchers: "hit" answers at once, the others run until they are stopped
		List<SlowSearcher> created = new CopyOnWriteArrayList<>();
		try (ParIOSearcher p = new ParIOSearcher(() -> {
			SlowSearcher s = new SlowSearcher();
			created.add(s);
			return s;
		})) {
			assertTrue(p.search("WORD", "slow1", "hit", "slow2"), "found in the file named hit");
			assertEquals(3, created.size(), "one searcher per file");
			for (SlowSearcher s : created)
				assertTrue(s.stopped.await(1, TimeUnit.SECONDS), "every per-file searcher was stopped");
		}
	}

	/** Answers true at once for the file "hit"; otherwise blocks until stop() (or 5 seconds). */
	static class SlowSearcher implements FileSearcher {
		final CountDownLatch stopped = new CountDownLatch(1);

		@Override
		public boolean search(String word, String... fileNames) {
			if (fileNames[0].equals("hit"))
				return true;
			try {
				stopped.await(5, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			return false;
		}

		@Override
		public void stop() {
			stopped.countDown();
		}
	}

	@Test
	public void stoppedSearchersReturnFalse() throws IOException {
		String a = file("horn\n");
		IOSearcher s = new IOSearcher();
		s.stop();
		assertFalse(s.search("HORN", a), "serial searcher after stop");
		ParIOSearcher p = new ParIOSearcher();
		p.stop();
		assertFalse(p.search("HORN", a), "parallel searcher after stop (pool shut down)");
	}

	@Test
	public void stopInterruptsARunningParallelSearch() throws Exception {
		String big = bigFile("needle"), big2 = bigFile("nothing");
		ParIOSearcher p = new ParIOSearcher();
		boolean[] result = { true };
		Thread t = new Thread(() -> result[0] = p.search("NEEDLE", big, big2));
		t.start();
		Thread.sleep(20);
		p.stop();
		t.join(2000);
		assertFalse(t.isAlive(), "search returned after stop");
	}
}
