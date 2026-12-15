# Test Plan — Book Scrabble

## 1. Approach

* **The spec example is the anchor.** The 5-move HORN/FARM/PASTE/MOB/BIT example must give exactly 14, 9, 25, 18 and 22. It is tested at board level (`BoardTest`) and with the real book dictionary (`IntegrationTest`).
* **Every decision in `requirements-review.md` has a test** that would fail if the decision were changed by accident. The matrix below maps them.
* **Edge cases are tested alongside the happy path**: empty bag, over-full bag, gaps, words touching the edge, missing files, stopped searchers, invalid input, and concurrent use.
* **Tests are independent.** Each test builds its own bag, board and dictionary. Random draws use a fixed seed, and temporary files are created per test.
* **The tests were themselves tested** with mutation checks (section 4).

## 2. How to run

**From Eclipse:** open `test/bookscrabble/testing/TestRunner.java` and choose *Run As → Java Application*.

**From the command line,** in the `final-project` folder:

```
javac -d out $(find src test -name "*.java")
java -cp out bookscrabble.testing.TestRunner
```

The runner prints `ok` or `FAIL` for each test and a final summary, and exits with code 1 if anything fails. No external library is needed (see `architecture.md` §5). Current result: **69 passed, 0 failed**, stable over repeated runs.

## 3. Test matrix

### Model

| Requirement | Test(s) |
|---|---|
| 98 tiles, the counts and the scores from the tables | `TileBagTest.fullBagHas98Tiles…`, `scoresFollowTheSpecification` |
| Flyweight: one object per letter, shared by all bags [R9] | `TileBagTest.tilesAreFlyweightsSharedByAllBags` |
| `getTile` / `getRand` return null when none are left; a full draw returns exactly the 98 tiles [R10] | `getTileRemovesOne…`, `getRandEmptiesTheBagExactly…` |
| `put` never exceeds the rules; null is ignored [R11] | `putNeverExceedsTheGameQuantity` |
| `getQuantities` returns a copy | `getQuantitiesReturnsACopy` |
| Thread-safe bag [R27] | `concurrentDrawsNeverGiveMoreThan98Tiles` (8 threads, 200 draws) |
| `Word` getters, `equals`, immutability, `_` = null | `WordTest.*` |
| **Spec example scores 14/9/25/18/22** | `BoardTest.specificationExampleScores`, `IntegrationTest.specificationExampleWithTheBookDictionary` |
| `getWords` = the word plus its cross words through new tiles [R6] | `getWordsReturnsTheWordAndItsCrossWords` (PASTE→FARMS; MOB→NOT, BE) |
| Helper methods do not change the board | `getWordsDoesNotChangeTheBoard`, `getTilesReturnsACopy` |
| First word on the star | `firstWordMustCoverTheStar` |
| Star doubles only the first word [R2] | `starDoublesOnlyTheFirstWord` |
| Letter and word bonuses, two word bonuses = ×4 [R1] | `letterAndWordBonuses` |
| No replacing tiles; no gaps | `cannotReplaceExistingTiles`, `nullMustHaveATileUnderIt` |
| Inside the board; touching existing tiles [R7] | `wordMustBeInsideTheBoard`, `laterWordsMustTouchTheBoard` |
| The word must be complete [R3] | `wordMustBeComplete` |
| At least one new tile, at least 2 letters, null input [R4][R5] | `needsAtLeastOneNewTileAndTwoLetters` |
| A rejected move scores 0 and changes nothing [R8] | `rejectedMoveScoresZeroAndChangesNothing` |
| A cross word missing from the dictionary rejects the whole move | `BoardTest.dictionaryRejectsTheWordOrAnyCrossWord`, `IntegrationTest.crossWordNotInTheBooksRejectsTheMove` |
| The bonus layout matches the document (counts and symmetry) | `bonusLayoutIsSymmetricAndComplete` |

### Dictionary and search

