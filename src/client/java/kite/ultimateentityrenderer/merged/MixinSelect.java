package kite.ultimateentityrenderer.merged;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * In the single jar every group has a mixin config of its own with an empty list. This plugin hands
 * out a group's mixins only when that group is the one for the running Minecraft version; the others
 * are never even loaded, which matters because their targets do not exist on this version.
 */
public final class MixinSelect implements IMixinConfigPlugin {
	private List<String> mine = List.of();

	@Override
	public void onLoad(String mixinPackage) {
		String g = mixinPackage.substring(mixinPackage.lastIndexOf('.') + 1);
		if (g.equals(Variants.group())) mine = Variants.mixins(g).stream().filter(MixinSelect::modPresent).toList();
	}

	// Mixins into another mod's classes: left out when that mod is absent, or Mixin warns about the missing class.
	private static boolean modPresent(String mixin) {
		if (mixin.endsWith("IrisBufferSourceMixin")) return loaded("iris");
		if (mixin.endsWith("ImmediatelyFastBufferSourceMixin")) return loaded("immediatelyfast");
		return true;
	}

	private static boolean loaded(String modId) {
		return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(modId);
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public List<String> getMixins() {
		return mine;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		return true;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
