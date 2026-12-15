# Requirements Review — Book Scrabble

This review covers the original project document (milestones 1 and 2) and the updated
instructions. It lists every requirement that was missing, ambiguous or contradictory, and
the decision taken for each one. Each decision is written into `specification.md` and
checked by a test (see `test-plan.md`).

**Legend:** **M** = missing, **A** = ambiguous, **C** = contradiction / design problem.
"Spec example" means the 5-move HORN/FARM/PASTE/MOB/BIT example in the original document.

---

## 1. Board and scoring

| # | Type | Issue | Decision |
|---|------|-------|----------|
| R1 | A | Do bonus squares count again for tiles that were **already on the board**? In real Scrabble they count only for newly placed tiles. | **They count for every tile of the word.** This is the only rule that reproduces the spec example: BE = 6 needs the existing E on its triple-letter square, and PI = 10 needs the existing P on its triple-letter square. With "new tiles only", MOB would total 16, not 18. |
| R2 | A | The star square "doubles the word", but rule 5a says *only* the first player gets the double score. Does the star double later words that pass through it? | **Only the first word of the game.** Proven by the example: FARM passes through the R on the star and scores 9, not 18. Implemented as "the star is a plain square once the board is not empty". |
| R3 | M | What if a Word stops right before or right after an existing tile in its own direction? The real word on the board would then be longer than the Word described (e.g. placing `BE` directly above an `O`). | **`boardLegal` rejects it.** The player must include the existing tiles in the Word, as `null` entries. This keeps "the Word is exactly the word formed" true, so `getWords`/`getScore` never have to guess. |
| R4 | M | Minimum word length is not defined. | **At least 2 letters**, as in Scrabble. A single letter is not a word. |
| R5 | M | Is a Word made only of existing tiles (all `null`) a legal move? | **No.** A move must place at least one new tile. |
| R6 | A | Which cross words does `getWords` return? | The Word itself (with `null`s filled in from the board) **plus the perpendicular word through each NEW tile**, when it is at least 2 letters long. Existing tiles do not create new cross words. Matches the example: PASTE gives PASTE and FARMS; MOB gives MOB, NOT and BE. |
| R7 | A | "Leans on an existing tile (adjacent or overlapping)": does diagonal contact count? | **No.** Only overlap or one of the 4 orthogonal neighbours counts, as in a crossword. |
| R8 | M | The order of the checks in `tryPlaceWord` is not stated precisely. | `boardLegal` first, then `dictionaryLegal` on **every** word from `getWords`, then sum the scores, then place. Any failure returns 0 and changes nothing. |

## 2. Tiles and the bag

| # | Type | Issue | Decision |
|---|------|-------|----------|
| R9 | A | One bag for the whole program, or one per game? A single global bag makes tests depend on each other and blocks having two games. | **Many bags, one flyweight pool.** The 26 `Tile` objects are `static` and shared by every bag. Each bag only keeps counters. Flyweight is kept (no other Tile object can ever exist), and every test and game gets a fresh bag. |
| R10 | A | Is `getRand` uniform over **letters** or over the **remaining tiles**? | **Over the remaining tiles**, so with 12 E's and 1 Z, E is 12 times more likely. This is what drawing from a real bag means. |
| R11 | M | `put` with `null`, with a tile from somewhere else, or beyond the full amount. | **Ignored.** The bag never holds more than the rules allow. |
| R12 | M | Ties in the turn-order draw, and the rule "a blank tile is returned and redrawn". | This game has **no blank tiles**, so the blank rule never applies. **Ties keep the joining order.** |

## 3. Dictionary and search

