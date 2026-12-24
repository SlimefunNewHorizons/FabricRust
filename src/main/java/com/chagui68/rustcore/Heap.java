package com.chagui68.rustcore;

import com.sun.management.GarbageCollectorMXBean;
import com.sun.management.GcInfo;
import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.VMOption;
import java.lang.management.ManagementFactory;
import java.util.Comparator;
import java.util.Objects;
import java.util.Timer;
import java.util.TimerTask;
import java.util.function.BooleanSupplier;
import javax.management.JMException;
import javax.management.ObjectName;

/** By default Java keeps most of the heap it once needed. These flags can change while the game runs. */
final class Heap {
	/** Only there Java can ask the system's memory manager to return what it holds for later. */
	private static final boolean LINUX = System.getProperty("os.name").equals("Linux");
	private static final String INTERVAL = "G1PeriodicGCInterval";
	private static final int PAUSE = 120_000;

	private Heap() {
	}

	static boolean isG1() {
		return collects("G1");
	}

	/** The launcher starts the game with it from 26.1 on. */
	private static boolean isZgc() {
		return collects("ZGC");
	}

	private static boolean collects(String name) {
		return ManagementFactory.getGarbageCollectorMXBeans().stream().anyMatch(gc -> gc.getName().startsWith(name));
	}

	static boolean canShrink() {
		return isG1() || isZgc() || LINUX;
	}

	static void letItShrink() {
		letItShrink(PAUSE, () -> !Platform.isClient() || Loading.isOver());
	}

	static void letItShrink(int pause, BooleanSupplier loaded) {
		if (isZgc()) {
			limitZgc(pause, loaded);
		}
		if (!isG1() && !LINUX) {
			return;
		}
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
	 * ZGC collects when the heap is nearly full, and returns what stayed empty for five minutes. With a limit it collects
	 * earlier. The limit has to follow the game: with too little room for what the game makes, as when a world opens, ZGC
	 * would collect without a break. The game does that in bursts, so what it made counts less and less during the pause.
	 */
	private static void limitZgc(int pause, BooleanSupplier loaded) {
		HotSpotDiagnosticMXBean jvm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
		if (!isDefault(jvm, "SoftMaxHeapSize")) {
			return;
		}
		new Timer("Heap limit", true).schedule(new TimerTask() {
			private long made;
			private long perSecond;

			@Override
			public void run() {
				long before = made;
				made = allocated();
				perSecond = Math.max(made - before, perSecond - perSecond * 2000 / pause);
				GcInfo last = ManagementFactory.getPlatformMXBeans(GarbageCollectorMXBean.class).stream()
						.filter(gc -> gc.getName().endsWith("Cycles")).map(GarbageCollectorMXBean::getLastGcInfo).filter(Objects::nonNull)
						.max(Comparator.comparingLong(GcInfo::getEndTime)).orElse(null);
				if (last != null && loaded.getAsBoolean()) {
					long needed = last.getMemoryUsageAfterGc().entrySet().stream().filter(pool -> pool.getKey().startsWith("Z"))
							.mapToLong(pool -> pool.getValue().getUsed()).sum();
					long limit = needed + Math.max(needed, 5 * perSecond);
					jvm.setVMOption("SoftMaxHeapSize", String.valueOf(Math.min(limit, Runtime.getRuntime().maxMemory())));
				}
			}
		}, 1000, 1000);
	}

	/** Bytes that all threads have made so far. Java 17 does not count them. */
	private static long allocated() {
		try {
			return (long) ManagementFactory.getPlatformMBeanServer()
					.getAttribute(new ObjectName(ManagementFactory.THREAD_MXBEAN_NAME), "TotalThreadAllocatedBytes");
		} catch (JMException e) {
			return 0;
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

	/** What loading used outside the Java heap and freed again stays with the process otherwise, often over 100 MB. */
	static String trimNative() {
		try {
			return (String) ManagementFactory.getPlatformMBeanServer().invoke(
					new ObjectName("com.sun.management:type=DiagnosticCommand"), "systemTrimNativeHeap", null, null);
		} catch (JMException e) {
			return e.toString(); // an older Java, or a system without glibc
		}
	}

	/** Java works out some of its defaults from the size of the heap, and calls those ergonomic. */
	private static boolean isDefault(HotSpotDiagnosticMXBean jvm, String name) {
		VMOption.Origin origin = jvm.getVMOption(name).getOrigin();
		return origin == VMOption.Origin.DEFAULT || origin == VMOption.Origin.ERGONOMIC;
	}
}
