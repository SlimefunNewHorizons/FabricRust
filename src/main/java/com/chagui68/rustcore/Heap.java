package com.chagui68.rustcore;

import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.VMOption;
import java.lang.management.ManagementFactory;
import java.util.Timer;
import java.util.TimerTask;
import java.util.function.BooleanSupplier;
import javax.management.JMException;
import javax.management.ObjectName;

/** By default G1 keeps most of the heap it once needed. These flags can change while the game runs. */
final class Heap {
	/** Only there Java can ask the system's memory manager to return what it holds for later. */
	private static final boolean LINUX = System.getProperty("os.name").equals("Linux");
	private static final String INTERVAL = "G1PeriodicGCInterval";
	private static final int PAUSE = 120_000;

	private Heap() {
	}

	/** From 26.1 on the launcher starts the game with ZGC, which has none of these flags. */
	static boolean isG1() {
		return ManagementFactory.getGarbageCollectorMXBeans().stream().anyMatch(gc -> gc.getName().startsWith("G1"));
	}

	static boolean canShrink() {
		return isG1() || LINUX;
	}

	static void letItShrink() {
		letItShrink(PAUSE, () -> !Platform.isClient() || Loading.isOver());
	}

	static void letItShrink(int pause, BooleanSupplier loaded) {
		new Timer("Heap shrinker", true).schedule(new TimerTask() {
			private HotSpotDiagnosticMXBean jvm;
			private boolean marks;
			private long size;
			private int idle;

			@Override
			public void run() {
				if (!loaded.getAsBoolean()) {
					return; // the game would need the memory again at once, and that makes loading slower
				}
				try {
					if (jvm == null) {
						jvm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
						marks = isG1() && isDefault(jvm, INTERVAL);
						if (isG1() && isDefault(jvm, "MaxHeapFreeRatio")) {
							jvm.setVMOption("MaxHeapFreeRatio", "50");
						}
					}
					long now = Runtime.getRuntime().totalMemory();
					idle = now == size ? idle + 1 : 0;
					size = now;
					// G1 returns memory while it marks, but it collects most garbage after that, so the next round has to try again.
					// Later ones do it now and then: closing a world leaves garbage too, and that does not change the size.
					if (idle < 2 || idle % 5 == 0) {
						if (marks) {
							startMarking(jvm);
						}
						if (LINUX) {
							trimNative();
						}
					}
				} catch (RuntimeException | LinkageError e) {
					cancel();
					Platform.LOG.warn("This Java cannot change its heap settings while running", e);
				}
			}
		}, pause, pause);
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

	/** What loading used outside the Java heap and freed again stays with the process otherwise, often over 100 MB. */
	static String trimNative() {
		try {
			return (String) ManagementFactory.getPlatformMBeanServer().invoke(
					new ObjectName("com.sun.management:type=DiagnosticCommand"), "systemTrimNativeHeap", null, null);
		} catch (JMException e) {
			return e.toString(); // an older Java, or a system without glibc
		}
	}

	private static boolean isDefault(HotSpotDiagnosticMXBean jvm, String name) {
		return jvm.getVMOption(name).getOrigin() == VMOption.Origin.DEFAULT;
	}
}
