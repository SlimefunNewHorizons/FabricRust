package com.teamresourceful.resourcefullib.client.highlights;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Stands in for the class of Resourceful Lib, so the tests need no other mod. */
public class HighlightHandler {
	private static final Map<Object, List<Integer>> STATE_CACHE = new HashMap<>();

	public void apply(Map<Object, List<Integer>> highlights) {
		STATE_CACHE.putAll(highlights);
	}

	public static List<Integer> get(Object state) {
		return STATE_CACHE.get(state);
	}
}
