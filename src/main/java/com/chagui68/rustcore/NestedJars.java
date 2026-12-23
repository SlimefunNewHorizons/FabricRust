package com.chagui68.rustcore;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.ref.Reference;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import sun.misc.Unsafe;

/**
 * Java reads a JAR inside another JAR into one array on the heap, and keeps it for as long as the JAR is open. Forge
 * opens each of them twice.
 */
final class NestedJars {
	private NestedJars() {
	}

	/** Lets equal JARs share one array. Returns how many bytes that frees. */
	static long shareCopies() throws Throwable {
		Class<?> zip = Class.forName("jdk.nio.zipfs.ZipFileSystem");
		Class<?> inMemory = Class.forName("jdk.nio.zipfs.ByteArrayChannel");
		Class<?> finalizer = Class.forName("java.lang.ref.Finalizer");
		MethodHandles.Lookup lookup = unlimitedLookup();
		MethodHandle channel = lookup.findGetter(zip, "ch", SeekableByteChannel.class);
		MethodHandle next = lookup.findGetter(finalizer, "next", finalizer);
		VarHandle array = lookup.findVarHandle(inMemory, "buf", byte[].class);

		// Nothing in Java lists the open zip files, but they have a finalizer, and Java lists those.
		List<Object> open = new ArrayList<>();
		synchronized (lookup.findStaticGetter(finalizer, "lock", Object.class).invoke()) {
			Object each = lookup.findStaticGetter(finalizer, "unfinalized", finalizer).invoke();
			for (; each != null; each = next.invoke(each)) {
				Object owner = ((Reference<?>) each).get();
				if (zip.isInstance(owner)) {
					open.add(owner);
				}
			}
		}
		long freed = 0;
		Map<ByteBuffer, byte[]> arrays = new HashMap<>();
		for (Object file : open) {
			Object source = channel.invoke(file);
			if (source.getClass() == inMemory) {
				byte[] bytes = (byte[]) array.getVolatile(source);
				byte[] first = arrays.putIfAbsent(ByteBuffer.wrap(bytes), bytes);
				if (first != null && first != bytes) {
					array.setVolatile(source, first);
					freed += bytes.length;
				}
			}
		}
		return freed;
	}

	/** Forge itself opens these classes the same way, to read its JARs faster. */
	private static MethodHandles.Lookup unlimitedLookup() throws ReflectiveOperationException {
		Field instance = Unsafe.class.getDeclaredField("theUnsafe");
		instance.setAccessible(true);
		Unsafe unsafe = (Unsafe) instance.get(null);
		Field lookup = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
		return (MethodHandles.Lookup) unsafe.getObject(unsafe.staticFieldBase(lookup), unsafe.staticFieldOffset(lookup));
	}
}
