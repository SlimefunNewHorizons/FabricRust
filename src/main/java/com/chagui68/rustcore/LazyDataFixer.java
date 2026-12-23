package com.chagui68.rustcore;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.serialization.Dynamic;
import java.util.function.Supplier;

/** Stands in for the real data fixer, which costs seconds and a lot of heap, until something old needs it. */
public final class LazyDataFixer implements DataFixer {
	private final Supplier<DataFixer> factory;
	private volatile DataFixer fixer;

	public LazyDataFixer(Supplier<DataFixer> factory) {
		this.factory = factory;
	}

	@Override
	public <T> Dynamic<T> update(DSL.TypeReference type, Dynamic<T> input, int version, int newVersion) {
		return version >= newVersion ? input : real().update(type, input, version, newVersion);
	}

	@Override
	public Schema getSchema(int key) {
		return real().getSchema(key);
	}

	public boolean isBuilt() {
		return fixer != null;
	}

	private DataFixer real() {
		DataFixer built = fixer;
		if (built == null) {
			synchronized (this) {
				built = fixer;
				if (built == null) {
					Platform.LOG.info("Old data found, building the data fixer");
					fixer = built = factory.get();
				}
			}
		}
		return built;
	}
}
