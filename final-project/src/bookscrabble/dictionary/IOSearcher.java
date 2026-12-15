package bookscrabble.dictionary;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Serial search: reads the files one by one, line by line, and stops at the first match.
 * Files are always closed (try-with-resources). After stop() this searcher stays stopped.
 */
public class IOSearcher implements FileSearcher {

	private volatile boolean stopped = false;

	@Override
	public boolean search(String word, String... fileNames) {
		String target = WordTokenizer.normalize(word);
		if (target == null || fileNames == null)
			return false;
		for (String file : fileNames) {
			if (stopped)
				return false;
			if (searchFile(target, file))
				return true;
		}
		return false;
	}

	private boolean searchFile(String target, String file) {
		try (BufferedReader in = Files.newBufferedReader(Paths.get(file), StandardCharsets.UTF_8)) {
			String line;
			while (!stopped && (line = in.readLine()) != null)
				if (WordTokenizer.words(line).contains(target))
					return true;
		} catch (IOException | RuntimeException e) {
			// unreadable file: it does not contain the word
		}
		return false;
	}

	@Override
	public void stop() {
		stopped = true;
	}

	public boolean isStopped() {
		return stopped;
	}
}
