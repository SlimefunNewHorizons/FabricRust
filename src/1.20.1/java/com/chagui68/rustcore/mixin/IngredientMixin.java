package com.chagui68.rustcore.mixin;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An ingredient makes a stack for every item in its tags and keeps them all. A recipe viewer asks every recipe for them
 * once, which leaves over a million stacks in a large modpack. The game makes them again when somebody asks later.
 */
@Mixin(Ingredient.class)
abstract class IngredientMixin {
	@Unique
	private static final Set<IngredientMixin> rustcore$FULL = Collections.newSetFromMap(new IdentityHashMap<>());

	@Shadow
	private ItemStack[] itemStacks;
	@Unique
	private boolean rustcore$used;

	/** The game reads the field twice, and a sweep on another thread may come in between. */
	@Inject(method = "getItems", at = @At("HEAD"), cancellable = true)
	private void rustcore$use(CallbackInfoReturnable<ItemStack[]> info) {
		ItemStack[] items = itemStacks;
		rustcore$used = true;
		if (items != null) {
			info.setReturnValue(items);
		}
	}

	/** Not required: a mod that brings its own way to make the items also decides how long they stay. */
	@Inject(method = "getItems", require = 0, at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER,
			target = "Lnet/minecraft/world/item/crafting/Ingredient;itemStacks:[Lnet/minecraft/world/item/ItemStack;"))
	private void rustcore$remember(CallbackInfoReturnable<ItemStack[]> info) {
		synchronized (rustcore$FULL) {
			if (rustcore$FULL.isEmpty()) {
				rustcore$sweepLater();
			}
			rustcore$FULL.add(this);
		}
	}

	@Unique
	private static void rustcore$sweepLater() {
		CompletableFuture.delayedExecutor(2, TimeUnit.MINUTES).execute(() -> rustcore$sweep());
	}

	@Unique
	private static void rustcore$sweep() {
		synchronized (rustcore$FULL) {
			// Not removeIf: Fabric Loader 0.16 leaves the name of this class in a lambda that takes it, and the game stops.
			for (Iterator<IngredientMixin> all = rustcore$FULL.iterator(); all.hasNext();) {
				IngredientMixin ingredient = all.next();
				if (!ingredient.rustcore$used) {
					ingredient.itemStacks = null;
					all.remove();
				}
				ingredient.rustcore$used = false;
			}
			if (!rustcore$FULL.isEmpty()) {
				rustcore$sweepLater();
			}
		}
	}
}
