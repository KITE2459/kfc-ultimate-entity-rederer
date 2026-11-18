package kite.ultimateentityrenderer.client.mixin;

import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Reaches a text display's line width, which sizes its culling box. The getter is private on the older
 * versions and public on the newer ones; an invoker serves both, so every version goes through this.
 */
@Mixin(Display.TextDisplay.class)
public interface TextDisplayLineWidthAccessor {
	@Invoker("getLineWidth")
	int dro$lineWidth();
}
