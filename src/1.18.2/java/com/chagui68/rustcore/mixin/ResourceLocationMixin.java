package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.Names;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every identifier read from a file brings its own copy of the name of its mod. */
@Mixin(ResourceLocation.class)
abstract class ResourceLocationMixin {
	@Mutable
	@Shadow
	@Final
	protected String namespace;

	/** Every other constructor ends in one of these. Without remap = false the refmap for Forge would name only one. */
	@Inject(method = {"<init>([Ljava/lang/String;)V", "<init>(Ljava/lang/String;Ljava/lang/String;)V"}, at = @At("TAIL"), remap = false)
	private void rustcore$share(CallbackInfo ci) {
		namespace = Names.share(namespace);
	}
}
