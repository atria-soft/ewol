package org.atriasoft.ewol.widget;

/**
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.internal.EwolJacksonModule;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.gale.context.ClipboardList;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * the composer widget is a widget that create a link on a string.file to parse the data and generate some widget tree
 */
public class Composer extends SingleContainer {
	private static final Logger LOGGER = LoggerFactory.getLogger(Composer.class);

	private static final XmlMapper XML_MAPPER = XmlMapper.builder()
			.addModule(new EwolJacksonModule())
			.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
			.build();

	public static Widget composerGenerateFile(final Uri data) {
		return composerGenerateFile(data, 0);
	}
	
	public static Widget composerGenerateFile(final Uri uri, final long id) {
		final byte[] elemData = Uri.getAllData(uri);
		if (elemData == null) {
			LOGGER.error("Can not read the Stream : {}", uri);
			return null;
		}
		final String dataToParse = new String(elemData);
		final Widget tmp = composerGenerateString(dataToParse, id);
		if (tmp == null) {
			LOGGER.error("Fail to Load data: {}", uri);
		}
		return tmp;
	}
	
	public static Widget composerGenerateString(final String data) {
		return composerGenerateString(data, 0);
	}
	
	public static Widget composerGenerateString(String data, final long id) {
		// Strip the <Composer> wrapper if present — it's just a container convention.
		// The actual widget is the root element inside.
		if (data.stripLeading().startsWith("<Composer>")) {
			data = data.stripLeading().substring("<Composer>".length());
			final String stripped = data.stripTrailing();
			if (stripped.endsWith("</Composer>")) {
				data = stripped.substring(0, stripped.length() - "</Composer>".length());
			}
			data = data.strip();
		}
		data = data.replace("{ID}", Long.toString(id));
		try {
			return XML_MAPPER.readValue(data, Widget.class);
		} catch (final Exception ex) {
			LOGGER.error("Fail to load Data !!! {}", ex.toString());
			ex.printStackTrace();
		}
		return null;
	}
	
	protected boolean propertyRemoveIfUnderRemove;

	protected Uri propertySubFile;
	
	/**
	 * Constructor
	 */
	public Composer() {
		// nothing to do...
		
	}
	
	@Override
	public void calculateMinMaxSize() {
		if (this.subWidget != null) {
			this.subWidget.calculateMinMaxSize();
			return;
		}
		super.calculateMinMaxSize();
	}
	
	@Override
	public void calculateSize() {
		
		if (this.subWidget != null) {
			this.subWidget.calculateSize();
			return;
		}
		super.calculateSize();
	}

	@Override
	void changeZoom(final float range) {
		if (this.subWidget != null) {
			this.subWidget.changeZoom(range);
			return;
		}
		super.changeZoom(range);
	}

	// The layout properties are the generated widget's: the composer is only its frame.

	@Override
	public float getGrow() {
		if (this.subWidget != null) {
			return this.subWidget.getGrow();
		}
		return super.getGrow();
	}

	@Override
	public void setGrow(final float value) {
		if (this.subWidget != null) {
			this.subWidget.setGrow(value);
			return;
		}
		super.setGrow(value);
	}

	@Override
	public boolean isStretch() {
		if (this.subWidget != null) {
			return this.subWidget.isStretch();
		}
		return super.isStretch();
	}

	@Override
	public void setStretch(final boolean value) {
		if (this.subWidget != null) {
			this.subWidget.setStretch(value);
			return;
		}
		super.setStretch(value);
	}

	@Override
	public Alignment getAlign() {
		if (this.subWidget != null) {
			return this.subWidget.getAlign();
		}
		return super.getAlign();
	}

	@Override
	public void setAlign(final Alignment value) {
		if (this.subWidget != null) {
			this.subWidget.setAlign(value);
			return;
		}
		super.setAlign(value);
	}

	@Override
	public float getMinWidth() {
		if (this.subWidget != null) {
			return this.subWidget.getMinWidth();
		}
		return super.getMinWidth();
	}

	@Override
	public void setMinWidth(final float value) {
		if (this.subWidget != null) {
			this.subWidget.setMinWidth(value);
			return;
		}
		super.setMinWidth(value);
	}

	@Override
	public float getMinHeight() {
		if (this.subWidget != null) {
			return this.subWidget.getMinHeight();
		}
		return super.getMinHeight();
	}

	@Override
	public void setMinHeight(final float value) {
		if (this.subWidget != null) {
			this.subWidget.setMinHeight(value);
			return;
		}
		super.setMinHeight(value);
	}

