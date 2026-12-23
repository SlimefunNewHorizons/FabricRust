package com.chagui68.rustcore.mixin.client;

import com.chagui68.rustcore.StringTable;
import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
	@Mutable
	@Shadow
	@Final
	private Map<String, String> storage;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void rustcore$pack(CallbackInfo ci) {
		storage = StringTable.of(storage);
	}
}
