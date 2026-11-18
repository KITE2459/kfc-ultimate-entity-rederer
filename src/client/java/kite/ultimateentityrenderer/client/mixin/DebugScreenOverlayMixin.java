package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.9 {
/*import java.util.List;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// F3 counters before 1.21.9, which has no debug screen entries: appended to the left column.
@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {
	@Inject(method = "getGameInformation", at = @At("RETURN"), require = 0)
	private void dro$appendStats(CallbackInfoReturnable<List<String>> cir) {
		if (!DroConfig.get().debug.hudLines) return;
		List<String> lines = cir.getReturnValue();
		if (lines == null) return;
		lines.add("");
		lines.addAll(DroStats.debugLines());
	}
}
*///?}
