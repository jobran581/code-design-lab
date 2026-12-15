package bookscrabble.demo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

import bookscrabble.dictionary.CacheManager;
import bookscrabble.dictionary.CacheReplacementPolicy;
import bookscrabble.dictionary.Dictionary;
import bookscrabble.dictionary.DictionarySettings;
import bookscrabble.dictionary.FileSearcher;
import bookscrabble.dictionary.IOSearcher;
import bookscrabble.dictionary.LFU;
import bookscrabble.dictionary.LRU;
import bookscrabble.dictionary.ParIOSearcher;
import bookscrabble.dictionary.WordTokenizer;
import bookscrabble.game.Game;
import bookscrabble.game.Player;
import bookscrabble.model.Board;
import bookscrabble.model.Tile;
import bookscrabble.model.Word;

/**
 * Console demo of the whole system (run from the project folder so books/ is found).
 * Pass --step to pause between sections (handy when recording the demo video).
 */
public class ConsoleDemo {

	static final String[] BOOKS = { "books/the-old-farm.txt", "books/the-baker.txt", "books/numbers-and-stars.txt" };

	private static boolean step;
	private static final BufferedReader IN = new BufferedReader(new InputStreamReader(System.in));

	public static void main(String[] args) throws Exception {
		step = args.length > 0 && args[0].equals("--step");
		flyweight();
		boardScenario();
		boardEdgeCases();
		dictionaryScenario();
		designDecisionStrategy();
		boardWithDictionary();
		gameRules();
		title("END");
	}

	// ---------------------------------------------------------------------------------------

	static void flyweight() {
		title("1. Tiles are flyweights");
		Tile.Bag bag1 = new Tile.Bag(), bag2 = new Tile.Bag();
		Tile a1 = bag1.getTile('A'), a2 = bag2.getTile('A');
		say("bag1 size after drawing an A: " + bag1.size() + " (98 - 1)");
		say("A from bag1 == A from bag2 (same object)? " + (a1 == a2));
		say("A score = " + a1.score + ", Q score = " + Tile.Bag.scoreOf('Q') + ", Z score = " + Tile.Bag.scoreOf('Z'));
		bag1.put(a1);
		bag1.put(a1); // a second put is refused: never more than the rules allow
		say("after putting A back twice, bag1 has " + bag1.getQuantities()[0] + " A tiles (max 9)");
	}

	static void boardScenario() {
		title("2. Board: the example game from the specification");
		Board b = new Board();
		play(b, "HORN", Word.of("HORN", 7, 5, false), 14);
		play(b, "FARM (through the R)", Word.of("FA_M", 5, 7, true), 9);
		play(b, "PASTE", Word.of("PASTE", 9, 5, false), 25);
		play(b, "MOB (from the M)", Word.of("_OB", 8, 7, false), 18);
		play(b, "BIT", Word.of("BIT", 10, 4, false), 22);
		System.out.println(b);
	}

	private static void play(Board b, String label, Word w, int expected) {
		List<String> words = new ArrayList<>();
		for (Word created : b.getWords(w))
			words.add(text(created) + "=" + b.getScore(created));
		int score = b.tryPlaceWord(w);
		say(String.format("%-22s words %-32s total %3d   (spec says %d)", label, words, score, expected));
	}

	static void boardEdgeCases() {
		title("3. Edge cases: moves the board rejects (score 0, board unchanged)");
		Board b = new Board();
		say("first word not on the star : " + b.tryPlaceWord(Word.of("HORN", 0, 0, false)));
		b.tryPlaceWord(Word.of("HORN", 7, 5, false));
		say("replaces an existing tile  : " + b.tryPlaceWord(Word.of("FARM", 5, 7, true)));
		say("goes outside the board     : " + b.tryPlaceWord(Word.of("FARMS", 7, 12, true)));
		say("not touching any tile      : " + b.tryPlaceWord(Word.of("PI", 0, 0, false)));
		say("null where the board is empty: " + b.tryPlaceWord(Word.of("F_RM", 5, 7, true)));
		say("stops right before a tile  : " + b.tryPlaceWord(Word.of("FA", 5, 7, true)));
		say("only existing tiles        : " + b.tryPlaceWord(Word.of("____", 7, 5, false)));
		say("single letter              : " + b.tryPlaceWord(Word.of("A", 6, 5, false)));
	}

