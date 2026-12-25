package dev.latvian.mods.kubejs.recipe;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Stands in for the class of KubeJS for Minecraft 1.19.2 and 1.20.1, so the tests need no other mod. */
public class RecipesEventJS {
	public final Map<Object, Object> originalRecipes = new HashMap<>(Map.of("stick", "changed"));
	public final Collection<Object> addedRecipes = new ArrayList<>(List.of("torch"));
	public final Map<Object, Object> takenIds = new HashMap<>(Map.of("stick", "changed", "torch", "added"));
	private final Map<String, Object> recipeFunctions = Map.of("shaped", this);

	public void post(Object recipeManager, Map<Object, Object> recipes) {
		recipes.putAll(originalRecipes);
		addedRecipes.forEach(recipe -> recipes.put(recipe, "added"));
	}

	public List<Object> kept() {
		return List.of(originalRecipes, addedRecipes, takenIds, recipeFunctions.keySet());
	}
}
