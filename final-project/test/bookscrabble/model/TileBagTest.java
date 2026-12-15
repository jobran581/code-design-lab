package bookscrabble.model;

import static bookscrabble.testing.Assert.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import bookscrabble.testing.Test;

public class TileBagTest {

	@Test
	public void fullBagHas98TilesWithTheRightQuantities() {
		Tile.Bag bag = new Tile.Bag();
		assertEquals(98, bag.size(), "size of a full bag");
		int[] q = bag.getQuantities();
		assertEquals(9, q[0], "A");
		assertEquals(12, q['E' - 'A'], "E");
		assertEquals(1, q['Z' - 'A'], "Z");
	}

	@Test
	public void scoresFollowTheSpecification() {
		String letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
		int[] expected = { 1, 3, 3, 2, 1, 4, 2, 4, 1, 8, 5, 1, 3, 1, 1, 3, 10, 1, 1, 1, 1, 4, 4, 8, 4, 10 };
		for (int i = 0; i < 26; i++)
			assertEquals(expected[i], Tile.Bag.tileOf(letters.charAt(i)).score, "score of " + letters.charAt(i));
	}

	@Test
	public void tilesAreFlyweightsSharedByAllBags() {
		Tile a1 = new Tile.Bag().getTile('A');
		Tile a2 = new Tile.Bag().getTile('a');
		assertSame(a1, a2, "every A is the same object");
		assertSame(a1, Tile.Bag.tileOf('A'), "tileOf returns the same flyweight");
	}

	@Test
	public void getTileRemovesOneAndReturnsNullWhenNoneLeft() {
		Tile.Bag bag = new Tile.Bag();
		assertNotNull(bag.getTile('Z'), "the only Z");
		assertNull(bag.getTile('Z'), "no Z left");
		assertEquals(97, bag.size(), "size after one draw");
		assertNull(bag.getTile('1'), "not a letter");
	}

	@Test
	public void putNeverExceedsTheGameQuantity() {
		Tile.Bag bag = new Tile.Bag();
		Tile z = bag.getTile('Z');
		bag.put(z);
		bag.put(z);
		assertEquals(1, bag.getQuantities()['Z' - 'A'], "Z quantity stays 1");
		assertEquals(98, bag.size(), "size stays 98");
		bag.put(null);
		assertEquals(98, bag.size(), "putting null is ignored");
	}

	@Test
	public void getRandEmptiesTheBagExactlyAndThenReturnsNull() {
		Tile.Bag bag = new Tile.Bag(new Random(1));
		int[] counts = new int[26];
		for (int i = 0; i < 98; i++)
			counts[bag.getRand().letter - 'A']++;
		assertNull(bag.getRand(), "empty bag");
		assertEquals(0, bag.size(), "size of an empty bag");
		int[] full = new Tile.Bag().getQuantities();
		for (int i = 0; i < 26; i++)
			assertEquals(full[i], counts[i], "drawn amount of " + (char) ('A' + i));
	}

	@Test
	public void getQuantitiesReturnsACopy() {
		Tile.Bag bag = new Tile.Bag();
		bag.getQuantities()[0] = 0;
		assertEquals(9, bag.getQuantities()[0], "the bag is not changed through the copy");
	}

	@Test
	public void tileEqualsAndHashCode() {
		Tile a = Tile.Bag.tileOf('A');
		assertEquals(a, Tile.Bag.tileOf('A'), "equal");
		assertFalse(a.equals(Tile.Bag.tileOf('B')), "different letters");
		assertEquals(a.hashCode(), Tile.Bag.tileOf('A').hashCode(), "hashCode");
	}

	@Test
	public void concurrentDrawsNeverGiveMoreThan98Tiles() throws Exception {
		Tile.Bag bag = new Tile.Bag();
		List<Tile> drawn = Collections.synchronizedList(new ArrayList<>());
		ExecutorService pool = Executors.newFixedThreadPool(8);
		for (int i = 0; i < 200; i++)
			pool.submit(() -> {
				Tile t = bag.getRand();
				if (t != null)
					drawn.add(t);
			});
		pool.shutdown();
		assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS), "draws finished");
		assertEquals(98, drawn.size(), "exactly the 98 tiles were drawn");
		assertEquals(0, bag.size(), "bag is empty");
	}
}
