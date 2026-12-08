package kite.ultimateentityrenderer.client;

//? if >=1.21.9 {

import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
//? if >=1.21.11 {
import org.jspecify.annotations.Nullable;
//?} else {
/*import org.jetbrains.annotations.Nullable;
*///?}

/**
 * The counters, shown only while F3 is open. They are added as one group, so they stay together as a
 * single block in the left column instead of being interleaved with other mods' lines. Switched on
 * with {@code debug.hudLines}. Before 1.21.9 the same lines come from {@code DebugScreenOverlayMixin}.
 */
public final class DroDebugEntry implements DebugScreenEntry {
	//? if >=26.4 {
	/*private static final net.minecraft.client.gui.components.debug.DebugGroup GROUP = net.minecraft.client.gui.components.debug.DebugGroups.MISC;
	*///?} else if >=1.21.11 {
	private static final Identifier GROUP = Identifier.fromNamespaceAndPath(KfcUltimateEntityRendererClient.MOD_ID, "stats");
	//?} else {
	/*private static final ResourceLocation GROUP = ResourceLocation.fromNamespaceAndPath(KfcUltimateEntityRendererClient.MOD_ID, "stats");
	*///?}

	@Override
	public void display(
			DebugScreenDisplayer displayer,
			@Nullable Level level,
			@Nullable LevelChunk clientChunk,
			@Nullable LevelChunk serverChunk) {
		if (!DroConfig.get().debug.hudLines) return;
		displayer.addToGroup(GROUP, DroStats.debugLines());
	}

	@Override
	public boolean isAllowed(boolean reducedDebugInfo) {
		return true;
	}
}
//?}
