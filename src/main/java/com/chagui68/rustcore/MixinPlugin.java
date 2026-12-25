package com.chagui68.rustcore;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Hands Mixin only the classes of the features that are on, so a disabled feature never touches the game. */
public final class MixinPlugin implements IMixinConfigPlugin {
	/** Some features have nothing to change in some Minecraft versions, and their mixins are not in the jar. */
	static boolean exists(String mixin) {
		return MixinPlugin.class.getResource("mixin/" + mixin.replace('.', '/') + ".class") != null;
	}

	@Override
	public List<String> getMixins() {
		return Stream.concat(Stream.of("CommandsMixin"),
				Stream.of(Feature.values()).filter(Feature::on).flatMap(feature -> feature.mixins.stream())).toList();
	}

	@Override
	public boolean shouldApplyMixin(String target, String mixin) {
		return true;
	}

	@Override
	public void onLoad(String mixinPackage) {
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public void acceptTargets(Set<String> ours, Set<String> others) {
	}

	@Override
	public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {
	}

	@Override
	public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
		if (mixin.endsWith(".client.ItemStackMixin")) {
			// CIT Resewn for Fabric adds eight objects to every item. Only the few items on the screen need them.
			LazyFields.apply(node, "Lshcm/shsupercm/fabric/citresewn/cit/CITCache");
		}
	}
}