	@Override
	public float getMaxWidth() {
		if (this.subWidget != null) {
			return this.subWidget.getMaxWidth();
		}
		return super.getMaxWidth();
	}

	@Override
	public void setMaxWidth(final float value) {
		if (this.subWidget != null) {
			this.subWidget.setMaxWidth(value);
			return;
		}
		super.setMaxWidth(value);
	}

	@Override
	public float getMaxHeight() {
		if (this.subWidget != null) {
			return this.subWidget.getMaxHeight();
		}
		return super.getMaxHeight();
	}

	@Override
	public void setMaxHeight(final float value) {
		if (this.subWidget != null) {
			this.subWidget.setMaxHeight(value);
			return;
		}
		super.setMaxHeight(value);
	}

	@Override
	public float getWidth() {
		if (this.subWidget != null) {
			return this.subWidget.getWidth();
		}
		return super.getWidth();
	}

	@Override
	public void setWidth(final float value) {
		if (this.subWidget != null) {
			this.subWidget.setWidth(value);
			return;
		}
		super.setWidth(value);
	}

	@Override
	public float getHeight() {
		if (this.subWidget != null) {
			return this.subWidget.getHeight();
		}
		return super.getHeight();
	}

	@Override
	public void setHeight(final float value) {
		if (this.subWidget != null) {
			this.subWidget.setHeight(value);
			return;
		}
		super.setHeight(value);
	}

	@Override
	public float getWidthPercent() {
		if (this.subWidget != null) {
			return this.subWidget.getWidthPercent();
		}
		return super.getWidthPercent();
	}

	@Override
	public void setWidthPercent(final float value) {
		if (this.subWidget != null) {
			this.subWidget.setWidthPercent(value);
			return;
		}
		super.setWidthPercent(value);
	}

	@Override
	public float getHeightPercent() {
		if (this.subWidget != null) {
			return this.subWidget.getHeightPercent();
		}
		return super.getHeightPercent();
	}

	@Override
	public void setHeightPercent(final float value) {
		if (this.subWidget != null) {
			this.subWidget.setHeightPercent(value);
			return;
		}
		super.setHeightPercent(value);
	}

	@Override
	public Vector2f getCalculateMaxSize() {
		
		if (this.subWidget != null) {
			return this.subWidget.getCalculateMaxSize();
		}
		return super.getCalculateMaxSize();
	}
	
	@Override
	public Vector2f getCalculateMinSize() {
		
		if (this.subWidget != null) {
			return this.subWidget.getCalculateMinSize();
		}
		return super.getCalculateMinSize();
	}
	
	@Override
	public Cursor getCursor() {
		
		if (this.subWidget != null) {
			return this.subWidget.getCursor();
		}
		return super.getCursor();
	}
	
	@Override
	public boolean getGrabStatus() {
		
		if (this.subWidget != null) {
			return this.subWidget.getGrabStatus();
		}
		return super.getGrabStatus();
	}
	
	@Override
	public boolean getKeyboardRepeat() {
		
		if (this.subWidget != null) {
			return this.subWidget.getKeyboardRepeat();
		}
		return super.getKeyboardRepeat();
	}
	
	@Override
	public int getMouseLimit() {
		
		if (this.subWidget != null) {
			return this.subWidget.getMouseLimit();
		}
		return super.getMouseLimit();
	}
	
	@Override
	Vector2f getOffset() {
		if (this.subWidget != null) {
			return this.subWidget.getOffset();
		}
		return super.getOffset();
	}
	
	@Override
	public Vector2f getOrigin() {
		if (this.subWidget != null) {
			return this.subWidget.getOrigin();
		}
		return super.getOrigin();
	}
	
	@Override
	public boolean isFocusable() {
		
		if (this.subWidget != null) {
			return this.subWidget.isFocusable();
		}
		return super.isFocusable();
	}

	@Override
	public boolean isVisible() {
		
		if (this.subWidget != null) {
			return this.subWidget.isVisible();
		}
		return super.isVisible();
	}

	@JsonProperty("sub-file")
	@JacksonXmlProperty(isAttribute = true, localName = "sub-file")
	public Uri getSubFile() {
		return this.propertySubFile;
	}
	
	@Override
	public Vector2f getSize() {
		
		if (this.subWidget != null) {
			return this.subWidget.getSize();
		}
		return super.getSize();
	}
	
	@Override
	public EwolObject getSubObjectNamed(final String objectName) {
		if (this.subWidget != null) {
			return this.subWidget.getSubObjectNamed(objectName);
		}
		return super.getSubObjectNamed(objectName);
	}
	
	@Override
	public float getZoom() {
		if (this.subWidget != null) {
			return this.subWidget.getZoom();
		}
		return super.getZoom();
	}
	
