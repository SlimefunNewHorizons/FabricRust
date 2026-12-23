package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.ExpiringMap;
import java.util.Map;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureTemplateManager.class)
abstract class StructureTemplateManagerMixin {
	@Mutable
	@Shadow
	@Final
	private Map<?, ?> structureRepository;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void rustcore$expire(CallbackInfo ci) {
		structureRepository = new ExpiringMap<>();
	}
}
