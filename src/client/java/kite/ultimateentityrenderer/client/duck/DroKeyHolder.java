package kite.ultimateentityrenderer.client.duck;

//? if >=1.21.2 {

import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;

/**
 * Carried on the display render state from extraction to submission.
 *
 * <p>In 26.x the entity is gone by the time a display is submitted - only its render state is left -
 * so whatever identifies the mesh (the block state, the item stack) has to be recorded while the
 * entity is still at hand.
 */
public interface DroKeyHolder {
	DisplayMeshKey dro$getKey();

	void dro$setKey(DisplayMeshKey key);
}
//?}
