package kite.ultimateentityrenderer.client.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Display;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes the tracked translation/scale so the culling code can size a display without paying for
 * a transformation decomposition (which lazily builds and inverts matrices).
 *
 * <p>It also reaches the display's width and height, whose getters are private on the older versions
 * (an invoker serves both).
 */
@Mixin(Display.class)
public interface DisplayEntityDataAccessor {
	@Accessor("DATA_TRANSLATION_ID")
	static EntityDataAccessor<Vector3fc> dro$translation() {
		throw new AssertionError("mixin accessor was not applied");
	}

	@Accessor("DATA_SCALE_ID")
	static EntityDataAccessor<Vector3fc> dro$scale() {
		throw new AssertionError("mixin accessor was not applied");
	}

	@Invoker("getWidth")
	float dro$width();

	@Invoker("getHeight")
	float dro$height();
}
