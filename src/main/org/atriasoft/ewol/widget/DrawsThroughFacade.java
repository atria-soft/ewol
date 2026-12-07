/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/**
 * Marks a widget that draws, in its {@code onDraw}, through the deprecated facade of gale ({@code OpenGL.}): the 3D views of ege, of
 * dementia and of the map editors, whose code was written for the facade. ewol gives such a widget, when it starts to draw, what the
 * facade used to hold for the widget being drawn: its viewport and its two matrices, the blend on, no depth test (see
 * {@code FacadeHandOff}). A widget that does not implement it gets nothing and is drawn through the render API alone.
 * <p>
 * UNTIL LOT R4.6: the facade of gale and this marker go with it. Do not use it in new code: draw through {@code UiFrame}.
 * @deprecated goes with the facade (lot R4.6)
 */
@Deprecated
public interface DrawsThroughFacade {
}
