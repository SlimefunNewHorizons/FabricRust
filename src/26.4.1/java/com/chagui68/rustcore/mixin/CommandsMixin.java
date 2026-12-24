package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.RustCore;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
abstract class CommandsMixin {
	/** Since 26.4 the game no longer keeps the dispatcher after this. */
	@Inject(method = "registerVanillaCommands", at = @At("TAIL"))
	private static void rustcore$register(CommandDispatcher<CommandSourceStack> dispatcher, Commands.CommandSelection side,
			CommandBuildContext context, CallbackInfo ci) {
		RustCore.register(dispatcher);
	}
}
