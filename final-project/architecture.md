# Architecture — Book Scrabble

## 1. Layers and dependencies

```
bookscrabble.demo        ConsoleDemo                      (uses everything)
bookscrabble.game        Game, Player                     -> model
bookscrabble.model       Tile(+Bag), Word, Board, rules   -> nothing
bookscrabble.dictionary  Dictionary, caches, Bloom, search -> nothing
```

**`model` and `dictionary` do not know each other.** The board depends only on the
one-method interface `WordValidator`, and the connection is made from outside:

```java
Board board = new Board(dictionary::query);
```

So the board can be tested with a lambda (`w -> true`, `w -> !w.equals("FARMS")`), and the
dictionary can be tested with no board at all. This is the Dependency Inversion Principle.

## 2. Class diagram

```mermaid
classDiagram
    direction LR

    class Tile {
      +char letter
      +int score
      -Tile(letter, score)
    }
    class Bag {
      -static Tile[] TILES
      -int[] quantities
      +getRand() Tile
      +getTile(char) Tile
      +put(Tile)
      +size() int
      +getQuantities() int[]
      +static tileOf(char) Tile
    }
    Tile *-- Bag : nested, only creator (Flyweight)

    class Word {
      -Tile[] tiles
      -int row, col
      -boolean vertical
    }
    class BoardView {
      <<interface>>
      +tileAt(r,c) Tile
      +isEmpty() boolean
    }
    class WordValidator {
      <<interface>>
      +isLegal(String) boolean
    }
    class Board {
      +getTiles() Tile[][]
      +boardLegal(Word) boolean
      +dictionaryLegal(Word) boolean
      +getWords(Word) ArrayList~Word~
      +getScore(Word) int
      +tryPlaceWord(Word) int
    }
    Board ..|> BoardView
    Board --> PlacementValidator
    Board --> WordCollector
    Board --> ScoreCalculator
    Board --> WordValidator
    PlacementValidator ..> BoardView
    WordCollector ..> BoardView
    ScoreCalculator ..> BoardView
    ScoreCalculator ..> BonusLayout

    class CacheReplacementPolicy {
      <<interface>>
      +add(String)
      +remove() String
      +forget(String)
    }
    LRU ..|> CacheReplacementPolicy
    LFU ..|> CacheReplacementPolicy
    CacheManager o-- CacheReplacementPolicy : Strategy

    class FileSearcher {
      <<interface>>
      +search(String, String...) boolean
      +stop()
    }
    IOSearcher ..|> FileSearcher
    ParIOSearcher ..|> FileSearcher
    ParIOSearcher o-- "per file" FileSearcher : Proxy, composition

    Dictionary --> "2" CacheManager
    Dictionary --> BloomFilter
    Dictionary --> FileSearcher
    Dictionary ..> WordTokenizer
    IOSearcher ..> WordTokenizer

    Game --> Board
    Game --> Bag
    Game --> "*" Player
```

## 3. Design patterns and principles: where and why

### 3.1 Flyweight — `Tile` / `Tile.Bag` *(required)*

* **Problem.** Thousands of letter objects may appear in boards, racks and bags, but there are only 26 different letters, and each one is immutable.
* **Solution.**
  * `Tile` is immutable (`final` fields) and its constructor is **private**.
  * The nested `Bag` creates the 26 tiles **once**, in a `static` array, and hands out references to them.
  * A bag holds only 26 counters, never Tile objects. Every `A` anywhere is the same object, which a test checks with `==`.
* **Decision [R9].** The pool is static, but there can be **many bags**. A singleton bag would be the more literal reading, but it would make every test and every game share one mutable bag. Splitting the shared part (the 26 tiles) from the per-game part (the counters) keeps the Flyweight and removes the global state.

### 3.2 Strategy — `CacheReplacementPolicy` *(required)*

* **Problem.** The two caches must evict differently (LRU for known words, LFU for missing words), and new policies may come later.
* **Solution.**
  * `CacheManager` holds the words (a `HashSet`, O(1) lookup) and **asks** its injected policy which word to evict. It never contains `if (lru) … else …`.
  * Adding a policy, for example FIFO, needs no change in `CacheManager`. That is the open/closed principle.
  * Any policy can replace another, because it only has to honour the contract (Liskov).
  * Demo section 5 runs the same request sequence through the same `CacheManager` code with each policy, and they keep different words.
* **Data structures.**
  * LRU uses a `LinkedHashSet` in last-use order, so every operation is O(1).
  * LFU uses a `HashMap` from word to entry plus a `TreeSet` ordered by (count, arrival), so lookup is O(1) and eviction O(log n). An entry is taken out of the tree before its count changes and put back afterwards, as the document warns.
* **Extension [R16].** `forget(word)` was added, so a word proven wrong can leave a cache.

`WordValidator` is the same idea on the board side: how a word is judged is a pluggable strategy.