	static void dictionaryScenario() {
		title("4. Dictionary: cache -> Bloom filter -> challenge (file search)");
		try (Dictionary d = new Dictionary(BOOKS)) {
			say(String.format("default Bloom filter: 256 bits, %.0f%% of the bits are on", 100 * d.bloomFillRatio()));
			say("query HORN   -> " + d.explain("HORN"));
			say("query HORN   -> " + d.explain("horn") + "   (second time: from the cache)");
			String fp = falsePositive(DictionarySettings.defaults());
			if (fp != null) {
				say("query " + fp + " -> " + d.explain(fp) + "   <- not in any book: a FALSE POSITIVE");
				say("challenge " + fp + " -> " + d.challenge(fp) + "   (searches the files themselves, in parallel)");
				say("query " + fp + " -> " + d.explain(fp) + "   (the challenge corrected the caches)");
			}
			say("query FARMS  -> " + d.explain("FARMS"));
			say("query 123    -> " + d.explain("123"));
		}
		DictionarySettings bigger = DictionarySettings.defaults().bloomFilter(1 << 16, "MD5", "SHA1");
		try (Dictionary d = new Dictionary(bigger, BOOKS)) {
			say(String.format("with 65536 bits only %.2f%% of the bits are on -> false positives become rare", 100 * d.bloomFillRatio()));
			String fp = falsePositive(bigger);
			say("first false positive among invented words: " + (fp == null ? "none found" : fp));
		}
		FileSearcher serial = new IOSearcher();
		try (ParIOSearcher parallel = new ParIOSearcher()) {
			say("same FileSearcher interface - serial: PIE=" + serial.search("pie", BOOKS)
					+ " ZEBRA=" + serial.search("zebra", BOOKS)
					+ " | parallel: PIE=" + parallel.search("pie", BOOKS) + " ZEBRA=" + parallel.search("zebra", BOOKS));
		}
	}

	/**
	 * Finds an invented word (not in the books) that a Bloom filter with these settings wrongly
	 * accepts. Uses its own Dictionary, so the demo's dictionary has not cached the word yet.
	 */
	private static String falsePositive(DictionarySettings settings) {
		String letters = "QXZJVKWY";
		try (Dictionary probe = new Dictionary(settings, BOOKS)) {
			for (int i = 0; i < letters.length(); i++)
				for (int j = 0; j < letters.length(); j++)
					for (int k = 0; k < letters.length(); k++) {
						String w = "" + letters.charAt(i) + letters.charAt(j) + letters.charAt(k);
						if (probe.query(w))
							return w;
					}
		}
		return null;
	}

	static void designDecisionStrategy() {
		title("5. Design decision: the eviction policy is a Strategy");
		String[] requests = { "A", "B", "B", "A", "B", "C" };
		for (CacheReplacementPolicy policy : new CacheReplacementPolicy[] { new LRU(), new LFU() }) {
			CacheManager cm = new CacheManager(2, policy); // same CacheManager code, different strategy
			for (String r : requests)
				cm.add(r);
			say(String.format("%-4s requests A,B,B,A,B,C in a cache of 2 -> keeps A? %-5b B? %-5b C? %b",
					policy.getClass().getSimpleName(), cm.query("A"), cm.query("B"), cm.query("C")));
		}
		say("CacheManager never changed - only the injected policy (open/closed principle).");
	}

	static void boardWithDictionary() {
		title("6. Board + Dictionary together");
		DictionarySettings s = DictionarySettings.defaults().bloomFilter(1 << 16, "MD5", "SHA1");
		try (Dictionary d = new Dictionary(s, BOOKS)) {
			Board b = new Board(d::query); // the board only knows a WordValidator
			say("HORN (in the books)        : " + b.tryPlaceWord(Word.of("HORN", 7, 5, false)));
			say("FARX (not in the books)    : " + b.tryPlaceWord(Word.of("FA_X", 5, 7, true)) + "   <- rejected by the dictionary");
			say("FARM (in the books)        : " + b.tryPlaceWord(Word.of("FA_M", 5, 7, true)));
			say("QI under the N             : " + b.tryPlaceWord(Word.of("QI", 8, 8, false)) + "   <- QI and the cross word NQ are not in the books");
		}
	}

