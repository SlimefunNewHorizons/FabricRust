package com.chagui68.rustcore;

import java.io.DataInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

/** Chunks that the I/O thread has read but nobody has parsed yet, each under the empty tag that stands in for it. */
public final class UnparsedChunks {
	private static final Map<CompoundTag, DataInputStream> WAITING = Collections.synchronizedMap(new IdentityHashMap<>());

	private UnparsedChunks() {
	}

	/** Vanilla closes the stream as soon as it has a tag, so the caller gets a stream that ignores that. */
	public static DataInputStream keepOpen(DataInputStream in) {
		return new DataInputStream(new FilterInputStream(in) {
			@Override
			public void close() {
			}
		});
	}

	public static CompoundTag postpone(DataInputStream in) {
		CompoundTag standIn = new CompoundTag();
		WAITING.put(standIn, in);
		return standIn;
	}

	public static CompoundTag parse(CompoundTag tag) throws IOException {
		DataInputStream in = WAITING.remove(tag);
		return in == null ? tag : NbtIo.read(in);
	}

	/** Implemented by the region storages whose owner parses the chunks itself. */
	public interface Storage {
		void rustcore$postponeParsing();
	}
}
