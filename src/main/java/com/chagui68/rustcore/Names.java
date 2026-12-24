package com.chagui68.rustcore;

/** Keeps one copy of short texts that turn up again and again, such as "minecraft" or "Count". */
public final class Names {
	/** A new text replaces the one at its place, so this stays small and fast. Two threads can only cost a copy more. */
	private static final String[] SEEN = new String[4096];

	private Names() {
	}

	public static String share(String name) {
		if (name == null) {
			return null;
		}
		int hash = name.hashCode();
		int place = (hash ^ hash >>> 16) & SEEN.length - 1;
		String seen = SEEN[place];
		if (name.equals(seen)) {
			return seen;
		}
		SEEN[place] = name;
		return name;
	}
}
