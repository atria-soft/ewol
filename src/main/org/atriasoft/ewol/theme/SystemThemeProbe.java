/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

/**
 * What tells whether the system wants a dark look: the probe of {@link ThemeManager#followSystem(Theme, Theme)}.
 * The default one is {@link SystemThemeReader#system()}; a test or an application with its own source (a setting of
 * its own) gives another with {@link ThemeManager#setSystemProbe(SystemThemeProbe)}.
 *
 * <p>It is called from a thread of its own (never the UI thread), every few seconds, and may take a few milliseconds
 * (a subprocess): it must not touch a widget. It never throws for a missing source: it answers {@code false}.</p>
 */
@FunctionalInterface
public interface SystemThemeProbe {
	/**
	 * @return true when the system prefers a dark look, false for a light look, or when it can not tell
	 */
	boolean isDark();
}