### 3.3 Proxy + composition — `ParIOSearcher` *(required: a shared abstraction, and parallel built by reuse)*

* **Problem.** The parallel search must behave exactly like the serial one, without copying its file-reading logic.
* **Solution.**
  * Both implement `FileSearcher`.
  * `ParIOSearcher` is a **proxy**: it has the same interface, and it adds parallelism, early stop and lifecycle.
  * The actual reading is delegated to one **`IOSearcher` per file** (composition). Not one line of file reading is duplicated.
  * The per-file searcher comes from a factory, `Supplier<FileSearcher>`, which defaults to `IOSearcher::new`. So any serial searcher can be parallelised, and a test can inject searchers that record being stopped.
* **Early stop.**
  * Results are taken in completion order (`ExecutorCompletionService`). The first `true` returns at once.
  * A `finally` block stops every per-file searcher of that call and cancels its futures.
  * `IOSearcher` checks a `volatile` flag between lines, so stopping is fast even inside a huge file.

### 3.4 Single Responsibility — `Board` split into rule classes *(required: separation of concerns)*

The original document already separates `boardLegal`, `getWords`, `getScore`, `dictionaryLegal` and `tryPlaceWord`. Here each of those is **its own class**, behind the same `Board` methods:

| Class | Responsibility | Depends on |
|---|---|---|
| `Board` | state (the grid) and orchestration; the only class that changes the grid | the rule classes |
| `PlacementValidator` | geometry rules (inside, star, overlap/adjacent, no replacing, complete) | `BoardView` |
| `WordCollector` | the word itself plus its cross words | `BoardView` |
| `ScoreCalculator` | letter and word bonuses, star only for the first word | `BoardView`, `BonusLayout` |
| `BonusLayout` / `Square` | the fixed bonus-square map (data, not logic) | — |
| `WordValidator` | dictionary legality (injected) | — |

The rule classes receive a **read-only `BoardView`**, so they cannot change the board, and each rule can be reasoned about and changed alone. `tryPlaceWord` reads like the rules in the document: legal → words → all in the dictionary → score → place.

### 3.5 Chain of filters (Chain-of-Responsibility style) — `Dictionary`

* `query` passes the word through filters ordered from cheapest to most expensive: the existing-words cache, then the missing-words cache, then the Bloom filter.
* The file search (`challenge`) is only used when the player asks for it.
* `Dictionary` is also a **Facade**: the rest of the system calls `query`/`challenge` and never touches caches, hashes or threads.
* `explain(word)` exposes which filter answered, for the demo and the tests.

### 3.6 Configuration object — `DictionarySettings`

* The document's values (400/LRU, 100/LFU, 256 bits, MD5+SHA1, parallel search) are the defaults.
* A fluent settings object lets tests and the demo change any of them, including injecting a different searcher, without new constructors for every combination. This is how the Bloom-filter sizing problem [R18] is solved without breaking the specified API.

### 3.7 One definition of "word" — `WordTokenizer`

Loading the Bloom filter and searching the files **must** agree on what a word is. Otherwise a challenge could contradict the filter for the same book. Both use the same tokenizer [R13].

## 4. Concurrency

| Component | Strategy |
|---|---|
| `Bag`, `Board`, `CacheManager`, `BloomFilter` | `synchronized` methods. Short critical sections; `MessageDigest` is not thread safe. |
| `Dictionary` | Holds no mutable state of its own; relies on thread-safe parts. Tested with 400 concurrent queries. |
| `ParIOSearcher` | Cached thread pool with daemon threads; `ConcurrentHashMap` key set of running searchers; `volatile` stop flags. |
| Lifecycle | `AutoCloseable.close()` replaces the deprecated `finalize()` [R19]. `stop()` = `shutdownNow()`. |

## 5. Alternatives considered

| Decision | Alternative | Why not |
|---|---|---|
| Rule classes behind `Board` | Keep every rule as a private method of `Board` | It works, but `Board` grows into a 300-line class mixing geometry, scoring and state. Separate classes are easier to test and explain. |
| `Board` depends on `WordValidator` | `Board` holds a `Dictionary` | That would make the model depend on files, threads and hashing, and the board could not be tested with a lambda. |
| A static flyweight pool with many bags | A singleton `Bag` | Global mutable state: tests interfere with each other, and there can be only one game per process. |
| `forget` / `invalidate` added to the cache | Keep the two methods given, and add the word to the "right" cache only | Leaves a word in both caches. The wrong one wins, because the existing-words cache is checked first [R16]. |
| `AutoCloseable` | `finalize()` | Deprecated for removal and not guaranteed to run. |
| Our own small test runner | JUnit 5 | No external library needed, so the tests run with a plain JDK or as an Eclipse Java application. The style (`@Test`, `assertEquals`) is the same, so moving to JUnit is mechanical. |
