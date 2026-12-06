package kite.ultimateentityrenderer.client.duck;

//? if >=26.1 {

import kite.ultimateentityrenderer.client.instancing.StaticDisplays;

/** Mixed into every entity: the instances recorded for a display, dropped whenever something that shapes them changes. */
public interface DroStaticHolder {
	StaticDisplays.Entry dro$staticEntry();

	void dro$staticEntry(StaticDisplays.Entry entry);

	/** The display's own tick has applied what a data update asked for; whatever was recorded in between is old. */
	void dro$tickDone();
}
//?}
