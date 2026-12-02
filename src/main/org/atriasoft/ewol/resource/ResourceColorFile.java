package org.atriasoft.ewol.resource;

/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;

import org.atriasoft.ewol.internal.JsonHelper;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.resource.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class ListElement {
	public Color color;
	public String name;
	
	public ListElement(final String name, final Color color) {
		this.name = name;
		this.color = color;
	}
	
}

/**
 * ColorFile is a Resource designed to be specific with the theme (for
 *        example black, or white or orange ...)
 *
 * The files of the ewol theme ({@code THEME:///color/<Name>.json?lib=ewol}) are
 * not files any more: their colors come from the style {@code <Name>} of the
 * current theme (same color names), and follow a theme switch. Any other Uri
 * is read as a JSON color file.
 */
public class ResourceColorFile extends Resource {
	private static final Logger LOGGER = LoggerFactory.getLogger(ResourceColorFile.class);

	/**
	 * Get the color file of {@code uri}, shared: the living one is kept (count of
	 * references + 1), otherwise it is loaded. Call {@link #release()} once when
	 * it is not used any more.
	 * @param uri File of the colors.
	 * @return the color file.
	 * @throws IllegalStateException if a resource of another type has this name.
	 */
	public static ResourceColorFile create(final Uri uri) {
		LOGGER.trace("KEEP: ColorFile: {}", uri);
		final ResourceColorFile existing = keepExisting(uri.toString(), ResourceColorFile.class);
		if (existing != null) {
			return existing;
		}
		LOGGER.debug("CREATE: ColorFile: {}", uri);
		return new ResourceColorFile(uri);
	}
	
	/**
	 * The theme style a color file of the ewol theme maps to.
	 * @param uri the color file
	 * @return the style name, null for a plain color file
	 */
	public static String themeStyleOf(final Uri uri) {
		if (!"THEME".equals(uri.getGroup()) || !"ewol".equals(uri.getProperty("lib")) || uri.getPath() == null) {
			return null;
		}
		final String path = uri.getPath().startsWith("/") ? uri.getPath().substring(1) : uri.getPath();
		if (!path.startsWith("color/") || !path.endsWith(".json") || path.indexOf('/', "color/".length()) >= 0) {
			return null;
		}
		return path.substring("color/".length(), path.length() - ".json".length());
	}

	private Color errorColor = Color.ORANGE;
	/** The theme style the colors come from, null for a JSON color file. */
	private final String themeStyle;
	/** The theme generation the colors were read from (theme files only). */
	private volatile long themeGeneration = -1;
	
	private final List<ListElement> list = new ArrayList<>(); // !< List of all color in the file
	
	/**
	 * Constructor of the color property file
	 * @param uri Name of the file needed
	 */
	public ResourceColorFile(final Uri uri) {
		super(uri);
		LOGGER.debug("CF : load \"" + uri + "\"");
		this.themeStyle = themeStyleOf(uri);
		reload();
		// LOGGER.debug("List of all color : " + this.list.keySet());
	}
	
	@Override
	public void cleanUp() {
		
	}
	
	/**
	 * Get the associated color of the ID.
	 * @param id Id of the color.
	 * @return The requested color.
	 */
	public Color get(final int id) {
		if (id < 0) {
			return this.errorColor;
		}
		if (this.themeStyle != null && this.themeGeneration != ThemeManager.generation()) {
			readTheme();
		}
		return this.list.get(id).color;
	}

	/** Read the colors of a theme color file from the current theme. */
	private synchronized void readTheme() {
		final long generation = ThemeManager.generation();
		final Style style = ThemeManager.style(this.themeStyle);
		for (final ListElement element : this.list) {
			element.color = style.color(element.name, StyleState.NORMAL, this.errorColor);
		}
		this.themeGeneration = generation;
	}
	
	/**
	 * Get All color name
	 * @return list of all color existing
	 */
	List<String> getColors() {
		final List<String> out = new ArrayList<>(this.list.size());
		for (int iii = 0; iii < this.list.size(); iii++) {
			out.add(this.list.get(iii).name);
		}
		return out;
	}
	
	public synchronized void put(final String name, final Color color) {
		for (final ListElement element : this.list) {
			final ListElement elem = element;
			if (elem.name.contentEquals(name)) {
				elem.color = color;
				return;
			}
		}
		this.list.add(new ListElement(name, color));
	}
	
	@Override
	public synchronized void reload() {
		// remove all previous set of value :
		for (final ListElement element : this.list) {
			element.color = this.errorColor;
		}
		if (this.themeStyle != null) {
			// read from the theme at the next get()
			this.themeGeneration = -1;
			return;
		}
		// open and read all json elements:
		try {
			final JsonNode out = JsonHelper.parse(Uri.valueOf(this.name));

			final JsonNode baseArray = out.get("color");
			if (baseArray == null || !baseArray.isArray()) {
				LOGGER.error("Can not get basic array : 'color' in file: {}", this.name);
				return;
			}
			boolean findError = false;
			for (final JsonNode it : baseArray) {
				if (!it.isObject()) {
					LOGGER.error(" can not get object in 'color' : {}", it);
					findError = true;
					continue;
				}
				final String name = it.get("name").asText();
				final String color = it.get("color").asText();
				LOGGER.debug("find new color : '{}' color='{}'", name, color);
				if (name.length() == 0) {
					LOGGER.error("Drop an empty name");
					findError = true;
					continue;
				}
				if (color.length() == 0) {
					put(name, this.errorColor);
				}
				put(name, Color.valueOf(color));
			}
			if (findError) {
				LOGGER.error("pb in parsing file: {}", this.name);
			}
		} catch (final Exception e) {
			LOGGER.error("catch exception in parsing config file: {}", e.getMessage());
			e.printStackTrace();
		}
	}
	
	/**
	 * Request the presence of a specific color.
	 * @param paramName Name of the color.
	 * @return A unique ID of the color (or -1 if an error occured).
	 */
	public synchronized int request(final String paramName) {
		for (int iii = 0; iii < this.list.size(); iii++) {
			final ListElement elem = this.list.get(iii);
			if (elem.name.contentEquals(paramName)) {
				return iii;
			}
		}
		this.list.add(new ListElement(paramName, this.errorColor));
		// a theme file reads the new color from the theme at the next get()
		this.themeGeneration = -1;
		return this.list.size() - 1;
	}
	
	/**
	 * Set the error color.
	 * @param errorColor Color that might be set when not finding a color
	 */
	public void setErrorColor(final Color errorColor) {
		this.errorColor = errorColor;
	}
	
}
