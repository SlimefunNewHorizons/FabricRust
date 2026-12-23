package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.ExpiringMap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureTemplate.class)
abstract class StructureTemplateMixin {
	/** A structure block just copied part of the world into this template. */
	@Inject(method = "fillFromWorld", at = @At("HEAD"))
	private void rustcore$keep(CallbackInfo ci) {
		ExpiringMap.markEdited(this);
	}
}
