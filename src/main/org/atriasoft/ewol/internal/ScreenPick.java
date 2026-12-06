/*
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.internal;

import java.util.Objects;
import java.util.function.Consumer;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.gale.context.ColorPickHandle;
import org.atriasoft.gale.context.ColorPickResult;
import org.atriasoft.gale.context.GaleContext;
import org.atriasoft.gale.window.pick.ScreenPicker;

/**
 * The way a widget picks a color anywhere on the screen (the eyedropper of the color picker): gale's
 * {@link GaleContext#pickScreenColor}, with the result handed to the UI thread, or the fake of a test
 * ({@code HeadlessUi}), so that a widget never sees which one answers.
 */
public final class ScreenPick {
	/** What a test puts in place of gale, null for gale. */
	private static volatile ScreenPicker override = null;

	private ScreenPick() {
	}

	/**
	 * Put a picker in place of gale's (a test), or gale's back.
	 * @param picker the picker, null for the real platform
	 */
	public static void setOverride(final ScreenPicker picker) {
		override = picker;
	}

	/**
	 * @return true when a color can be picked from the screen here (the eyedropper is shown only then)
	 */
	public static boolean isSupported() {
		final ScreenPicker fake = override;
		if (fake != null) {
			return fake.isSupported();
		}
		final GaleContext gale = GaleContext.getContext();
		return gale != null && gale.isScreenPickSupported();
	}

	/**
	 * Start a pick. It never blocks; the result is given once, on the UI thread ({@link Ewol#runLater}).
	 * @param onResult what receives the result (not null)
	 * @return the handle that gives the pick up (any thread, more than once)
	 */
	public static ColorPickHandle pick(final Consumer<ColorPickResult> onResult) {
		Objects.requireNonNull(onResult, "ScreenPick.pick(null): give what receives the result");
		final Consumer<ColorPickResult> onUi = result -> Ewol.runLater(() -> onResult.accept(result));
		final ScreenPicker fake = override;
		if (fake != null) {
			return fake.pick(onUi);
		}
		final GaleContext gale = GaleContext.getContext();
		if (gale == null) {
			onUi.accept(ColorPickResult.unsupported());
			return ColorPickHandle.NONE;
		}
		return gale.pickScreenColor(onUi);
	}
}
