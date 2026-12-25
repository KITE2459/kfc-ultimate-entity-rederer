package uerfuzzmx;

import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Test only, 26.1 and 26.2 (GLFW; 26.3 on uses SDL, which takes environment variables): the window must not take focus. */
@Mixin(targets = "com.mojang.blaze3d.platform.Window")
public class NoFocus {
	@Inject(method = "createGlfwWindow", at = @At(value = "INVOKE",
			target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false), remap = false)
	private static void uerfuzz$noFocus(CallbackInfoReturnable<Long> cir) {
		GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
		GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
		System.out.println("UERFUZZ window created without focus");
	}
}
