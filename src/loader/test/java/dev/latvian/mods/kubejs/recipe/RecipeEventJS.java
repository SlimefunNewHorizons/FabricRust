package dev.latvian.mods.kubejs.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Stands in for the class of KubeJS for Minecraft 1.18.2, so the tests need no other mod. */
public class RecipeEventJS {
	private final List<Object> originalRecipes = new ArrayList<>(List.of("stick"));
	final List<Object> addedRecipes = new ArrayList<>(List.of("torch"));
	private final Map<String, Object> recipeFunctions = Map.of("shaped", this);

	public void post(Object recipeManager, Map<Object, Object> recipes) {
		originalRecipes.forEach(recipe -> recipes.put(recipe, "changed"));
		addedRecipes.forEach(recipe -> recipes.put(recipe, "added"));
	}

	public List<Object> kept() {
		return List.of(originalRecipes, addedRecipes, recipeFunctions.keySet());
	}
}
