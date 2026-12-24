package com.chagui68.rustcore.mixin.client;

import com.chagui68.rustcore.Leftovers;
import java.lang.ref.WeakReference;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** CIT Resewn for Forge gives every item four references to nothing, for the textures it may find later. One is enough. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	/** Not remapped: that would leave only the first of the constructors. */
	@Redirect(method = "<init>*", remap = false, require = 0, at = @At(value = "NEW", remap = false,
			target = "(Ljava/lang/Object;)Ljava/lang/ref/WeakReference;"))
	private WeakReference<Object> rustcore$share(Object item) {
		return item == null ? Leftovers.NOTHING : new WeakReference<>(item);
	}
}
