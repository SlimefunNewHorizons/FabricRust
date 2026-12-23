package com.chagui68.rustcore;

import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.VMOption;
import java.lang.management.ManagementFactory;
import java.util.Timer;
import java.util.TimerTask;

/** By default G1 keeps most of the heap it once needed. These flags can change while the game runs. */
final class Heap {
	private static final String INTERVAL = "G1PeriodicGCInterval";
	private static final int PAUSE = 120_000;

	private Heap() {
	}

	/** From 26.1 on the launcher starts the game with ZGC, which has none of these flags. */
	static boolean isG1() {
		return ManagementFactory.getGarbageCollectorMXBeans().stream().anyMatch(gc -> gc.getName().startsWith("G1"));
	}

	static void letItShrink() {
		letItShrink(PAUSE);
	}

	static void letItShrink(int firstPause) {
		try {
			HotSpotDiagnosticMXBean jvm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
			if (isDefault(jvm, "MaxHeapFreeRatio")) {
				jvm.setVMOption("MaxHeapFreeRatio", "60");
			}
			if (isDefault(jvm, INTERVAL)) {
				new Timer("Heap shrinker", true).schedule(new TimerTask() {
					private long size;

					@Override
					public void run() {
						long now = Runtime.getRuntime().totalMemory();
						if (now != size) { // otherwise the last marking had nothing left to return
							size = now;
							startMarking(jvm);
						}
					}
				}, firstPause, PAUSE);
			}
		} catch (RuntimeException | LinkageError e) {
			Platform.LOG.warn("This Java cannot change its heap settings while running", e);
		}
	}

	/**
	 * G1 returns memory when it finishes marking the heap, and once a world is loaded it may never start to again. It has
	 * a timer for that, but every small collection winds it up, so in a running game it would never ring by itself.
	 */
	private static void startMarking(HotSpotDiagnosticMXBean jvm) {
		jvm.setVMOption(INTERVAL, "100");
		try {
			Thread.sleep(1100); // G1 looks at the flag once per second
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		jvm.setVMOption(INTERVAL, "0");
	}

	private static boolean isDefault(HotSpotDiagnosticMXBean jvm, String name) {
		return jvm.getVMOption(name).getOrigin() == VMOption.Origin.DEFAULT;
	}
}
