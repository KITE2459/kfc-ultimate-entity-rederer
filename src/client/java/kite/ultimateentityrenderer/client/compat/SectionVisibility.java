package kite.ultimateentityrenderer.client.compat;

//? if >=1.21.9 && <26.1 {
/*import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
*///?}

/** What vanilla's extraction asks about the section an entity is in, on the versions that name it differently. */
public final class SectionVisibility {
	private SectionVisibility() {
	}

	//? if >=1.21.11 && <26.1 {
	/*public static boolean visible(LevelRenderer renderer, BlockPos pos) {
		return renderer.isSectionCompiledAndVisible(pos);
	}
	*///?} else if >=1.21.9 && <26.1 {
	/*public static boolean visible(LevelRenderer renderer, BlockPos pos) {
		return renderer.isSectionCompiled(pos);
	}
	*///?}
}
