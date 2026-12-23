package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.PackedBlocks;
import java.util.List;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureTemplate.Palette.class)
abstract class StructurePaletteMixin {
	@Mutable
	@Shadow
	@Final
	private List<StructureTemplate.StructureBlockInfo> blocks;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void rustcore$pack(CallbackInfo ci) {
		blocks = PackedBlocks.pack(blocks);
	}
}