	@Override
	public void grabCursor() {
		if (this.subWidget != null) {
			this.subWidget.grabCursor();
			return;
		}
		super.grabCursor();
	}
	
	@Override
	public boolean isFocused() {
		if (this.subWidget != null) {
			return this.subWidget.isFocused();
		}
		return super.isFocused();
	}
	
	@JsonProperty("remove-if-under-remove")
	@JacksonXmlProperty(isAttribute = true, localName = "remove-if-under-remove")
	public boolean isRemoveIfUnderRemove() {
		return this.propertyRemoveIfUnderRemove;
	}
	
	@Override
	public void keepFocus() {
		if (this.subWidget != null) {
			this.subWidget.keepFocus();
			return;
		}
		super.keepFocus();
	}
	
	/**
	 * load a composition with a file
	 * @param _uri Name of the file
	 * @param _id Unique ID that is used in replacing the balise "{ID}" inside the File (do nothing if == 0)
	 * @return true  == > all done OK
	 * @return false  == > some error occured
	 */
	public boolean loadFromFile(final Uri uri) {
		final Widget data = composerGenerateFile(uri, getId());
		// check parse is well done.
		if (data == null) {
			return false;
		}
		// keep the real Data (remove subComposer
		if (data instanceof final Composer tmp) {
			setSubWidget(tmp.getSubWidget());
		} else {
			setSubWidget(data);
		}
		// T O D O: Change this with a throw.a..a
		return true;
	}
	
	/**
	 * load a composition with a file
	 * @param composerXmlString xml to parse directly
	 * @param id Unique ID that is used in replacing the balise "{ID}" inside the String (do nothing if == 0)
	 * @return true  == > all done OK
	 * @return false  == > some error occured
	 */
	public boolean loadFromString(final String composerXmlString) {
		final Widget data = composerGenerateString(composerXmlString, getId());
		// check parse is well done.
		if (data == null) {
			return false;
		}
		// keep the real Data (remove subComposer
		if (data instanceof final Composer tmp) {
			setSubWidget(tmp.getSubWidget());
		} else {
			setSubWidget(data);
		}
		// T O D O: Change this with a throw.a..a
		return true;
	}
	
	@Override
	public void markToRedraw() {
		
		if (this.subWidget != null) {
			this.subWidget.calculateMinMaxSize();
			return;
		}
		super.markToRedraw();
	}
	
	protected void onChangePropertySubFile() {
		LOGGER.debug("Load compositing from external file: {}", this.propertySubFile);
		if (this.propertySubFile.isEmpty()) {
			// remove all elements:
			subWidgetRemove();
			return;
		}
		if (!loadFromFile(this.propertySubFile)) {
			LOGGER.error("Can not load Player GUI from file: {}", this.propertySubFile);
		}
	}
	
	@Override
	public void onChangeSize() {
		if (this.subWidget != null) {
			this.subWidget.onChangeSize();
			return;
		}
		super.onChangeSize();
	}
	
	@Override
	public void onEventClipboard(final ClipboardList clipboardID) {
		if (this.subWidget != null) {
			this.subWidget.onEventClipboard(clipboardID);
			return;
		}
		super.onEventClipboard(clipboardID);
	}
	
	@Override
	public boolean onEventShortCut(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		if (this.subWidget != null) {
			return this.subWidget.onEventShortCut(special, unicodeValue, kbMove, isDown);
		}
		return super.onEventShortCut(special, unicodeValue, kbMove, isDown);
	}
	
	@Override
	public void onRegenerateDisplay() {
		if (this.subWidget != null) {
			this.subWidget.onRegenerateDisplay();
			return;
		}
		super.onRegenerateDisplay();
	}
	
	@Override
	public Vector2f relativePosition(final Vector2f pos) {
		if (this.subWidget != null) {
			return this.subWidget.relativePosition(pos);
		}
		return super.relativePosition(pos);
	}
	
	@Override
	public void requestDestroyFromChild(final EwolObject child) {
		super.requestDestroyFromChild(child);
		if (this.propertyRemoveIfUnderRemove) {
			LOGGER.debug("Child widget remove ==> auto-remove");
			autoDestroy();
		}
	}

	/** The content moved to another parent: the composer is empty, not destroyed (only a destroyed content ends it). */
	@Override
	protected void detachChild(final Widget child) {
		super.requestDestroyFromChild(child);
		markToRedraw();
		requestUpdateSize();
	}

	@Override
	public void requestUpdateSize() {
		if (this.subWidget != null) {
			this.subWidget.requestUpdateSize();
			return;
		}
		super.requestUpdateSize();
	}
	
