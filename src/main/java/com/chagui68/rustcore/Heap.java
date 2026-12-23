package com.chagui68.rustcore;

import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.VMOption;
import java.lang.management.ManagementFactory;

/** By default G1 keeps most of the heap it once needed. These flags can change while the game runs. */
final class Heap {
	private Heap() {
	}

	static void letItShrink() {
		try {
			HotSpotDiagnosticMXBean jvm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
			if (jvm.getVMOption("UseG1GC").getValue().equals("true")) {
				setUnlessChosen(jvm, "MinHeapFreeRatio", 15);
				setUnlessChosen(jvm, "MaxHeapFreeRatio", 35);
				setUnlessChosen(jvm, "G1PeriodicGCInterval", 120_000);
			}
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
