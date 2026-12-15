# Book Scrabble — Final Project

A Scrabble game where only words that appear in a chosen set of books are legal.
This project implements the game core:
* tiles and the bag,
* the 15×15 board with all the placement and scoring rules,
* a scalable dictionary (caches with LRU/LFU, a Bloom filter, and a serial or parallel file search),
* a small game layer (turn order, racks, rounds),
* a console demo.

## 🎥 Demo video

**▶ [Demo video (3–5 min)](PASTE-VIDEO-LINK-HERE)** ← *replace with the link before submission*

A suggested plan for the video is in section 5.

## 1. Documents

| File | Contents |
|---|---|
| [`requirements-review.md`](requirements-review.md) | 28 gaps, ambiguities and contradictions in the original document, and the decision for each |
| [`specification.md`](specification.md) | The exact behaviour of every component |
| [`architecture.md`](architecture.md) | Layers, class diagram, patterns (where and why), concurrency, alternatives |
| [`test-plan.md`](test-plan.md) | Test approach, requirement → test matrix, mutation check |
| [`ai-process.md`](ai-process.md) | How AI was used, interventions, my own decision, what I learned |

## 2. Required design elements: where to find them

| Requirement (updated instructions) | Where |
|---|---|
| Separation of responsibilities | `Board` (state) + `PlacementValidator` / `WordCollector` / `ScoreCalculator` / `WordValidator`; `model` and `dictionary` do not depend on each other |
| Explicit reuse of tiles via **Flyweight** | `Tile` (private constructor) + `Tile.Bag` (the only creator; one static instance per letter) |
| `CacheManager` separated from its replacement policy via **Strategy**, with **LRU** and **LFU** | `CacheManager` ← `CacheReplacementPolicy` ← `LRU`, `LFU` |
| A shared abstraction for serial and parallel search; parallel built by **reuse/composition** | `FileSearcher` ← `IOSearcher`, `ParIOSearcher` (a Proxy that runs one `IOSearcher` per file) |

## 3. Project structure

```
final-project/
├── README.md, requirements-review.md, specification.md, architecture.md, test-plan.md, ai-process.md
├── books/                         sample books (short original texts) used by the demo and tests
├── src/bookscrabble/
│   ├── model/                     Tile(+Bag), Word, Board, PlacementValidator, WordCollector,
│   │                              ScoreCalculator, BonusLayout, Square, BoardView, WordValidator
│   ├── dictionary/                Dictionary, DictionarySettings, CacheManager, CacheReplacementPolicy,
│   │                              LRU, LFU, BloomFilter, FileSearcher, IOSearcher, ParIOSearcher, WordTokenizer
│   ├── game/                      Game, Player
│   └── demo/                      ConsoleDemo
└── test/bookscrabble/
    ├── testing/                   TestRunner, @Test, Assert (no external libraries)
    ├── model/ dictionary/ game/   unit tests
    └── IntegrationTest.java       the specification's example with the real book dictionary
```

## 4. How to run

Requires **Java 17 or newer**, with no other libraries. Always run from the `final-project` folder, so that `books/` is found.

**Eclipse:**
1. Go to *File → Import → General → Existing Projects into Workspace* and choose the `final-project` folder. Both `src` and `test` are source folders.
2. **Tests:** open `test/bookscrabble/testing/TestRunner.java` and choose *Run As → Java Application*. Expect `69 passed, 0 failed`.
3. **Demo:** open `src/bookscrabble/demo/ConsoleDemo.java` and choose *Run As → Java Application*. For pauses between sections, add the program argument `--step` under *Run Configurations → Arguments*.

**Command line:**

```
javac -d out $(find src test -name "*.java")
java -cp out bookscrabble.testing.TestRunner
java -cp out bookscrabble.demo.ConsoleDemo           # add --step to pause between sections
```

On Windows PowerShell, compile with:

```
javac -d out (Get-ChildItem -Recurse -Filter *.java src,test).FullName
```

### What the demo shows

1. **Flyweight:** two bags hand out the *same* `A` object, and `put` never exceeds 9 A's.
2. **Board:** the specification's 5-move example. It prints the words created by each move and the scores **14, 9, 25, 18, 22**, matching the document.
3. **Edge cases:** 8 illegal moves, each rejected with 0 points and the board unchanged.
4. **Dictionary:**
   * A query answered by the Bloom filter, then by the cache.
   * A **false positive** of the 256-bit filter (84% of its bits are on), which a **challenge** (parallel file search) corrects.
   * The same word with a 65,536-bit filter (0.76% of bits on).
5. **Design decision, Strategy:** the same `CacheManager` with LRU and with LFU keeps different words for the same requests.
6. **Board + Dictionary:** words that are not in the books are rejected, including a bad cross word.
7. **Game:** turn order by drawn letters, racks of 7, refilling, 2 rounds and a winner.

## 5. Suggested demo-video plan (3–5 minutes)

The instructions require a significant Board scenario, a significant Dictionary/Search scenario, an edge case, and a short explanation of one design decision. One way to cover them:

| Time | Show | Say |
|---|---|---|
| 0:00–0:30 | The project tree and `TestRunner` → 69 passed | What the system is; the layers |
| 0:30–1:30 | Demo §2 (Board example) | How `tryPlaceWord` runs: legal → words → dictionary → score → place. Point out that BE = 6 means bonuses count for existing tiles. |
| 1:30–2:00 | Demo §3 (edge cases) | Pick one, e.g. "stops right before a tile": why the word must be complete (R3) |
| 2:00–3:15 | Demo §4 (Dictionary) | The filter chain. A 256-bit Bloom filter gives false positives; a challenge searches the files in parallel and fixes the caches (R16). |
| 3:15–4:15 | Demo §5 + `architecture.md` diagram | **Design decision:** Strategy for cache eviction, or the parallel search as a Proxy that reuses `IOSearcher` |
| 4:15–4:45 | Demo §7 (Game) | The rules layer on top of the board |

## 6. Main decisions, briefly

See `requirements-review.md` for all 28 decisions. The most important are:

* **R1/R2 Scoring follows the document's example, not real Scrabble.** Bonus squares count for every tile of a word, and the star doubles only the first word.
* **R3 A Word must be complete.** It cannot stop right next to an existing tile.
* **R9 Flyweight without a singleton.** There is one static pool of 26 tiles, and as many bags as needed.
* **R15 A missing file means "not in that file",** so serial and parallel search always agree.
* **R16 Caches stay consistent:** a challenge *moves* a word between the caches.
* **R18 The 256-bit Bloom filter is too small.** It stays the default, but every size is configurable and the problem is shown in the demo.
* **R19 `AutoCloseable` replaces the deprecated `finalize()`.**
