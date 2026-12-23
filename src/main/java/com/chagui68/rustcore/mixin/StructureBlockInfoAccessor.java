package com.chagui68.rustcore.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Public fields up to 1.19.2, a record since. */
@Mixin(StructureTemplate.StructureBlockInfo.class)
public interface StructureBlockInfoAccessor {
	@Accessor("pos")
	BlockPos rustcore$pos();

	@Accessor("state")
	BlockState rustcore$state();

	@Accessor("nbt")
	CompoundTag rustcore$nbt();
}
