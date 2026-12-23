package com.ishland.c2me.opts.worldgen.dfc;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** Stands in for the class of C2ME for Forge, which no Maven repository has. */
public final class DfcCompiler {
	public static final Map<Object, Boolean> CONTAINS_BEARDIFIER = Collections.synchronizedMap(new IdentityHashMap<>());
	public static final Map<Object, Boolean> OTHER = Collections.synchronizedMap(new HashMap<>());

	private DfcCompiler() {
	}
}
