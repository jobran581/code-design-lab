# Specification — Book Scrabble

This is the exact behaviour the code implements: the original document, completed with the
decisions in `requirements-review.md` (marked **[R#]**). Coordinates are `(row, col)`,
0-based. `(0,0)` is the top-left square and the star is at `(7,7)`.

---

## 1. Tile and Bag (`bookscrabble.model.Tile`, `Tile.Bag`)

**Tile**
* An immutable value with `public final char letter` (A–Z) and `public final int score`.
* `equals` and `hashCode` use the letter and the score.
* The constructor is private. Exactly **26 Tile objects** exist, one per letter, created once inside `Bag` (Flyweight). **[R9]**

| Letter | A | B | C | D | E | F | G | H | I | J | K | L | M | N | O | P | Q | R | S | T | U | V | W | X | Y | Z |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Score | 1 | 3 | 3 | 2 | 1 | 4 | 2 | 4 | 1 | 8 | 5 | 1 | 3 | 1 | 1 | 3 | 10 | 1 | 1 | 1 | 1 | 4 | 4 | 8 | 4 | 10 |
| Count | 9 | 2 | 2 | 4 | 12 | 2 | 3 | 2 | 9 | 1 | 1 | 4 | 2 | 6 | 8 | 2 | 1 | 6 | 4 | 6 | 4 | 2 | 2 | 1 | 2 | 1 |

There are 98 tiles and no blank tiles.

**Bag**

| Method | Behaviour |
|---|---|
| `new Bag()` / `new Bag(Random)` | A full bag (98 tiles). The `Random` makes draws repeatable. |
| `Tile getRand()` | Removes and returns a random tile. Each **remaining tile** is equally likely. Returns `null` if the bag is empty. **[R10]** |
| `Tile getTile(char)` | Removes and returns the tile of that letter (either case). Returns `null` if none is left or if the char is not a letter. |
| `void put(Tile)` | Returns a tile to the bag. Ignored for `null`, for foreign objects, or when that letter is already at its full count. **[R11]** |
| `int size()` | The number of tiles in the bag. |
| `int[] getQuantities()` | A **copy** of the 26 counters. |
| `static Tile tileOf(char)` | The shared tile of a letter, **without** taking it from a bag. Used to describe words. |

All bag methods are thread safe. **[R27]**

## 2. Word (`bookscrabble.model.Word`)

* `new Word(Tile[] tiles, int row, int col, boolean vertical)` describes a placement; it does not place anything. `row`/`col` is the first letter. `vertical == false` means left to right.
* `tiles[i] == null` means "the tile already on the board at this position".
* Immutable: the arrays are copied on the way in and on the way out. `equals` compares all four fields.
* `Word.of("FA_M", 5, 7, true)` is a convenience constructor in which `_` stands for `null`. Any other non-letter throws `IllegalArgumentException`.

## 3. Board (`bookscrabble.model.Board`)

`new Board()` accepts every word (milestone 1). `new Board(WordValidator)`, for example `new Board(dictionary::query)`, checks words against the books.

### 3.1 `Tile[][] getTiles()`
A 15×15 **copy** of the board. `null` means an empty square.

### 3.2 `boolean boardLegal(Word w)`
True **only if all** of the following hold:
1. `w` is not null and has **at least 2 letters**. **[R4]**
2. The whole word is inside the 15×15 board.
3. At least one tile is **new** (not `null`). **[R5]**
4. Every new tile goes on an **empty** square (no replacing). Every `null` has a tile under it (no gaps).
5. The squares right **before and after** the word, in its direction, are empty. **[R3]**
6. If the board is empty, the word covers the star `(7,7)`. Otherwise the word **overlaps** an existing tile or one of its new tiles is **orthogonally adjacent** to one. **[R7]**

### 3.3 `ArrayList<Word> getWords(Word w)` **[R6]**
* The first element is `w` itself with every `null` filled in from the board.
* After it comes one Word for each **new** tile that has board tiles next to it in the perpendicular direction: the maximal perpendicular run through that tile.
* All returned Words are full (no `null`). The board is not changed. This assumes `w` is board-legal.

### 3.4 `int getScore(Word w)` **[R1][R2]**
For each letter of `w` (with `null`s taken from the board), apply the square under it:
* Double or triple letter: the letter's value ×2 or ×3.
* Double or triple word: the word multiplier ×2 or ×3. Two such squares give ×4, ×6 or ×9.
* The **star** counts as double word **only while the board is empty**.

These bonuses apply to **every** letter of the word, including existing tiles. The score is (sum of letter values) × (all word multipliers).

### 3.5 `boolean dictionaryLegal(Word w)`
The letters of `w` (`null`s from the board) are passed to the `WordValidator`. If a letter is missing, the result is false.

### 3.6 `int tryPlaceWord(Word w)` **[R8]**
1. If `!boardLegal(w)`, return 0.
2. `words = getWords(w)`. If any of them is not `dictionaryLegal`, return 0.
3. `score = Σ getScore(word)`, computed **before** placing, so the star applies to the first word.
4. Put the new tiles on the board and return `score`.

A rejected move changes nothing. All board methods are thread safe.

### 3.7 Required example (must hold exactly)

| Move | Word | Created words (score) | Total |
|---|---|---|---|
| 1 | `HORN` (7,5) → | HORN (14, star) | **14** |
| 2 | `FA_M` (5,7) ↓ | FARM (9) | **9** |
| 3 | `PASTE` (9,5) → | PASTE (15), FARMS (10) | **25** |
| 4 | `_OB` (8,7) → | MOB (8), NOT (4), BE (6) | **18** |
| 5 | `BIT` (10,4) → | BIT (10), PI (10), AT (2) | **22** |

## 4. Cache (`bookscrabble.dictionary`)

**`CacheReplacementPolicy`** (Strategy)
* `add(word)` records a query for the word.
* `remove()` returns the word to evict and stops tracking it; it returns `null` when nothing is tracked.
* `forget(word)` stops tracking that word. **[R16]**

**`LRU`** evicts the word whose **last** use is the oldest.
Example: A, B, C, A → `remove()` = **B**.

**`LFU`** evicts the word with the **fewest** uses. On a tie, the word that **entered first** goes.
Example: A, B, B, A, B, C → `remove()` = **C**.

**`CacheManager(int size, CacheReplacementPolicy crp)`**
* `query(word)`: is the word in the cache? It has **no side effects**. **[R17]**
* `add(word)`: calls `crp.add(word)` and puts the word in the cache. If the cache now holds more than `size` words, it removes `crp.remove()`.
* `invalidate(word)`: removes the word and calls `crp.forget(word)`. **[R16]**
* The cache never holds more than `size` words. Size 0 keeps nothing; a negative size throws.

## 5. BloomFilter

* `new BloomFilter(int bits, String... algorithms)`, for example `(256, "MD5", "SHA1")`. Unknown algorithms, `bits <= 0` or no algorithm at all throw `IllegalArgumentException`.
* The index for each algorithm is `|new BigInteger(digest(UTF-8 bytes)).intValue()| mod bits`. **(Integer.MIN_VALUE is handled.)**
* `add(word)` turns those bits on. `contains(word)` is true only if all of them are on.
* There are **no false negatives**; false positives are possible.
* `toString()` gives `0`/`1` characters from bit 0 up to the last bit that is on. **[R22]**

## 6. File search

**Word definition [R13]:** a maximal run of `A–Z`/`a–z`, compared in upper case. The same definition is used for loading and for searching. Matches are **whole words** **[R14]**.

**`FileSearcher`**
* `search(word, fileNames...)` is true as soon as the word is found in one file. Otherwise it is false.
* An unreadable file counts as "not in this file" **[R15]**.
* An invalid word, no files, or a stopped searcher gives false.
* `stop()` stops the searches. The searcher stays stopped afterwards **[R20]**.

**`IOSearcher`** reads the files one after another, line by line, and stops at the first match. Every file is closed (try-with-resources).

**`ParIOSearcher`** is a Proxy with the same interface:
* Each file gets its **own** per-file searcher (by default a new `IOSearcher`) in a **cached thread pool**.
* The first `true` stops all the per-file searchers of that call.
* `stop()` stops every running search and calls `shutdownNow()`. `close()` calls `shutdown()` **[R19]**.

## 7. Dictionary

`new Dictionary(String... books)` uses the defaults. `new Dictionary(DictionarySettings, String... books)` takes custom settings.

| Default | Value |
|---|---|
| Existing-words cache | 400, LRU |
| Missing-words cache | 100, LFU |
| Bloom filter | 256 bits, MD5 + SHA1 |
| Searcher | `ParIOSearcher` |

* **Construction:** every word of every book is added to the Bloom filter. No books, or an unreadable book, throws **[R21]**.
* **`query(word)`:**
  1. If the input is invalid, return false.
  2. If the word is in the existing-words cache, record the use and return true.
  3. If it is in the missing-words cache, record the use and return false.
  4. Otherwise return the Bloom filter's answer. Store the answer in the matching cache and remove it from the other one **[R16][R17]**.
* **`challenge(word)`:** searches the book files themselves. If found, the word is added to the Bloom filter. The word is moved to the cache that matches the result (and removed from the other). The method returns the result.
* **`explain(word)`** is like `query` but also reports which filter answered (`EXISTING_CACHE`, `MISSING_CACHE`, `BLOOM_FILTER`, `INVALID_INPUT`).
* **`close()`** calls `stop()` on the searcher.
* All methods are safe to call from many threads.

## 8. Game (`bookscrabble.game.Game`)

`new Game(Board, Bag, rounds, playerNames...)` sets up the game:
* Each player draws one tile. The order is by letter, smallest first; ties keep the joining order **[R12]**. The drawn tiles go back to the bag.
* Each player then gets 7 tiles.

`play(Word w)`:
1. The new tiles of `w` must be in the current player's rack, with each letter there as many times as it is used **[R26]**.
2. The board then decides the result through `tryPlaceWord`.
3. On success, the tiles leave the rack, the score is added, the rack is refilled to 7 (or as far as the bag allows) and the turn passes. The method returns the score.
4. On failure, it returns 0, nothing changes and it is still the same player's turn.

Other methods:
* `pass()` skips the current player's turn.
* `isOver()` is true after `rounds` full rounds **[R25]**. Moving after that throws `IllegalStateException`.
* `leaders()` returns the player(s) with the top score.

Out of scope: penalty or bonus scoring for challenges **[R24]**.
