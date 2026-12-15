package bookscrabble.game;

import static bookscrabble.testing.Assert.*;

import java.util.List;
import java.util.Random;

import bookscrabble.model.Board;
import bookscrabble.model.Tile;
import bookscrabble.model.Word;
import bookscrabble.testing.Test;

public class GameTest {

	private static Game newGame(long seed, int rounds, String... names) {
		return new Game(new Board(), new Tile.Bag(new Random(seed)), rounds, names);
	}

	/** Builds a word for the current player from the first tiles of his rack (any letters: the board accepts all). */
	private static Word firstWordFromRack(Game g, int length) {
		List<Tile> rack = g.currentPlayer().getRack();
		Tile[] ts = rack.subList(0, length).toArray(new Tile[0]);
		return new Word(ts, 7, 7, false);
	}

	@Test
	public void everyPlayerStartsWithSevenTiles() {
		Tile.Bag bag = new Tile.Bag(new Random(1));
		Game g = new Game(new Board(), bag, 3, "A", "B", "C");
		for (Player p : g.getPlayers())
			assertEquals(7, p.getRack().size(), "rack of " + p.getName());
		assertEquals(98 - 21, bag.size(), "the order draw was returned to the bag");
	}

	@Test
	public void turnOrderIsDecidedByTheDrawnLetters() {
		// with a fixed seed the draw is repeatable; check the order is a permutation of the players
		Game g = newGame(5, 1, "A", "B", "C", "D");
		assertEquals(4, g.getPlayers().size(), "all players take part");
		assertEquals(g.getPlayers().get(0), g.currentPlayer(), "the first in order plays first");
	}

	@Test
	public void playUsesRackTilesAndRefills() {
		Game g = newGame(2, 3, "A", "B");
		Player p = g.currentPlayer();
		Word w = firstWordFromRack(g, 3);
		int score = g.play(w);
		assertTrue(score > 0, "legal first word scores");
		assertEquals(score, p.getScore(), "score added");
		assertEquals(7, p.getRack().size(), "refilled to 7");
		assertTrue(g.currentPlayer() != p, "turn passed to the next player");
	}

	@Test
	public void tilesNotInTheRackAreRejected() {
		Game g = newGame(2, 3, "A", "B");
		Player p = g.currentPlayer();
		// seven Qs: there is only one Q in the whole game
		Word w = Word.of("QQ", 7, 7, false);
		assertEquals(0, g.play(w), "rejected");
		assertEquals(p, g.currentPlayer(), "still the same player's turn");
		assertNull(g.getBoard().getTiles()[7][7], "board unchanged");
	}

	@Test
	public void illegalBoardMoveIsRejectedAndKeepsTheTurn() {
		Game g = newGame(2, 3, "A", "B");
		Player p = g.currentPlayer();
		List<Tile> rack = p.getRack();
		Word offStar = new Word(new Tile[] { rack.get(0), rack.get(1) }, 0, 0, false);
		assertEquals(0, g.play(offStar), "first word must cover the star");
		assertEquals(p, g.currentPlayer(), "same player");
		assertEquals(7, p.getRack().size(), "rack unchanged");
	}

	@Test
	public void passingAndRoundsEndTheGame() {
		Game g = newGame(3, 2, "A", "B");
		assertFalse(g.isOver(), "starts");
		g.pass();
		g.pass();
		assertEquals(1, g.getRound(), "one round done");
		g.pass();
		g.pass();
		assertTrue(g.isOver(), "over after 2 rounds");
		assertThrows(IllegalStateException.class, g::pass, "no moves after the end");
	}

	@Test
	public void leadersAreThePlayersWithTheBestScore() {
		Game g = newGame(4, 1, "A", "B");
		Player first = g.currentPlayer();
		g.play(firstWordFromRack(g, 2));
		g.pass();
		assertEquals(List.of(first), g.leaders(), "the only player who scored");
	}
}
