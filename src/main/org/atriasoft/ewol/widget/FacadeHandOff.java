/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.lang.reflect.Method;

import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.backend3d.OpenGL;
import org.atriasoft.gale.render.PixelRect;

/**
 * What ewol still gives to the deprecated facade of gale, for the widgets that draw through it: the 3D views of ege
 * ({@code Ege3DSceneWidget}, {@code LabView}), of dementia ({@code GameSceneWidget}, its labs) and of the editors (eMapFactory,
 * eMapFactoryZeroK). UNTIL LOTS R4.2g, R4.2h AND R4.6: ege and dementia then take their rectangle and their camera from
 * {@link UiFrame} and the editors move to the render API, and this class goes with them (the facade of gale goes with R4.6).
 * <p>
 * Since lot R4.2f ewol's own widgets draw through the render API alone and write nothing into the facade: the viewport, the matrices
 * and the flags that a widget used to find there are the scope of {@link UiFrame}. The code of those other modules was written for the
 * facade and still reads what ewol left in it: dementia reads the viewport ({@code GameSceneWidget.ewolViewport}, where the fog lands
 * when the scene is drawn off screen) and the camera of the widget (it gives it back after its own {@code OpenGL.pop()}); the editors
 * draw their markers and their coloured objects through the facade with the blend that {@code Window} left on at the start of each
 * frame and after each widget. Each widget whose own {@code onDraw} lies outside ewol (see {@link #wanted}) is given that state when it
 * starts to draw: the viewport and the two matrices of its scope, the blend on with the factors of {@code SRC_ALPHA,
 * ONE_MINUS_SRC_ALPHA}, no depth test. The matrix stack and the other flags need nothing: gale resets both at the start of each frame
 * ({@code OpenGL.lock()}).
 * <p>
 * Nothing is written for a widget of ewol (or of ewolmaterialdesign): a frame of such widgets leaves the facade as it is, and the
 * render API has nothing to hand back to it.
 */
final class FacadeHandOff {
	private static final String EWOL_PACKAGE = "org.atriasoft.ewol.";
	private static final String MATERIAL_PACKAGE = "org.atriasoft.ewolmaterialdesign.";

	/** Whether the {@code onDraw} of a class lies outside ewol's own packages, once for each class. */
	private static final ClassValue<Boolean> OUTSIDE = new ClassValue<>() {
		@Override
		protected Boolean computeValue(final Class<?> type) {
			return FacadeHandOff.drawnOutside(type);
		}
	};

	private FacadeHandOff() {}

	/**
	 * Whether the drawing of a widget may use the facade: the first {@code onDraw} of its class, looking up the hierarchy, is not
	 * written in ewol or in ewolmaterialdesign.
	 * @param widget the widget
	 * @return true when its {@code onDraw} is the code of an application, of ege or of dementia
	 */
	static boolean wanted(final Widget widget) {
		return FacadeHandOff.OUTSIDE.get(widget.getClass());
	}

	private static boolean drawnOutside(final Class<?> type) {
		for (Class<?> up = type; up != null && up != Object.class; up = up.getSuperclass()) {
			final Method found = FacadeHandOff.declared(up);
			if (found != null) {
				final String name = up.getName();
				return !name.startsWith(FacadeHandOff.EWOL_PACKAGE) && !name.startsWith(FacadeHandOff.MATERIAL_PACKAGE);
			}
		}
		return false;
	}

	private static Method declared(final Class<?> type) {
		try {
			return type.getDeclaredMethod("onDraw");
		} catch (final NoSuchMethodException ex) {
			return null;
		}
	}

	/**
	 * Give the facade the scope of the widget about to draw, when it may draw through it: where the facade runs, a frame is current and
	 * the widget's {@code onDraw} is not ewol's.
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
