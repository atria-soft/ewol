/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.backend3d.OpenGL;
import org.atriasoft.gale.render.PixelRect;

/**
 * What ewol still gives to the deprecated facade of gale, for the widgets that draw through it and say so ({@link DrawsThroughFacade}):
 * the 3D views of ege ({@code Ege3DSceneWidget}, and so the editors' {@code ApplScene} and {@code EgeScene}). The {@code LabView} of
 * ege's lab kit does not implement it: it draws through the render API alone and is given nothing. Since lot R4.2h dementia is not
 * one of them either: its views take their rectangle, their clip and their target from {@link UiFrame}. UNTIL LOT R4.6: the editors
 * move to the render API, and this class goes with them (the facade of gale goes with R4.6).
 * <p>
 * Since lot R4.2f ewol's own widgets draw through the render API alone and write nothing into the facade: the viewport, the matrices
 * and the flags that a widget used to find there are the scope of {@link UiFrame}. The code of those other modules was written for the
 * facade and still reads what ewol left in it: the editors
 * draw their markers and their coloured objects through the facade with the blend that {@code Window} left on at the start of each
 * frame and after each widget. Each widget that implements {@link DrawsThroughFacade} is given that state when it starts to draw: the
 * viewport and the two matrices of its scope, the blend on with the factors of {@code SRC_ALPHA, ONE_MINUS_SRC_ALPHA}, no depth test.
 * The matrix stack and the other flags need nothing: gale resets both at the start of each frame ({@code OpenGL.lock()}).
 * <p>
 * Nothing is written for any other widget: a frame of such widgets leaves the facade as it is, and the render API has nothing to hand
 * back to it. The choice is the widget's, by the marker, not a guess from the package of its {@code onDraw}.
 */
final class FacadeHandOff {
	private FacadeHandOff() {}

	/**
	 * Whether the drawing of a widget may use the facade: it says so with {@link DrawsThroughFacade}.
	 * @param widget the widget
	 * @return true for a widget that draws through the facade
	 */
	static boolean wanted(final Widget widget) {
		return widget instanceof DrawsThroughFacade;
	}

	/**
	 * Give the facade the scope of the widget about to draw, when it may draw through it: where the facade runs, a frame is current and
	 * the widget is a {@link DrawsThroughFacade}.
	 * @param widget the widget, its scope just set on the current frame
	 */
	static void give(final Widget widget) {
		if (!FacadeMode.isUsable() || !FacadeHandOff.wanted(widget)) {
			return;
		}
		final UiFrame ui = UiFrame.current();
		if (ui == null) {
			return;
		}
		final PixelRect viewport = ui.viewport();
		if (viewport != null) {
			OpenGL.setViewPort(new Vector2i(viewport.x(), viewport.y()), new Vector2i(viewport.width(), viewport.height()));
		}
		OpenGL.setMatrix(ui.projection());
		OpenGL.setCameraMatrix(ui.camera());
		OpenGL.enable(OpenGL.Flag.flag_blend);
		OpenGL.blendFuncAuto();
		OpenGL.disable(OpenGL.Flag.flag_depthTest);
	}
}