	@Override
	public boolean rmFocus() {
		if (this.subWidget != null) {
			return this.subWidget.rmFocus();
		}
		return super.rmFocus();
	}
	
	@Override
	public void setCursor(final Cursor newCursor) {
		if (this.subWidget != null) {
			this.subWidget.setCursor(newCursor);
			return;
		}
		super.setCursor(newCursor);
	}
	
	@Override
	public boolean setFocus() {
		if (this.subWidget != null) {
			return this.subWidget.setFocus();
		}
		return super.setFocus();
	}
	
	@Override
	public void setMouseLimit(final int numberState) {
		if (this.subWidget != null) {
			this.subWidget.setMouseLimit(numberState);
			return;
		}
		super.setMouseLimit(numberState);
	}

	@Override
	public void setOffset(final Vector2f newVal) {
		if (this.subWidget != null) {
			this.subWidget.setOffset(newVal);
			return;
		}
		super.setOffset(newVal);
	}
	
	@Override
	public void setOrigin(final Vector2f pos) {
		if (this.subWidget != null) {
			this.subWidget.setOrigin(pos);
			return;
		}
		super.setOrigin(pos);
	}
	
	@Override
	public void setFocusable(final boolean canFocus) {
		if (this.subWidget != null) {
			this.subWidget.setFocusable(canFocus);
			return;
		}
		super.setFocusable(canFocus);
	}

	@Override
	public void setVisible(final boolean value) {
		if (this.subWidget != null) {
			this.subWidget.setVisible(value);
			return;
		}
		super.setVisible(value);
	}

	public void setRemoveIfUnderRemove(final boolean propertyRemoveIfUnderRemove) {
		if (this.propertyRemoveIfUnderRemove == propertyRemoveIfUnderRemove) {
			return;
		}
		this.propertyRemoveIfUnderRemove = propertyRemoveIfUnderRemove;
	}
	
	public void setSubFile(final Uri propertySubFile) {
		if (this.propertySubFile.equals(propertySubFile)) {
			return;
		}
		this.propertySubFile = propertySubFile;
		onChangePropertySubFile();
	}
	
	@Override
	public void setSize(final Vector2f value) {
		if (this.subWidget != null) {
			this.subWidget.setSize(value);
			return;
		}
		super.setSize(value);
	}
	
	@Override
	public void setZoom(final float newVal) {
		if (this.subWidget != null) {
			this.subWidget.setZoom(newVal);
			return;
		}
		super.setZoom(newVal);
	}
	
	@Override
	public void systemDraw(final DrawProperty displayProp) {
		if (this.subWidget != null) {
			this.subWidget.systemDraw(displayProp);
			return;
		}
		super.systemDraw(displayProp);
	}
	
	@Override
	public void unGrabCursor() {
		if (this.subWidget != null) {
			this.subWidget.unGrabCursor();
			return;
		}
		super.unGrabCursor();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Composer.
	 * @return a new Composer
	 */
	public static Composer create() {
		return new Composer();
	}

	/**
	 * Create a new Composer from file.
	 * @param uri the file URI to load
	 * @return the created widget or null on failure
	 */
	public static Widget fromFile(final Uri uri) {
		return composerGenerateFile(uri);
	}

	/**
	 * Create a new Composer from XML string.
	 * @param xml the XML string to parse
	 * @return the created widget or null on failure
	 */
	public static Widget fromString(final String xml) {
		return composerGenerateString(xml);
	}

	/**
	 * Fluent method to load from file.
	 * @param uri the file URI
	 * @return this composer for chaining
	 */
	public Composer file(final Uri uri) {
		loadFromFile(uri);
		return this;
	}

	/**
	 * Fluent method to load from XML string.
	 * @param xml the XML string
	 * @return this composer for chaining
	 */
	public Composer xml(final String xml) {
		loadFromString(xml);
		return this;
	}

	/**
	 * Fluent method to set the content widget.
	 * @param widget the widget to set
	 * @return this composer for chaining
	 */
	public Composer content(final Widget widget) {
		setSubWidget(widget);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from SingleContainer
	@Override
	public Composer child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
	@Override
	public Composer onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Composer onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Composer tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Composer tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Composer shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Composer visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Composer grow() {
		super.grow();
		return this;
	}

	@Override
	public Composer grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Composer stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Composer stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Composer align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Composer minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Composer minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Composer minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Composer maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Composer maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Composer maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Composer width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Composer height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Composer widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Composer heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Composer clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Composer clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Composer focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Composer tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Composer style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Composer disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
