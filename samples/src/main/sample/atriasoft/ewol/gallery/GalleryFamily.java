package sample.atriasoft.ewol.gallery;

import java.util.Locale;

/** The families of the gallery, in the order of its list. The name of a family is its translation key. */
public enum GalleryFamily {
	INPUTS,
	BUTTONS,
	DISPLAY,
	LISTS,
	DATES,
	CONTAINERS,
	NAVIGATION,
	DIALOGS,
	MENUS,
	CHARTS,
	MEDIA,
	CODE,
	FEEDBACK;

	/** @return the key of the title of the family: {@code showcase.gallery.family.NAME} */
	public String titleKey() {
		return "showcase.gallery.family." + name().toLowerCase(Locale.ROOT);
	}
}
