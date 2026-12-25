package kite.ultimateentityrenderer.client.duck;

//? if >=1.21 {

import kite.ultimateentityrenderer.client.instancing.StaticDisplays;

/** Mixed into every entity: the instances recorded for a display, dropped whenever something that shapes them changes. */
public interface DroStaticHolder {
	StaticDisplays.Entry dro$staticEntry();

	void dro$staticEntry(StaticDisplays.Entry entry);

	/** The display's own tick has applied what a data update asked for; whatever was recorded in between is old. */
	void dro$tickDone();

	/** Nothing about the display has changed or moved for a while: ticking it, or moving it to where it is, does nothing. */
	boolean dro$idle();

	/** Squared distance from which vanilla does not draw the display, at view scale 1; only for an idle one. */
	double dro$rangeSquared();

	//? if >=26.2 {
	float dro$viewRange();

	/** Something is about to happen to the display that its tick or the frame loop has to see. */
	void dro$disturbed();

	/** The section this display sleeps in while it is beyond its view range, or null. */
	kite.ultimateentityrenderer.client.instancing.ParkedDisplays.Dormant dro$dormant();

	void dro$dormant(kite.ultimateentityrenderer.client.instancing.ParkedDisplays.Dormant dormant);
	//?}
}
//?}
