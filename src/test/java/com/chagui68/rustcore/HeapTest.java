package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.HotSpotDiagnosticMXBean;
import java.io.IOException;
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
		Process game = playWithZgc(), limitedGame = playWithZgc("-XX:SoftMaxHeapSize=200m");
		int[] limits = limits(game);
		assertEquals(256, limits[0], "the game still loads");
		assertTrue(limits[1] >= 80 && limits[1] < 160, limits[1] + " MB at rest");
		if (Runtime.version().feature() >= 21) { // older ones do not count what the game makes
			assertEquals(256, limits[2], "with too little room ZGC would collect without a break");
			assertTrue(limits[3] >= 160, limits[3] + " MB four seconds later, a world opens in bursts");
		}
		assertTrue(limits[4] >= 80 && limits[4] < 160, limits[4] + " MB at rest again");
		assertArrayEquals(new int[] {200, 200, 200, 200, 200}, limits(limitedGame), "set by the player");
	}

	/** The tests run with G1, so this needs a Java of its own. */
	private static Process playWithZgc(String... flags) throws Exception {
		List<String> command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
				"-XX:+UseZGC", "-Xmx256m"));
		command.addAll(List.of(flags));
		for (Class<?> needed : List.of(Heap.class, HeapTest.class)) {
			command.add("-Xbootclasspath/a:" + Path.of(needed.getProtectionDomain().getCodeSource().getLocation().toURI()));
		}
		command.add(HeapTest.class.getName());
		return new ProcessBuilder(command).redirectErrorStream(true).start();
	}

	private static int[] limits(Process game) throws IOException {
		String out = new String(game.getInputStream().readAllBytes());
		assertTrue(out.matches("(\\d+\\s+){5}"), out);
		return out.lines().mapToInt(Integer::parseInt).toArray();
	}

	/**
	 * A game in small, with a world of 40 MB. Prints the limit in MB while it loads, while it rests, while it makes about
	 * 100 MB per second, as when a world opens, and four and ten seconds after that.
	 */
	public static void main(String[] args) throws InterruptedException {
		byte[][] world = new byte[40 * 16][64_000];
		AtomicBoolean loaded = new AtomicBoolean();
		Heap.letItShrink(8000, loaded::get);
		for (int phase = 0; phase < 5; phase++) {
			System.gc();
			long end = System.nanoTime() + new int[] {3, 3, 3, 4, 6}[phase] * 1_000_000_000L;
			for (long last = System.nanoTime(), now; last < end; last = now) {
				Thread.sleep(10);
				now = System.nanoTime();
				garbage = new byte[phase == 2 ? (int) Math.min((now - last) / 10, 20_000_000) : 100]; // a busy computer sleeps longer
			}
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
