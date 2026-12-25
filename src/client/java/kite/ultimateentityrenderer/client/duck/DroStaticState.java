package kite.ultimateentityrenderer.client.duck;

//? if >=1.21.2 {

import net.minecraft.world.entity.Display;

/** Carried on a display's render state from extraction to submission: whose it is, and whether it may be recorded. */
public interface DroStaticState {
	Display dro$entity();

	boolean dro$eligible();

	void dro$set(Display entity, boolean eligible);
}
//?}
