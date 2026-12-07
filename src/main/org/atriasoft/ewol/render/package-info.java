/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
/**
 * Internal to ewol, NOT an API: how ewol draws a frame through the render API of gale. {@link org.atriasoft.ewol.render.UiFrame} is
 * the window pass in segments and the scope (viewport, scissor, matrices) of the widget being drawn, and, until the compositings
 * are ported (lot R4.2), the bridge that copies that scope into the deprecated facade of gale.
 */
package org.atriasoft.ewol.render;
