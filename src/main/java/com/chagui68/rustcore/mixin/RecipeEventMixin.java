package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.Leftovers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * KubeJS turns every recipe into objects for the scripts that change recipes. A script with a function for the result of
 * a recipe keeps the event, and with it all these objects, although nothing reads them once the recipes are ready.
 */
@Pseudo
@Mixin(targets = {"dev.latvian.mods.kubejs.recipe.RecipeEventJS", "dev.latvian.mods.kubejs.recipe.RecipesEventJS"}, remap = false, priority = 2000)
abstract class RecipeEventMixin {
	@Inject(method = "post", at = @At("RETURN"), require = 0)
	private void rustcore$forgetRecipes(CallbackInfo info) {
		Leftovers.empty(this, "originalRecipes", "addedRecipes", "removedRecipes", "modifiedRecipes", "fallbackedRecipes", "takenIds");
	}
}
