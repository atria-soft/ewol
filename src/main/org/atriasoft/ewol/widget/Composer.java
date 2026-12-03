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
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Gravity;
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
	public Vector2b canExpand() {
		
		if (this.subWidget != null) {
			return this.subWidget.canExpand();
		}
		return super.canExpand();
	}
	
	@Override
	public Vector2b canExpandIfFree() {
		
		if (this.subWidget != null) {
			return this.subWidget.canExpandIfFree();
		}
		return super.canExpandIfFree();
	}
	
	@Override
	public Vector2b canFill() {
		
		if (this.subWidget != null) {
			return this.subWidget.canFill();
		}
		return super.canFill();
	}
	
	@Override
	void changeZoom(final float range) {
		if (this.subWidget != null) {
			this.subWidget.changeZoom(range);
			return;
		}
		super.changeZoom(range);
	}
	
	@Override
	public void checkMaxSize() {
		if (this.subWidget != null) {
			this.subWidget.checkMaxSize();
			return;
		}
		super.checkMaxSize();
	}
	
	@Override
	public void checkMinSize() {
		
		if (this.subWidget != null) {
			this.subWidget.checkMinSize();
			return;
		}
		super.checkMinSize();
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
	public Vector2b getExpand() {
		
		if (this.subWidget != null) {
			return this.subWidget.getExpand();
		}
		return super.getExpand();
	}
	
	@Override
	public Vector2b getExpandIfFree() {
		
		if (this.subWidget != null) {
			return this.subWidget.getExpandIfFree();
		}
		return super.getExpandIfFree();
	}
	
	@Override
	public Vector2b getFill() {
		
		if (this.subWidget != null) {
			return this.subWidget.getFill();
		}
		return super.getFill();
	}
	
	@Override
	public Gravity getGravity() {
		
		if (this.subWidget != null) {
			return this.subWidget.getGravity();
		}
		return super.getGravity();
	}
	
	@Override
	public boolean isVisible() {
		
		if (this.subWidget != null) {
			return this.subWidget.isVisible();
		}
		return super.isVisible();
	}
	
	@Override
	public Dimension2f getMaxSize() {
		
		if (this.subWidget != null) {
			return this.subWidget.getMaxSize();
		}
		return super.getMaxSize();
	}
	
	@Override
	public Dimension2f getMinSize() {
		
		if (this.subWidget != null) {
			return this.subWidget.getMinSize();
		}
		return super.getMinSize();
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
	public void setNoMaxSize() {
		if (this.subWidget != null) {
			this.subWidget.setNoMaxSize();
			return;
		}
		super.setNoMaxSize();
	}
	
	@Override
	public void setNoMinSize() {
		if (this.subWidget != null) {
			this.subWidget.setNoMinSize();
			return;
		}
		super.setNoMinSize();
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
	public void setExpand(final Vector2b value) {
		if (this.subWidget != null) {
			this.subWidget.setExpand(value);
			return;
		}
		super.setExpand(value);
	}
	
	@Override
	public void setExpandIfFree(final Vector2b value) {
		if (this.subWidget != null) {
			this.subWidget.setExpandIfFree(value);
			return;
		}
		super.setExpandIfFree(value);
	}
	
	@Override
	public void setFill(final Vector2b value) {
		if (this.subWidget != null) {
			this.subWidget.setFill(value);
			return;
		}
		super.setFill(value);
	}
	
	@Override
	public void setGravity(final Gravity gravity) {
		if (this.subWidget != null) {
			this.subWidget.setGravity(gravity);
			return;
		}
		super.setGravity(gravity);
	}
	
	@Override
	public void setVisible(final boolean value) {
		if (this.subWidget != null) {
			this.subWidget.setVisible(value);
			return;
		}
		super.setVisible(value);
	}
	
	@Override
	public void setMaxSize(final Dimension2f value) {
		if (this.subWidget != null) {
			this.subWidget.setMaxSize(value);
			return;
		}
		super.setMaxSize(value);
	}
	
	@Override
	public void setMinSize(final Dimension2f value) {
		if (this.subWidget != null) {
			this.subWidget.setMinSize(value);
			return;
		}
		super.setMinSize(value);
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
	public Composer expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public Composer expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public Composer expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public Composer fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public Composer fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public Composer fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public Composer expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public Composer expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public Composer expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public Composer gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public Composer visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Composer minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public Composer minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public Composer minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public Composer minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public Composer maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public Composer maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public Composer maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public Composer maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
