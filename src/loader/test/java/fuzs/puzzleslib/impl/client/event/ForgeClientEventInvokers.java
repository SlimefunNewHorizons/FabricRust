package fuzs.puzzleslib.impl.client.event;

import com.google.common.base.Suppliers;
import java.util.Set;
import java.util.function.Supplier;

/** Stands in for the class of Puzzles Lib for Forge. */
public final class ForgeClientEventInvokers {
	public static final Supplier<Set<String>> TOP_LEVEL_MODEL_LOCATIONS = Suppliers.memoize(() -> Set.of("stone#"));

	private ForgeClientEventInvokers() {
	}
}
