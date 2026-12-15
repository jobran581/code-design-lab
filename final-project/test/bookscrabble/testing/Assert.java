package bookscrabble.testing;

import java.util.Objects;

/** Minimal assertions. */
public final class Assert {

	private Assert() {
	}

	public static void assertTrue(boolean condition, String message) {
		if (!condition)
			throw new AssertionError(message);
	}

	public static void assertFalse(boolean condition, String message) {
		assertTrue(!condition, message);
	}

	public static void assertEquals(Object expected, Object actual, String message) {
		if (!Objects.equals(expected, actual))
			throw new AssertionError(message + " - expected <" + expected + "> but was <" + actual + ">");
	}

	public static void assertSame(Object expected, Object actual, String message) {
		if (expected != actual)
			throw new AssertionError(message + " - expected the same object");
	}

	public static void assertNull(Object actual, String message) {
		if (actual != null)
			throw new AssertionError(message + " - expected null but was <" + actual + ">");
	}

	public static void assertNotNull(Object actual, String message) {
		if (actual == null)
			throw new AssertionError(message + " - expected a value but was null");
	}

	public static <T extends Throwable> void assertThrows(Class<T> type, Runnable code, String message) {
		try {
			code.run();
		} catch (Throwable t) {
			if (type.isInstance(t))
				return;
			throw new AssertionError(message + " - expected " + type.getSimpleName() + " but got " + t);
		}
		throw new AssertionError(message + " - expected " + type.getSimpleName() + " but nothing was thrown");
	}
}