	static void gameRules() throws IOException {
		title("7. Game rules: turn order, racks of 7, refill, pass, N rounds");
		DictionarySettings s = DictionarySettings.defaults().bloomFilter(1 << 16, "MD5", "SHA1");
		List<String> vocabulary = vocabulary();
		try (Dictionary d = new Dictionary(s, BOOKS)) {
			Game g = new Game(new Board(d::query), new Tile.Bag(new Random(3)), 2, "Dana", "Omer");
			List<String> order = new ArrayList<>();
			for (Player p : g.getPlayers())
				order.add(p.getName());
			say("turn order (by the letter each drew, smallest first): " + order);
			for (Player p : g.getPlayers())
				say(p.getName() + " starts with " + p.getRack());
			while (!g.isOver()) {
				Player p = g.currentPlayer();
				Word move = findMove(g.getBoard(), p.getRack(), vocabulary);
				if (move == null) {
					g.pass();
					say("round " + (g.getRound() + 1) + ": " + p.getName() + " passes");
				} else {
					int round = g.getRound() + 1;
					List<String> created = new ArrayList<>();
					for (Word w : g.getBoard().getWords(move))
						created.add(text(w));
					int score = g.play(move);
					say("round " + round + ": " + p.getName() + " places " + text(move) + " -> words " + created
							+ ", " + score + " points; rack refilled: " + p.getRack());
				}
			}
			System.out.println(g.getBoard());
			say("game over after 2 rounds. Winner: " + g.leaders());
		}
	}

	/** A tiny move finder for the demo: book words made from the rack, crossing an existing letter or the star. */
	private static Word findMove(Board b, List<Tile> rack, List<String> vocabulary) {
		Word best = null;
		int bestScore = 0;
		for (String w : vocabulary)
			for (int r = 0; r < Board.SIZE; r++)
				for (int c = 0; c < Board.SIZE; c++)
					for (boolean vertical : new boolean[] { false, true }) {
						Word candidate = fromRack(b, w, r, c, vertical, rack);
						if (candidate == null || !b.boardLegal(candidate))
							continue;
						int score = 0;
						boolean ok = true;
						for (Word created : b.getWords(candidate)) {
							ok &= b.dictionaryLegal(created);
							score += b.getScore(created);
						}
						if (ok && score > bestScore) {
							best = candidate;
							bestScore = score;
						}
					}
		return best;
	}

	/** The Word for text at (r,c) using board letters where present and rack tiles elsewhere. */
	private static Word fromRack(Board b, String text, int r, int c, boolean vertical, List<Tile> rack) {
		List<Tile> left = new ArrayList<>(rack);
		Tile[] ts = new Tile[text.length()];
		for (int i = 0; i < ts.length; i++) {
			int rr = vertical ? r + i : r, cc = vertical ? c : c + i;
			if (rr >= Board.SIZE || cc >= Board.SIZE)
				return null;
			Tile onBoard = b.tileAt(rr, cc);
			Tile needed = Tile.Bag.tileOf(text.charAt(i));
			if (onBoard != null) {
				if (onBoard != needed)
					return null;
			} else if (left.remove(needed)) {
				ts[i] = needed;
			} else {
				return null;
			}
		}
		return new Word(ts, r, c, vertical);
	}

	private static List<String> vocabulary() throws IOException {
		TreeSet<String> words = new TreeSet<>();
		for (String book : BOOKS)
			for (String line : Files.readAllLines(Paths.get(book), StandardCharsets.UTF_8))
				for (String w : WordTokenizer.words(line))
					if (w.length() >= 2 && w.length() <= 7)
						words.add(w);
		return new ArrayList<>(words);
	}

	// ---------------------------------------------------------------------------------------

	private static String text(Word w) {
		StringBuilder sb = new StringBuilder();
		for (Tile t : w.getTiles())
			sb.append(t == null ? '_' : t.letter);
		return sb.toString();
	}

	private static void title(String t) {
		if (step) {
			System.out.print("\n[press Enter for: " + t + "]");
			try {
				IN.readLine();
			} catch (IOException e) {
				// ignore
			}
		}
		System.out.println("\n=== " + t + " " + "=".repeat(Math.max(0, 70 - t.length())));
	}

	private static void say(String s) {
		System.out.println("  " + s);
	}
}
