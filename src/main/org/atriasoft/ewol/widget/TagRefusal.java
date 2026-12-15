package org.atriasoft.ewol.widget;

/**
 * A text a {@link TagsInput} did not take as a tag: what the user typed (or pasted), why, and the sentence the field
 * shows as the tooltip of the text.
 *
 * @param text the text refused, as the field would have added it (normalised)
 * @param reason why it was refused
 * @param message the sentence shown to the user: a translated text for the first three reasons, the one of the
 *        validator for {@link Reason#INVALID}
 */
public record TagRefusal(String text, Reason reason, String message) {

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
