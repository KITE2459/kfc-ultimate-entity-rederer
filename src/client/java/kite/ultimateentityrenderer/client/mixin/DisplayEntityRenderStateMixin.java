package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 {

import kite.ultimateentityrenderer.client.duck.DroKeyHolder;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(DisplayEntityRenderState.class)
public abstract class DisplayEntityRenderStateMixin implements DroKeyHolder {
	@Unique
	private DisplayMeshKey dro$key;

	@Override
	public DisplayMeshKey dro$getKey() {
		return dro$key;
	}

	@Override
	public void dro$setKey(DisplayMeshKey key) {
		this.dro$key = key;
	}
}
//?}
