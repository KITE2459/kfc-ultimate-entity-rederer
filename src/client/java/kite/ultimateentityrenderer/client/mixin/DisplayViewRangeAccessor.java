package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 {

import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface DisplayViewRangeAccessor {
	@Invoker("getViewRange")
	float dro$viewRange();
}
//?}
