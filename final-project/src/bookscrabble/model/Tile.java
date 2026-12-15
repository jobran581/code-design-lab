package bookscrabble.model;

import java.util.Random;

/**
 * An immutable game tile: one capital English letter and its score.
 *
 * Flyweight: the constructor is private, so the only Tile objects that ever exist
 * are the 26 shared instances created by {@link Bag}. Every 'A' on every board,
 * rack and bag is the very same object.
 */
public final class Tile {

	public final char letter;
	public final int score;

	private Tile(char letter, int score) {
		this.letter = letter;
		this.score = score;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o)
			return true;
		if (!(o instanceof Tile))
			return false;
		Tile t = (Tile) o;
		return letter == t.letter && score == t.score;
	}

	@Override
	public int hashCode() {
		return 31 * letter + score;
	}

	@Override
	public String toString() {
		return String.valueOf(letter);
	}

	/**
	 * A bag of tiles, and the flyweight factory: the only class allowed to create tiles.
	 *
	 * The 26 tile objects are created once (static) and shared by all bags. A bag only
	 * keeps counters of how many of each letter it currently holds. Several bags can
	 * exist (e.g. one per game or per test); they still share the same 26 tiles.
	 */
	public static class Bag {

		/** Number of tiles of each letter (A..Z) in a full bag, 98 in total. */
		private static final int[] FULL_QUANTITIES = {
				9, 2, 2, 4, 12, 2, 3, 2, 9, 1, 1, 4, 2, 6, 8, 2, 1, 6, 4, 6, 4, 2, 2, 1, 2, 1 };

		/** Score of each letter (A..Z). */
		private static final int[] SCORES = {
				1, 3, 3, 2, 1, 4, 2, 4, 1, 8, 5, 1, 3, 1, 1, 3, 10, 1, 1, 1, 1, 4, 4, 8, 4, 10 };

		/** The flyweight pool: exactly one Tile object per letter, ordered A..Z. */
		private static final Tile[] TILES = new Tile[26];

		static {
			for (int i = 0; i < 26; i++)
				TILES[i] = new Tile((char) ('A' + i), SCORES[i]);
		}

		private final int[] quantities = FULL_QUANTITIES.clone();
		private int size;
		private final Random random;

		/** A full bag (98 tiles). */
		public Bag() {
			this(new Random());
		}

		/** A full bag that draws with the given random source (useful for repeatable tests and demos). */
		public Bag(Random random) {
			this.random = random;
			for (int q : quantities)
				size += q;
		}

		/** Takes a random tile out of the bag, or returns null if the bag is empty. */
		public synchronized Tile getRand() {
			if (size == 0)
				return null;
			// pick the n-th tile among all tiles left, so every remaining tile is equally likely
			int n = random.nextInt(size);
			for (int i = 0; i < 26; i++) {
				if (n < quantities[i])
					return take(i);
				n -= quantities[i];
			}
			return null; // unreachable
		}

		/** Takes the tile of the given letter out of the bag, or returns null if there is none left. */
		public synchronized Tile getTile(char letter) {
			int i = Character.toUpperCase(letter) - 'A';
			if (i < 0 || i >= 26 || quantities[i] == 0)
				return null;
			return take(i);
		}

		private Tile take(int i) {
			quantities[i]--;
			size--;
			return TILES[i];
		}

		/** Returns a tile to the bag; never above the amount the game rules allow. */
		public synchronized void put(Tile t) {
			if (t == null)
				return;
			int i = t.letter - 'A';
			if (i < 0 || i >= 26 || TILES[i] != t) // only our own flyweights are accepted
				return;
			if (quantities[i] < FULL_QUANTITIES[i]) {
				quantities[i]++;
				size++;
			}
		}

		/** Number of tiles currently in the bag. */
		public synchronized int size() {
			return size;
		}

		/** A copy of the quantities array (A..Z), so callers cannot change the bag. */
		public synchronized int[] getQuantities() {
			return quantities.clone();
		}

		/**
		 * The shared tile of a letter, WITHOUT taking it out of any bag.
		 * Used to describe words (e.g. in tests, demos or when reading input); racks and
		 * the board must still get their tiles from a bag.
		 */
		public static Tile tileOf(char letter) {
			int i = Character.toUpperCase(letter) - 'A';
			return (i < 0 || i >= 26) ? null : TILES[i];
		}

		/** Score of a letter according to the game rules. */
		public static int scoreOf(char letter) {
			Tile t = tileOf(letter);
			return t == null ? 0 : t.score;
		}
	}
}
