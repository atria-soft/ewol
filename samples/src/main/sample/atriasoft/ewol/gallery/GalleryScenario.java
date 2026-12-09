package sample.atriasoft.ewol.gallery;

/**
 * A few steps that show an entry moving: a menu opens, a field is typed in, a slider is dragged. The site tool films
 * them as a GIF, {@code GalleryTest} runs them on the headless driver. They are written with the gestures of a user
 * ({@link GalleryDriver}) and never touch the widget by its setters.
 */
@FunctionalInterface
public interface GalleryScenario {
	/**
	 * Play the steps.
	 * @param driver the gestures, on the widget of the entry already shown
	 */
	void play(GalleryDriver driver);
}
