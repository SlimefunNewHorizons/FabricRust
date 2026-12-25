package com.chagui68.rustcore.mixin.client;

import com.chagui68.rustcore.StateNames;
import java.util.Map;
import net.minecraft.client.resources.model.ModelManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Once everything is loaded the game finds the model of a block by its state, and needs this map for items only. */
@Mixin(value = ModelManager.class, priority = 2000) // after the mods that change models here
abstract class ModelManagerMixin {
	@Shadow
	private Map<Object, Object> bakedRegistry;

	@Inject(method = "apply(Lnet/minecraft/client/resources/model/ModelBakery;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("TAIL"))
	private void rustcore$dropNames(CallbackInfo info) {
		bakedRegistry = StateNames.drop(bakedRegistry);
		StateNames.loader.accept(bakedRegistry);
		StateNames.loader = StateNames.NONE; // or it would stay in memory because of us
	}
}
