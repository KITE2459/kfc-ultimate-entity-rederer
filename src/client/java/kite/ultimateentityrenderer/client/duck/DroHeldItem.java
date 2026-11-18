package kite.ultimateentityrenderer.client.duck;

//? if >=1.21.4 {

/**
 * Marks an item render state as a hand-held item: its mesh key is not recorded at extraction but worked
 * out from the model it resolved to when it is submitted. A held item's model depends on the holder
 * (a bow's pull, a shield raised), so the stack alone does not say which geometry will be drawn.
 */
public interface DroHeldItem {
	void dro$markHeld();
}
//?}
