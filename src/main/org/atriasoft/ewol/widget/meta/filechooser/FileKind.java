/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.atriasoft.etranslate.ETranslate;

/**
 * What a file is, told by its extension: it chooses the icon of a row and the
 * words of the preview.
 */
public enum FileKind {
	FOLDER("folder", "folder"),
	IMAGE("file-image", "image"),
	TEXT("file-text", "text"),
	CODE("file-code", "source"),
	DOCUMENT("file-document", "document"),
	ARCHIVE("file-archive", "archive"),
	AUDIO("file-audio", "audio"),
	VIDEO("file-video", "video"),
	FILE("file", "file");

	private static final Map<String, FileKind> BY_EXTENSION = new HashMap<>();

	static {
		register(IMAGE, "png", "jpg", "jpeg", "gif", "bmp", "svg", "webp", "tga", "tif", "tiff", "ico", "dds", "hdr",
				"exr", "psd", "xcf");
		register(TEXT, "txt", "md", "markdown", "rst", "log", "csv", "tsv", "ini", "cfg", "conf", "properties", "tex");
		register(CODE, "java", "kt", "kts", "c", "h", "cpp", "hpp", "cc", "cs", "py", "js", "ts", "jsx", "tsx", "go",
				"rs", "rb", "php", "sh", "bash", "zsh", "lua", "glsl", "vert", "frag", "hlsl", "sql", "html", "css",
				"scss", "json", "xml", "yaml", "yml", "toml", "gradle", "cmake", "swift", "scala");
		register(DOCUMENT, "pdf", "doc", "docx", "odt", "rtf", "xls", "xlsx", "ods", "ppt", "pptx", "odp", "epub");
		register(ARCHIVE, "zip", "tar", "gz", "tgz", "bz2", "xz", "7z", "rar", "zst", "jar", "war", "deb", "rpm", "iso",
				"dmg");
		register(AUDIO, "mp3", "ogg", "wav", "flac", "aac", "m4a", "opus", "mid", "midi");
		register(VIDEO, "mp4", "mkv", "avi", "mov", "webm", "wmv", "m4v", "mpg", "mpeg");
	}

	private static void register(final FileKind kind, final String... extensions) {
		for (final String extension : extensions) {
			BY_EXTENSION.put(extension, kind);
		}
	}

	/**
	 * The kind of an entry.
	 * @param name the name of the file
	 * @param directory whether it is a folder
	 * @return its kind, {@link #FILE} for an extension nobody knows
	 */
	public static FileKind of(final String name, final boolean directory) {
		if (directory) {
			return FOLDER;
		}
		return BY_EXTENSION.getOrDefault(extension(name), FILE);
	}

	/**
	 * The extension of a name, in lower case and without its dot: "" when it has none (a
	 * hidden file such as ".profile" has none, "a.tar.gz" has "gz").
	 * @param name the name of the file
	 * @return the extension
	 */
	public static String extension(final String name) {
		final int dot = name.lastIndexOf('.');
		if (dot <= 0 || dot == name.length() - 1) {
			return "";
		}
		return name.substring(dot + 1).toLowerCase(Locale.ROOT);
	}

	private final String icon;
	private final String word;

	FileKind(final String icon, final String word) {
		this.icon = icon;
		this.word = word;
	}

	/**
	 * @return the name of its icon in theme/icon/
	 */
	public String icon() {
		return this.icon;
	}

	/**
	 * The words that tell what a file is, in the language of the user: "Folder", "PNG image", "ZIP archive",
	 * "File" (French: "Dossier", "Image PNG", "Archive ZIP", "Fichier").
	 * @param name the name of the file
	 * @return the description
	 */
	public String describe(final String name) {
		final String key = "ewol.filekind." + this.word;
		if (this == FOLDER) {
			return ETranslate.tr(key);
		}
		final String extension = extension(name);
		if (extension.isEmpty()) {
			return ETranslate.tr(key);
		}
		return ETranslate.tr(key + ".ext", extension.toUpperCase(Locale.ROOT));
	}
}
