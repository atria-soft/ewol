/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
/**
 * Internal to ewol, NOT an API: what ewol's own packages share and must therefore be public in Java (the bridge to
 * the protected methods of a widget, {@link org.atriasoft.ewol.internal.WidgetInternals}; the UI loop; the JSON
 * helper; the listeners held by an owner). An application or a widget author never uses this package: anything in it
 * may change or disappear in any version, without notice nor migration. A widget author uses the protected methods of
 * {@link org.atriasoft.ewol.widget.Widget} and its static helpers instead.
 */
package org.atriasoft.ewol.internal;
