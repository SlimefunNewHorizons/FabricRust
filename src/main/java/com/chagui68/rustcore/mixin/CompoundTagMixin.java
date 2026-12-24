package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.SmallMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CompoundTag.class)
abstract class CompoundTagMixin {
	@Mutable
	@Shadow
	@Final
	private Map<String, Tag> tags;

	/**
	 * Only the maps that the game, Lithium, C2ME and ModernFix use. Another class or a subclass may keep the map it gave
	 * and count on its order, or on nobody changing it.
	 */
	@Inject(method = "<init>(Ljava/util/Map;)V", at = @At("TAIL"))
	private void rustcore$compact(CallbackInfo ci) {
		if (((Object) this).getClass() == CompoundTag.class && !(tags instanceof LinkedHashMap)
				&& (tags instanceof HashMap || tags instanceof Object2ObjectOpenHashMap)) {
			tags = new SmallMap<>(tags);
		}
	}
}
