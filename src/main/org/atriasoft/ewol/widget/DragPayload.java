/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * What a drag carries: a kind, a value and a text. The kind is a word like a MIME type ({@code "text"},
 * {@code "files"}, {@code "app/card"}): a {@link DropTarget} takes the kinds it names. The value is the object itself
 * (an item of a list, a node of a tree, the files dropped from the file manager); the text says it in words, for the
 * ghost that follows the pointer and for a target that takes text only.
 * <pre>{@code
 * DragSource.of(card, DragPayload.of("app/card", card.getData(), card.getTitle()));
 * DropTarget.of(column, "app/card").onDrop(drop -> moveCard(drop.payload().value(Card.class)));
 * }</pre>
 * @param kind what it is, as a target names it (not empty)
 * @param value the object carried (may be null)
 * @param text the same in words (never null: empty when it has none)
 */
public record DragPayload(
		String kind,
		Object value,
		String text) {
	/** The kind of a plain text: from a {@link #text(String)} payload, or dragged from another program. */
	public static final String TEXT = "text";
	/** The kind of files ({@code List<Path>}): dragged from the file manager. */
	public static final String FILES = "files";

	/**
	 * @param kind what it is (not empty)
	 * @param value the object carried
	 * @param text the same in words (null: empty)
	 * @throws IllegalArgumentException for a null or empty kind
	 */
	public DragPayload {
		if (kind == null || kind.isEmpty()) {
			throw new IllegalArgumentException("DragPayload: give a kind (\"text\", \"files\", \"app/card\"...)");
		}
		text = text == null ? "" : text;
	}

	/**
	 * A payload of a kind of the application.
	 * @param kind what it is ({@code "app/card"})
	 * @param value the object carried
	 * @param text the same in words: the label of the ghost, and what a target of text takes
	 * @return the payload
	 */
	public static DragPayload of(final String kind, final Object value, final String text) {
		return new DragPayload(kind, value, text);
	}

	/**
	 * A plain text (kind {@link #TEXT}, the value is the text).
	 * @param text the text
	 * @return the payload
	 */
	public static DragPayload text(final String text) {
		return new DragPayload(TEXT, text, text);
	}

	/**
	 * Files (kind {@link #FILES}, the value is the list of paths, the text their names one per line).
	 * @param files the files
	 * @return the payload
	 */
	public static DragPayload files(final List<Path> files) {
		final List<Path> copy = List.copyOf(Objects.requireNonNull(files, "files"));
		final StringBuilder names = new StringBuilder();
		for (final Path file : copy) {
			if (names.length() > 0) {
				names.append('\n');
			}
			final Path name = file.getFileName();
			names.append(name == null ? file.toString() : name.toString());
		}
		return new DragPayload(FILES, copy, names.toString());
	}

	/**
	 * @param kind a kind
	 * @return true when the payload is of this kind
	 */
	public boolean is(final String kind) {
		return this.kind.equals(kind);
	}

	/**
	 * The value, as the type the target expects.
	 * @param type its class
	 * @param <V> its type
	 * @return the value, null when it is not of this type
	 */
	public <V> V value(final Class<V> type) {
		return type.isInstance(this.value) ? type.cast(this.value) : null;
	}

	/**
	 * The files of a payload of the kind {@link #FILES}.
	 * @return the files, empty for another kind
	 */
	@SuppressWarnings("unchecked")
	public List<Path> files() {
		if (!FILES.equals(this.kind) || !(this.value instanceof List<?>)) {
			return List.of();
		}
		return (List<Path>) this.value;
	}
}
