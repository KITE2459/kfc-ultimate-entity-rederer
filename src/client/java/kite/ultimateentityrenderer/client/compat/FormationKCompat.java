package kite.ultimateentityrenderer.client.compat;

//? if >=26.3 {
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * The Formation K addon turns wheels and rolls karts inside {@code DisplayRenderer.submit}, from client state that
 * changes no entity data. A display it marks that way has to be extracted and submitted every frame: kept and
 * replayed, it only moved when its record was refreshed.
 */
public final class FormationKCompat {
	private static final MethodHandle WHEEL;
	private static final MethodHandle ROLL;

	static {
		MethodHandle wheel = null;
		MethodHandle roll = null;
		if (FabricLoader.getInstance().isModLoaded("formationk-official")) {
			try {
				Class<?> accessor = Class.forName("loggamja.formationk.interfaces.DisplayEntityRenderStateAccessor");
				Class<?> part = Class.forName("loggamja.formationk.helper.WheelManager$WheelPartInfo");
				MethodType taken = MethodType.methodType(Object.class, Object.class);
				wheel = MethodHandles.publicLookup()
						.findVirtual(accessor, "formationk$getWheel", MethodType.methodType(part)).asType(taken);
				roll = MethodHandles.publicLookup()
						.findVirtual(accessor, "formationk$getRollKey", MethodType.methodType(java.util.UUID.class)).asType(taken);
			} catch (ReflectiveOperationException e) {
				LoggerFactory.getLogger("kfc-ultimate-entity-renderer/formationk")
						.warn("Formation K is installed but its animated displays cannot be told apart", e);
			}
		}
		WHEEL = wheel;
		ROLL = roll;
	}

	private FormationKCompat() {
	}

	/** @return true when Formation K poses this display anew each frame. */
	public static boolean animates(DisplayEntityRenderState state) {
		if (WHEEL == null || ROLL == null) return false;
		try {
			return (Object) WHEEL.invokeExact((Object) state) != null || (Object) ROLL.invokeExact((Object) state) != null;
		} catch (Throwable e) {
			return false;
		}
	}
}
//?}
