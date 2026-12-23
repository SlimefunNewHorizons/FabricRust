package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.sun.management.GarbageCollectionNotificationInfo;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.management.NotificationEmitter;
import javax.management.openmbean.CompositeData;
import org.junit.jupiter.api.Test;

class HeapTest {
	private static volatile byte[] garbage;

	/** G1 returns memory only after it marked the heap, and a game that keeps making garbage may never get there. */
	@Test
	void marksTheHeapWhileTheGameRuns() throws InterruptedException {
		assumeTrue(Heap.isG1());
		Set<String> causes = ConcurrentHashMap.newKeySet();
		for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
			((NotificationEmitter) gc).addNotificationListener((notification, handback) -> causes.add(
					GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData()).getGcCause()), null, null);
		}
		Heap.letItShrink(0);
		for (int i = 0; i < 10_000 && !causes.contains("G1 Periodic Collection"); i++) {
			garbage = new byte[64 * 1024];
			Thread.sleep(1);
		}
		assertTrue(causes.contains("G1 Periodic Collection"), causes::toString);
	}

	/** jcmd prints the same line, for example "Trim native heap: RSS+Swap: 2022M->1928M (-95480K)". */
	@Test
	void returnsMemoryOutsideTheHeapOnLinux() {
		assumeTrue(System.getProperty("os.name").equals("Linux"));
		String answer = Heap.trimNative();
		assertTrue(answer.contains("RSS"), answer);
	}
}
