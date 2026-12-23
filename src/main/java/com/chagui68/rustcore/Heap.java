package com.chagui68.rustcore;

import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.VMOption;
import java.lang.management.ManagementFactory;

/** By default G1 keeps most of the heap it once needed. These flags can change while the game runs. */
final class Heap {
	private Heap() {
	}

	/** From 26.1 on the launcher starts the game with ZGC, which gives memory back on its own. */
	static boolean isG1() {
		return ManagementFactory.getGarbageCollectorMXBeans().stream().anyMatch(gc -> gc.getName().startsWith("G1"));
	}

	static void letItShrink() {
		try {
			HotSpotDiagnosticMXBean jvm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
			setUnlessChosen(jvm, "MinHeapFreeRatio", 15);
			setUnlessChosen(jvm, "MaxHeapFreeRatio", 35);
			setUnlessChosen(jvm, "G1PeriodicGCInterval", 120_000);
		} catch (RuntimeException | LinkageError e) {
			Platform.LOG.warn("This Java cannot change its heap settings while running", e);
		}
	}

	private static void setUnlessChosen(HotSpotDiagnosticMXBean jvm, String name, int value) {
		if (jvm.getVMOption(name).getOrigin() == VMOption.Origin.DEFAULT) {
			jvm.setVMOption(name, Integer.toString(value));
		}
	}
}
