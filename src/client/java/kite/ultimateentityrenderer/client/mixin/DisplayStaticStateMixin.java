package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 {

import kite.ultimateentityrenderer.client.duck.DroStaticState;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(DisplayEntityRenderState.class)
public abstract class DisplayStaticStateMixin implements DroStaticState {
	@Unique
	private Display dro$entity;

	@Unique
	private boolean dro$eligible;

	@Override
	public Display dro$entity() {
		return dro$entity;
	}

	@Override
	public boolean dro$eligible() {
		return dro$eligible;
	}

	@Override
	public void dro$set(Display entity, boolean eligible) {
		this.dro$entity = entity;
		this.dro$eligible = eligible;
	}
}
//?}