| Requirement | Test(s) |
|---|---|
| LRU example (A,B,C,A → B) | `CacheTest.lruExampleFromTheSpecification` |
| LFU example (A,B,B,A,B,C → C); a tie goes to the word that entered first | `lfuExampleFromTheSpecification`, `lfuTieGoesToTheWordThatEnteredFirst` |
| Strategy: the same `CacheManager` evicts differently with each policy | `cacheManagerEvictsTheVictimOfItsPolicy` |
| The cache is bounded; `query` has no side effects [R17]; no duplicates | `cacheNeverGrowsBeyondItsSize`, `queryHasNoSideEffects`, `addingTheSameWordTwice…` |
| `invalidate` / `forget` [R16] | `invalidateRemovesAWord`, `forgetStopsTrackingAWord` |
| Size 0 or negative | `zeroSizeCacheKeepsNothingAndNegativeIsRejected` |
| Bloom: no false negatives; rare false positives when big; `toString` format [R22]; bad arguments | `BloomFilterTest.*` |
| Whole-word, case-insensitive search [R13][R14] | `SearcherTest.serialSearchFindsWholeWordsCaseInsensitively` (FAR ≠ FARMER) |
| An unreadable file means "not found there", the same for serial and parallel [R15] | `missingFileCountsAsNotContainingTheWord` |
| Parallel and serial give the same answers | `parallelSearchGivesTheSameAnswersAsSerial` |
| **The first match stops the other files' searches** | `foundInOneFileStopsTheSearchesOfTheOtherFiles` (injected searchers record `stop()`), `parallelSearchStopsTheOthersOnceFound` (timing with two 4 MB files) |
| `stop()` ends running and future searches [R20] | `stopInterruptsARunningParallelSearch`, `stoppedSearchersReturnFalse` |
| query: cache → Bloom → cache | `DictionaryTest.queryGoesThroughCacheThenBloomFilter` |
| **A challenge corrects a false positive** [R16][R18] | `challengeCorrectsAFalsePositive` (uses the default 256-bit filter) |
| A challenge confirms a real word; a book updated after loading [R16] | `challengeConfirmsARealWord`, `bookUpdatedAfterLoadingIsFixedByAChallenge` |
| Invalid input [R13]; missing book fails fast [R21] | `invalidInputIsNotAWord`, `missingBookFailsFast` |
| Settings and injection (policies, searcher) | `customPoliciesAndSearcherCanBeInjected` |
| Concurrent queries [R27] | `concurrentQueriesGiveConsistentAnswers` (8 threads, 400 queries) |

### Game

| Requirement | Test(s) |
|---|---|
| 7 tiles each; the order-draw tiles go back to the bag [R12] | `GameTest.everyPlayerStartsWithSevenTiles`, `turnOrderIsDecidedByTheDrawnLetters` |
| A move uses rack tiles; the rack is refilled; the turn passes | `playUsesRackTilesAndRefills` |
| Tiles not in the rack are rejected [R26]; an illegal move keeps the turn | `tilesNotInTheRackAreRejected`, `illegalBoardMoveIsRejectedAndKeepsTheTurn` |
| Pass; the game ends after N rounds [R25] | `passingAndRoundsEndTheGame` |
| Winner | `leadersAreThePlayersWithTheBestScore` |

## 4. Were the tests strong enough? (mutation check)

We deliberately planted 6 bugs in the code, one at a time, and ran the suite after each:

| Planted bug | Caught? |
|---|---|
| The star doubles every word, not only the first | ✅ by several board tests (FARM became 18) |
| LFU tie broken in the wrong direction | ✅ `lfuTieGoesToTheWordThatEnteredFirst` |
| The "word must be complete" check removed | ✅ `wordMustBeComplete` |
| Cross words also built for existing tiles | ✅ by several board tests (FARM became 14) |
| The parallel search does not stop the other files | ❌ at first, then ✅ |
| A challenge does not remove the word from the missing-words cache | ❌ at first, then ✅ |

The two misses showed weak tests:
* The early-stop test only measured how fast `search` returned. It did not check that the other searches were stopped.
* No test put a real word into the missing-words cache.

We added `foundInOneFileStopsTheSearchesOfTheOtherFiles` and `bookUpdatedAfterLoadingIsFixedByAChallenge`, and all 6 planted bugs are now caught.

## 5. Not covered / limits

* **Performance on real, large books.** The timing test only shows that the search returns early. There is no benchmark.
* **The exact Bloom-filter bit string of the course's original tests.** We follow the described formula, `|BigInteger.intValue()| mod size` over the UTF-8 bytes, but those reference strings were not available.
* **Challenge penalty or bonus scoring** [R24] is out of scope.
* **Timing-based tests** (the 2-second early-stop limit, the 20 ms stop) could be slow on a very busy machine. They are kept loose for that reason.
