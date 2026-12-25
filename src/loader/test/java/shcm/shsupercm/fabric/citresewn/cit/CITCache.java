package shcm.shsupercm.fabric.citresewn.cit;

import java.util.Map;
import java.util.function.Function;

/** Stands in for the class of CIT Resewn, so the tests need no other mod. */
public class CITCache {
	public static class Single extends CITCache {
		public Single(Function<Object, Object> find) {
		}
	}

	/** An item with one of the fields that CIT Resewn adds to it. */
	public static class Item {
		private final Single cache = new Single(Map.of()::get);

		public Single cache() {
			return cache;
		}
	}
}
