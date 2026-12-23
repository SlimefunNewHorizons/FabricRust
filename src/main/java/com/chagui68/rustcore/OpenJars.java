package com.chagui68.rustcore;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.ref.Reference;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sun.misc.Unsafe;

/**
 * Forge opens every JAR twice. Java keeps an index of each open JAR in memory, and the whole file too if it is inside
 * another JAR.
 */
final class OpenJars {
	private OpenJars() {
	}

	/** Lets equal JARs share one index and one array. Returns about how many bytes that frees. */
	static synchronized long shareCopies() throws Throwable {
		Class<?> zip = Class.forName("jdk.nio.zipfs.ZipFileSystem");
		Class<?> inMemory = Class.forName("jdk.nio.zipfs.ByteArrayChannel");
		Class<?> finalizer = Class.forName("java.lang.ref.Finalizer");
		MethodHandles.Lookup lookup = unlimitedLookup();
		MethodHandle channel = lookup.findGetter(zip, "ch", SeekableByteChannel.class);
		MethodHandle next = lookup.findGetter(finalizer, "next", finalizer);
		VarHandle array = lookup.findVarHandle(inMemory, "buf", byte[].class);
		MethodHandle directory = lookup.findGetter(zip, "cen", byte[].class);
		MethodHandle setDirectory = lookup.findSetter(zip, "cen", byte[].class);
		VarHandle index = lookup.findVarHandle(zip, "inodes", LinkedHashMap.class);
		MethodHandle changed = lookup.findGetter(zip, "hasUpdate", boolean.class);

		// Nothing in Java lists the open zip files, but they have a finalizer, and Java lists those.
		Deque<Object> open = new ArrayDeque<>();
		synchronized (lookup.findStaticGetter(finalizer, "lock", Object.class).invoke()) {
			Object each = lookup.findStaticGetter(finalizer, "unfinalized", finalizer).invoke();
			for (; each != null; each = next.invoke(each)) {
				Object owner = ((Reference<?>) each).get();
				if (zip.isInstance(owner)) {
					open.addFirst(owner); // the oldest first, so that every call keeps the same copy
				}
			}
		}
		long freed = 0;
		Map<ByteBuffer, byte[]> arrays = new HashMap<>();
		Map<List<Object>, LinkedHashMap<?, ?>> indexes = new HashMap<>();
		for (Object file : open) {
			Object source = channel.invoke(file);
			boolean nested = source.getClass() == inMemory;
			if (nested) {
				byte[] bytes = (byte[]) array.getVolatile(source);
				byte[] first = arrays.putIfAbsent(ByteBuffer.wrap(bytes), bytes);
				if (first != null && first != bytes) {
					array.setVolatile(source, first);
					freed += bytes.length;
				}
			}
			// The part of the file that Java makes the index from. A new file has none yet.
			byte[] entries = (byte[]) directory.invoke(file);
			if (entries == null) {
				continue;
			}
			byte[] sameEntries = arrays.putIfAbsent(ByteBuffer.wrap(entries), entries);
			if (sameEntries != null && sameEntries != entries) {
				setDirectory.invoke(file, sameEntries);
				freed += entries.length;
			}
			// Somebody may copy a file to edit it, so files on the disk only share an index if they are the same one.
			// A closed file has no index any more.
			LinkedHashMap<?, ?> own = (LinkedHashMap<?, ?>) index.getVolatile(file);
			if (own != null && !(boolean) changed.invoke(file)) {
				LinkedHashMap<?, ?> first = indexes.putIfAbsent(List.of(nested ? "" : file.toString(), ByteBuffer.wrap(entries)), own);
				if (first != null && first != own) {
					index.setVolatile(file, first);
					freed += entries.length + 60L * own.size();
				}
			}
		}
		return freed;
	}

	/** Forge itself opens these classes the same way, to read its JARs faster. */
	static MethodHandles.Lookup unlimitedLookup() throws ReflectiveOperationException {
		Field instance = Unsafe.class.getDeclaredField("theUnsafe");
		instance.setAccessible(true);
		Unsafe unsafe = (Unsafe) instance.get(null);
		Field lookup = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
		return (MethodHandles.Lookup) unsafe.getObject(unsafe.staticFieldBase(lookup), unsafe.staticFieldOffset(lookup));
	}
}
