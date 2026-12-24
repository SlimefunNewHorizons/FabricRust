package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.sun.management.GarbageCollectionNotificationInfo;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.management.NotificationEmitter;
import javax.management.openmbean.CompositeData;
import org.junit.jupiter.api.Test;

class HeapTest {
	private static volatile byte[] garbage;

	/**
	 * G1 returns memory only after it marked the heap, and a game that keeps making garbage may never get there. While the
	 * game still loads, the heap would have to grow again at once.
	 */
	@Test
	void marksTheHeapOnceTheGameHasLoaded() throws InterruptedException {
		assumeTrue(Heap.isG1());
		Set<String> causes = ConcurrentHashMap.newKeySet();
		for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
			((NotificationEmitter) gc).addNotificationListener((notification, handback) -> causes.add(
					GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData()).getGcCause()), null, null);
		}
		AtomicBoolean loaded = new AtomicBoolean();
		Heap.letItShrink(1500, loaded::get);
		play(4000, causes);
		assertFalse(causes.contains("G1 Periodic Collection"), causes::toString);
		loaded.set(true);
		play(15_000, causes);
		assertTrue(causes.contains("G1 Periodic Collection"), causes::toString);
	}

	private static void play(int ms, Set<String> causes) throws InterruptedException {
		long end = System.nanoTime() + ms * 1_000_000L;
		while (System.nanoTime() < end && !causes.contains("G1 Periodic Collection")) {
			garbage = new byte[64 * 1024];
			Thread.sleep(1);
		}
	}

	/** jcmd prints the same line, for example "Trim native heap: RSS+Swap: 2022M->1928M (-95480K)". */
	@Test
	void returnsMemoryOutsideTheHeapOnLinux() {
		assumeTrue(System.getProperty("os.name").equals("Linux"));
		String answer = Heap.trimNative();
		assertTrue(answer.contains("RSS"), answer);
	}
}
