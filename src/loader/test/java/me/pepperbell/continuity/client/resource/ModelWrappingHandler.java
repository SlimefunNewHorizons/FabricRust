package me.pepperbell.continuity.client.resource;

import com.google.common.collect.ImmutableMap;

/** Stands in for the class of Continuity: the list, and the one place that reads it. */
public class ModelWrappingHandler {
	private final ImmutableMap<Object, Object> blockStateModelIds;

	public ModelWrappingHandler(ImmutableMap<Object, Object> names) {
		blockStateModelIds = names;
	}

	public Object wrap(Object name) {
		return blockStateModelIds.get(name);
	}

	public int listed() {
		return blockStateModelIds.size();
	}
}
