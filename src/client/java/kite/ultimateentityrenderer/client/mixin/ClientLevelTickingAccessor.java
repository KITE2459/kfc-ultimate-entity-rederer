package kite.ultimateentityrenderer.client.mixin;

//? if >=26.2 {

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.entity.EntityTickList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The list vanilla ticks; parked and sleeping displays are taken out of it. */
@Mixin(ClientLevel.class)
public interface ClientLevelTickingAccessor {
	@Accessor("tickingEntities")
	EntityTickList dro$ticking();
}
//?}
