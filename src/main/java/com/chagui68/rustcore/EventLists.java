package com.chagui68.rustcore;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;

/**
 * Older builds of Forge make five empty lists for every pair of an event and a mod: 60 MB in a pack of 400 mods. Newer
 * ones make a list when its first listener arrives, and here the older ones learn the same.
 */
final class EventLists {
	private EventLists() {
	}

	/** Replaces the empty lists. Returns how many bytes that frees. */
	static long pack() throws Throwable {
		VarHandle priorities;
		VarHandle writeLock;
		VarHandle instances;
		List<Object> events;
		try {
			Class<?> list = Class.forName("net.minecraftforge.eventbus.ListenerList");
			Class<?> instance = Class.forName("net.minecraftforge.eventbus.ListenerList$ListenerListInst");
			MethodHandles.Lookup lookup = OpenJars.unlimitedLookup();
			priorities = lookup.findVarHandle(instance, "priorities", ArrayList.class);
			writeLock = lookup.findVarHandle(instance, "writeLock", Semaphore.class);
			instances = lookup.findVarHandle(list, "lists", instance.arrayType());
			MethodHandle all = lookup.findStaticGetter(list, "allLists", List.class);
			synchronized (list) {
				events = new ArrayList<>((List<?>) all.invoke());
			}
		} catch (ClassNotFoundException | NoSuchFieldException e) {
			return 0; // a newer event bus
		}
		long freed = 0;
		for (Object event : events) {
			for (Object instance : (Object[]) instances.getVolatile(event)) {
				// The event bus takes this lock for everything it does with the lists.
				Semaphore lock = (Semaphore) writeLock.get(instance);
				lock.acquireUninterruptibly();
				try {
					ArrayList<?> lists = (ArrayList<?>) priorities.get(instance);
					if (!lists.isEmpty() && lists.stream().allMatch(each -> ((List<?>) each).isEmpty())) {
						priorities.set(instance, new OnDemand());
						freed += 40 + 24L * lists.size();
					}
				} finally {
					lock.release();
				}
			}
		}
		return freed;
	}

	/** Makes a list when the event bus asks for it. */
	private static final class OnDemand extends ArrayList<ArrayList<Object>> {
		@Override
		public ArrayList<Object> get(int priority) {
			while (size() <= priority) {
				add(new ArrayList<>());
			}
			return super.get(priority);
		}
	}
}
