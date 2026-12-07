package sample.atriasoft.ewol.gallery;

import java.util.ArrayList;
import java.util.List;

/** Every entry of the gallery, family by family. */
public final class Gallery {
	private static final List<Class<?>> SOURCES = List.of(GalleryInputs.class, GalleryButtons.class,
			GalleryDisplay.class, GalleryLists.class, GalleryDates.class, GalleryContainers.class,
			GalleryNavigation.class, GalleryDialogs.class, GalleryMenus.class, GalleryCharts.class,
			GalleryMedia.class, GalleryCode.class, GalleryFeedback.class);

	private Gallery() {
	}

	/** @return the entries of every family, in the order of the families (the order of the list on the page) */
	public static List<GalleryEntry> entries() {
		final List<GalleryEntry> all = new ArrayList<>();
		all.addAll(GalleryInputs.entries());
		all.addAll(GalleryButtons.entries());
		all.addAll(GalleryDisplay.entries());
		all.addAll(GalleryLists.entries());
		all.addAll(GalleryDates.entries());
		all.addAll(GalleryContainers.entries());
		all.addAll(GalleryNavigation.entries());
		all.addAll(GalleryDialogs.entries());
		all.addAll(GalleryMenus.entries());
		all.addAll(GalleryCharts.entries());
		all.addAll(GalleryMedia.entries());
		all.addAll(GalleryCode.entries());
		all.addAll(GalleryFeedback.entries());
		return all;
	}

	/** @return the classes that hold the marked code, to check that every marker has an entry */
	public static List<Class<?>> sources() {
		return SOURCES;
	}
}