| # | Type | Issue | Decision |
|---|------|-------|----------|
| R13 | M | **What is "a word in a book"?** Case, punctuation, apostrophes and digits are not defined. | **A maximal run of English letters A–Z, compared in capital letters** (like the tiles). "Don't" gives DON and T. A **single** `WordTokenizer` is used both to load the Bloom filter and to search the files, so they can never disagree. Input with non-letters is not a word. |
| R14 | M | Must a file search match whole words or substrings? | **Whole words.** FAR is not found in "farmer". A substring match would accept non-words. |
| R15 | C | "If any exception happens, `search` returns false." For the **parallel** search this makes the answer depend on timing: whether the missing file fails before another thread finds the word. | **An unreadable file counts as "the word is not in this file"** and the search continues. The answer is then the same for the serial and the parallel searcher, every time. |
| R16 | C | **Cache inconsistency.** After a challenge only "the appropriate cache" is updated. A false positive answered by the Bloom filter is already in the *existing-words* cache. After a challenge proves it wrong it is *also* in the missing-words cache, and since `query` checks the existing-words cache first, the wrong answer survives. | Added `CacheManager.invalidate(word)` and `CacheReplacementPolicy.forget(word)`. A query or challenge result **moves** the word: it goes into the right cache and is removed from the other. A confirmed challenge also adds the word to the Bloom filter, in case a book changed after loading. |
| R17 | A | `CacheManager.query` only checks membership, and `add` is "a query was made". So a cache **hit** never reaches the policy, and LRU/LFU would only see insertions. | `CacheManager.query` stays side-effect free (it only answers a question). **`Dictionary` records a hit by calling `add`**, so popular words really stay in the cache. |
| R18 | C | **A 256-bit Bloom filter with 2 hashes is far too small.** With our three short sample books (~250 distinct words), 84% of the bits are on, and most invented words are accepted. With real books it would accept almost everything. | **The spec values stay the defaults**, but every size and policy can be configured through `DictionarySettings`. The demo shows the problem and the fix: at 65,536 bits only 0.76% of the bits are on. The integration tests use 65,536 bits. |
| R19 | C | `ParIOSearcher` shuts its pool down in **`finalize()`**, which has been deprecated (marked for removal) since Java 9 and may never run. | `ParIOSearcher` and `Dictionary` implement **`AutoCloseable`**: `close()` shuts down in order, and `stop()` shuts down immediately (`shutdownNow`) as required. The pool threads are daemon threads, so a forgotten `close()` does not keep the program alive. |
| R20 | A | What happens after `stop()`? | The searcher stays stopped: later searches return false, like an executor after shutdown. |
| R21 | M | What if a book file is missing when the Dictionary is built? | **Fail fast**: the constructor throws, instead of silently building a dictionary that rejects every word. |
| R22 | A | `BloomFilter.toString()`: how many characters? | **Up to the last bit that is on** (`BitSet.length()`), as the hint "BitSet grows dynamically" suggests. |
| R23 | A | The search interface says it receives "a word (Word)". | It means the **text** of the word (a `String`), not the `Word` placement class. |

## 4. Game and system

| # | Type | Issue | Decision |
|---|------|-------|----------|
| R24 | M | Penalty or bonus points for a challenge ("the rules will fine the challenger…") are mentioned but never defined. | **Out of scope.** `Dictionary.challenge` returns the exact answer; the scoring of challenges is a game rule left for a later course (the document says the full game is for "Advanced Programming"). |
| R25 | M | The game ends after N rounds. What about an empty bag, or everyone passing? | **Only N rounds**, as written. Racks are simply not refilled when the bag is empty. |
| R26 | M | Rule 6 says players use **their own tiles**, but `Board` never sees a rack. | `Game.play` checks that the new tiles are in the current player's rack (each letter as many times as it is used) before asking the board. |
| R27 | M | Thread safety is not mentioned, but milestone 2 talks about a server with many clients. | `Bag`, `Board`, `CacheManager` and `BloomFilter` are thread safe. The dictionary's caches and Bloom filter are tested under concurrent queries. |
| R28 | A | "Do not build a monolith": how should `Board` be split? | `Board` keeps state and coordinates. Each rule is its own class: `PlacementValidator`, `WordCollector`, `ScoreCalculator`, and an injected `WordValidator` for the dictionary. See `architecture.md`. |

---

## Requirements kept exactly as written

* Tile values, the 98-tile distribution and the 15×15 bonus layout, all copied from the document's tables.
* `Tile` is immutable with a private constructor, and `Bag` is the only place tiles are created.
* `Word` holds (tiles, row, col, vertical), and `null` means "existing tile".
* The `Board` methods `getTiles` (a copy), `boardLegal`, `dictionaryLegal`, `getWords` (an `ArrayList<Word>`), `getScore` and `tryPlaceWord`.
* `CacheReplacementPolicy` with `add`/`remove`, plus LRU and LFU (LFU ties go to the word that entered first).
* `CacheManager(size, policy)` using a `HashSet`.
* `BloomFilter(size, String... algorithms)` using `MessageDigest` and `BigInteger`.
* `FileSearcher` with `search`/`stop`; `IOSearcher`; and `ParIOSearcher` as a proxy using a cached thread pool.
* `Dictionary` with `query`/`challenge`/`close`, and default sizes 400 (LRU), 100 (LFU), and 256 bits with MD5 and SHA1.
