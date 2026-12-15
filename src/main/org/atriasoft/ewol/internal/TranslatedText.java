/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.internal;

import org.atriasoft.etranslate.ETranslate;

/**
 * Internal, not an API: the one place where a widget translates a text it was given. The {@code _T{key}} markers of
 * the text are translated in the language of the moment, and again when the translations change (a new language,
 * {@code ETranslate.getRevision()}): a widget that asks {@link #get()} when it measures or draws follows the language
 * by itself. A text without a marker is shown as it is.
 */
public final class TranslatedText {
	private static final String MARKER = "_T{";
	private String source = "";
	private String shown = "";
	private boolean enabled = true;
	/** The revision of the translations {@link #shown} was translated with, -1 when it is no translation. */
	private int revision = -1;

	/**
	 * Translate a text once, in the language of the moment (a widget that draws it at each frame follows the language
	 * that way).
	 * @param text the text, with {@code _T{key}} markers or not (null gives null)
	 * @return the text with its markers translated
	 */
	public static String of(final String text) {
		if (text == null || !text.contains(MARKER)) {
			return text;
		}
		return ETranslate.get(text);
	}

	/** A text that is empty. */
	public TranslatedText() {}

	/**
	 * @param source the text, with {@code _T{key}} markers or not (null: empty)
	 */
	public TranslatedText(final String source) {
		set(source);
	}

	/**
	 * Give another text: it is translated at once.
	 * @param text the text, with {@code _T{key}} markers or not (null: empty)
	 */
	public void set(final String text) {
		this.source = text == null ? "" : text;
		translate();
	}

	/** @return the text as it was given, its markers not translated */
	public String source() {
		return this.source;
	}

	/** @return whether the markers are translated (true unless {@link #setEnabled(boolean)} turned it off) */
	public boolean isEnabled() {
		return this.enabled;
	}

	/**
	 * Translate the markers, or show them as they are.
	 * @param enabled true to translate
	 */
	public void setEnabled(final boolean enabled) {
		if (this.enabled == enabled) {
			return;
		}
		this.enabled = enabled;
		translate();
	}

	/** @return the text shown, translated again first when the translations changed since */
	public String get() {
		refresh();
		return this.shown;
	}

	/** @return the text shown as it was last translated, without looking at the translations (a dump, a draw cache) */
	public String current() {
		return this.shown;
	}

	/**
	 * Translate the text again when the translations changed since it was.
	 * @return whether the text shown changed (a widget asks for a layout: its width changes)
	 */
	public boolean refresh() {
		if (!this.enabled || !this.source.contains(MARKER)) {
			return false;
		}
		final int now = ETranslate.getRevision();
		if (now == this.revision) {
			return false;
		}
		final String translated = ETranslate.get(this.source);
		this.revision = now;
		if (translated.equals(this.shown)) {
			return false;
		}
		this.shown = translated;
		return true;
	}

	private void translate() {
		final boolean marked = this.enabled && this.source.contains(MARKER);
		// the revision before the text: a language changed in between leaves an older revision, translated again later
		this.revision = marked ? ETranslate.getRevision() : -1;
		this.shown = marked ? ETranslate.get(this.source) : this.source;
	}
}
