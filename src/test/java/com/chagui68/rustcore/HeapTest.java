package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.ref.Reference;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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
		// One round without effect, as after loading, when there is too much garbage. The next one has to try again.
		ignoreTimer(true);
		loaded.set(true);
		play(1700, causes);
		ignoreTimer(false);
		assertFalse(causes.contains("G1 Periodic Collection"), causes::toString);
		play(20_000, causes);
		assertTrue(causes.contains("G1 Periodic Collection"), causes::toString);
	}

	/** Above this load of the system G1 does not start by itself. */
	private static void ignoreTimer(boolean ignore) {
		ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).setVMOption("G1PeriodicGCSystemLoadThreshold", ignore ? "0.0001" : "0");
	}

	private static void play(int ms, Set<String> causes) throws InterruptedException {
		long end = System.nanoTime() + ms * 1_000_000L;
		while (System.nanoTime() < end && !causes.contains("G1 Periodic Collection")) {
			garbage = new byte[64 * 1024];
			Thread.sleep(1);
		}
	}

	/** ZGC collects when the heap is nearly full, however little of it the game needs. The limit tells it to do so earlier. */
	@Test
	void limitsZgcToTwiceWhatTheGameNeeds() throws Exception {
		int[] limits = playWithZgc();
		assertEquals(256, limits[0], "the game still loads");
		assertTrue(limits[1] >= 80 && limits[1] < 160, limits[1] + " MB");
		assertArrayEquals(new int[] {200, 200}, playWithZgc("-XX:SoftMaxHeapSize=200m"), "set by the player");
	}

	/** The tests run with G1, so this needs a Java of its own. */
	private static int[] playWithZgc(String... flags) throws Exception {
		List<String> command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
				"-XX:+UseZGC", "-Xmx256m"));
		command.addAll(List.of(flags));
		for (Class<?> needed : List.of(Heap.class, HeapTest.class)) {
			command.add("-Xbootclasspath/a:" + Path.of(needed.getProtectionDomain().getCodeSource().getLocation().toURI()));
		}
		command.add(HeapTest.class.getName());
		Process game = new ProcessBuilder(command).redirectErrorStream(true).start();
		String out = new String(game.getInputStream().readAllBytes());
		assertTrue(out.matches("(\\d+\\s+){2}"), out);
		return out.lines().mapToInt(Integer::parseInt).toArray();
	}

	/** A game in small: a world of 40 MB. Prints the limit in MB, first while it loads and then while it is played. */
	public static void main(String[] args) throws InterruptedException {
		byte[][] world = new byte[40 * 16][64_000];
		AtomicBoolean loaded = new AtomicBoolean();
		Heap.letItShrink(1000, loaded::get);
		for (int i = 0; i < 2; i++) {
			System.gc();
			Thread.sleep(2000); // Java tells its listeners about the collection a little later
			System.out.println(Long.parseLong(ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class)
					.getVMOption("SoftMaxHeapSize").getValue()) >> 20);
			loaded.set(true);
		}
		Reference.reachabilityFence(world);
	}

	/** jcmd prints the same line, for example "Trim native heap: RSS+Swap: 2022M->1928M (-95480K)". */
	@Test
	void returnsMemoryOutsideTheHeapOnLinux() {
		assumeTrue(System.getProperty("os.name").equals("Linux"));
		String answer = Heap.trimNative();
		assertTrue(answer.contains("RSS"), answer);
	}
}
