package com.chagui68.rustcore.mixin.client;

import com.chagui68.rustcore.StateNames;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.resources.model.ModelBakery;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Balm and Porting Lib, which is part of Create, keep the model loader, and with it everything that only loading needed. */
@Mixin(ModelBakery.class)
abstract class ModelBakeryMixin implements Consumer<Map<Object, Object>> {
	@Shadow
	@Final
	private Map<?, ?> bakedCache;
	@Shadow
	@Final
	private Map<?, ?> topLevelModels;
	@Mutable
	@Shadow
	@Final
	private Map<Object, Object> unbakedCache;
	@Mutable
	@Shadow
	@Final
	private Map<Object, Object> bakedTopLevelModels;
	/** The text of every block's model list, as the JSON library read it. */
	@Mutable
	@Shadow
	@Final
	private Map<?, ?> blockStateResources;

	/** The game asks for the groups once, when all models are ready. Old versions of Fabric Loader cannot load a lambda here. */
	@Inject(method = "getModelGroups", at = @At("HEAD"))
	private void rustcore$freeLater(CallbackInfoReturnable<?> info) {
		StateNames.loader = this;
	}

	/** Comes after the other mods that use the loader. ModernFix brings another map if it still needs all this. */
	@Override
	public void accept(Map<Object, Object> models) {
		if (bakedCache instanceof HashMap) {
			bakedCache.clear();
			topLevelModels.clear();
			blockStateResources = Map.of();
			unbakedCache = StateNames.drop(unbakedCache);
			bakedTopLevelModels = models;
		}
	}
}
