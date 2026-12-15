package bookscrabble.dictionary;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Supplier;

/**
 * Parallel search - a Proxy of IOSearcher: same FileSearcher interface, but each file is
 * searched by its own IOSearcher (reuse by composition, no copied search logic) in a thread
 * of a cached thread pool. The first match stops all the other searches immediately.
 * The per-file searcher comes from a factory (IOSearcher::new by default), so any
 * FileSearcher can be parallelized and tests can observe the stopping.
 *
 * Lifecycle: the pool is created in the constructor; close() shuts it down (instead of the
 * deprecated finalize()); stop() stops everything at once (shutdownNow).
 */
public class ParIOSearcher implements FileSearcher, AutoCloseable {

	private final ExecutorService pool;
	private final Supplier<? extends FileSearcher> perFile;
	private final Set<FileSearcher> running = ConcurrentHashMap.newKeySet();

	public ParIOSearcher() {
		this(IOSearcher::new);
	}

	/** @param perFile creates the serial searcher used for one file */
	public ParIOSearcher(Supplier<? extends FileSearcher> perFile) {
		this.perFile = perFile;
		pool = Executors.newCachedThreadPool(r -> {
			Thread t = new Thread(r, "par-io-searcher");
			t.setDaemon(true); // a forgotten close() does not keep the program alive
			return t;
		});
	}

	@Override
	public boolean search(String word, String... fileNames) {
		if (WordTokenizer.normalize(word) == null || fileNames == null || fileNames.length == 0)
			return false;

		List<FileSearcher> mine = new ArrayList<>();
		List<Future<Boolean>> futures = new ArrayList<>();
		CompletionService<Boolean> done = new ExecutorCompletionService<>(pool);
		try {
			for (String file : fileNames) {
				FileSearcher s = perFile.get(); // one serial searcher per file
				mine.add(s);
				running.add(s);
				futures.add(done.submit(() -> s.search(word, file)));
			}
			for (int i = 0; i < futures.size(); i++)
				if (resultOf(done.take()))
					return true; // found: the finally block stops the others
			return false;
		} catch (RejectedExecutionException e) {
			return false; // the searcher was stopped or closed
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		} finally {
			for (FileSearcher s : mine) {
				s.stop();
				running.remove(s);
			}
			for (Future<Boolean> f : futures)
				f.cancel(true);
		}
	}

	private boolean resultOf(Future<Boolean> f) throws InterruptedException {
		try {
			return f.get();
		} catch (InterruptedException e) {
			throw e;
		} catch (Exception e) {
			return false; // that file's search failed: not found there
		}
	}

	/** Stops every running search and the thread pool (no new searches after this). */
	@Override
	public void stop() {
		for (FileSearcher s : running)
			s.stop();
		pool.shutdownNow();
	}

	/** Orderly shutdown of the thread pool. */
	@Override
	public void close() {
		pool.shutdown();
	}
}
