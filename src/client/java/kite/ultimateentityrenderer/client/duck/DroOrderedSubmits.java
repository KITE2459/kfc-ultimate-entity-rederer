package kite.ultimateentityrenderer.client.duck;

//? if >=1.21.9 {

/**
 * The submit order of a {@code SubmitNodeCollection}. Vanilla draws a lower order first and does not keep
 * the number anywhere on the collection; armour relies on it (an overlay or a trim lies on its base).
 */
public interface DroOrderedSubmits {
	void dro$setOrder(int order);
}
//?}
