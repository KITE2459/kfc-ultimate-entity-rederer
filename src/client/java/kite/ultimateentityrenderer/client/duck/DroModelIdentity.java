package kite.ultimateentityrenderer.client.duck;

//? if >=1.21.6 {

/**
 * Which models an item render state resolved to, as one number. Item models report that for vanilla's own
 * icon cache; a clock or compass changes it without its stack changing.
 */
public interface DroModelIdentity {
	long dro$modelIdentity();
}
//?}
