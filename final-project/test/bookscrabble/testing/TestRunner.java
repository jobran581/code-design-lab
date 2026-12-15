package bookscrabble.testing;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Runs every @Test method of the listed test classes and prints a report.
 * Run it from the project folder (so books/ is found). Exit code 1 if anything fails.
 */
public class TestRunner {

	static final Class<?>[] TEST_CLASSES = {
			bookscrabble.model.TileBagTest.class,
			bookscrabble.model.WordTest.class,
			bookscrabble.model.BoardTest.class,
			bookscrabble.dictionary.CacheTest.class,
			bookscrabble.dictionary.BloomFilterTest.class,
			bookscrabble.dictionary.SearcherTest.class,
			bookscrabble.dictionary.DictionaryTest.class,
			bookscrabble.game.GameTest.class,
			bookscrabble.IntegrationTest.class };

	public static void main(String[] args) throws Exception {
		int passed = 0;
		List<String> failures = new ArrayList<>();
		for (Class<?> c : TEST_CLASSES) {
			System.out.println(c.getSimpleName());
			Method[] methods = c.getDeclaredMethods();
			Arrays.sort(methods, Comparator.comparing(Method::getName));
			for (Method m : methods) {
				if (!m.isAnnotationPresent(Test.class))
					continue;
				try {
					m.invoke(c.getDeclaredConstructor().newInstance());
					passed++;
					System.out.println("  ok    " + m.getName());
				} catch (InvocationTargetException e) {
					Throwable cause = e.getCause();
					failures.add(c.getSimpleName() + "." + m.getName() + ": " + cause);
					System.out.println("  FAIL  " + m.getName() + " -> " + cause);
				}
			}
		}
		System.out.println();
		System.out.println(passed + " passed, " + failures.size() + " failed");
		for (String f : failures)
			System.out.println("  " + f);
		if (!failures.isEmpty())
			System.exit(1);
	}
}
