package org.atriasoft.ewol.widget;

import java.util.List;

/**
 * A text a {@link TagsInput} did not take as a tag: what the user typed (or pasted), why, and the sentence the field
 * shows as the tooltip of the text.
 *
 * <p>A paste with several parts refused makes one refusal: its {@code text}, {@code reason} and {@code message} are the
 * first part's, and {@code texts} holds every part refused, in the order pasted.</p>
 *
 * @param text the text refused, as the field would have added it (normalised): the first one of a paste
 * @param reason why it was refused (the first part's for a paste)
 * @param message the sentence shown to the user: a translated text for the first three reasons, the one of the
 *        validator for {@link Reason#INVALID}
 * @param texts every text refused (normalised), the first one is {@code text}; one text for a text typed
 */
public record TagRefusal(String text, Reason reason, String message, List<String> texts) {

	/**
	 * A refusal of one text.
	 * @param text the text refused
	 * @param reason why
	 * @param message the sentence shown to the user
	 */
	public TagRefusal(final String text, final Reason reason, final String message) {
		this(text, reason, message, List.of(text));
	}

	/** Keep the texts as a list nobody changes. */
	public TagRefusal {
		texts = texts == null ? List.of(text) : List.copyOf(texts);
	}

	/** Why a text is not taken as a tag. */
	public enum Reason {
		/** A tag of the same text is already there (the case counts only with {@link TagsInput#setCaseSensitive(boolean)}). */
		DUPLICATE,
		/** The field holds the maximum of tags ({@link TagsInput#setMaxTags(int)}). */
		MAX_REACHED,
		/** The text is not one of the suggestions of a field that takes only those ({@link TagsInput#setOnlySuggested(boolean)}). */
		NOT_SUGGESTED,
		/** The validator ({@link TagsInput#setValidator}) gave a reason. */
		INVALID
	}
}
