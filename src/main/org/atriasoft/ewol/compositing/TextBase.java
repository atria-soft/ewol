/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.util.Dynamic;
import org.atriasoft.ewol.compositing.tools.TextDecoration;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.resource.font.GlyphProperty;
import org.atriasoft.gale.resource.ResourceProgram;
import org.atriasoft.gale.resource.ResourceVirtualArrayObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class TextBase extends Compositing {
	private static final Logger LOGGER = LoggerFactory.getLogger(TextBase.class);
	// previously this line and the center is perform with this one)
	protected AlignMode alignment = AlignMode.DISABLE; // !< Current Alignment mode (justify/left/right ...)
	protected boolean clippingEnable = false; // !< true if the clipping must be activated
	protected Vector2f clippingPosStart = Vector2f.ZERO; // !< Clipping start position
	protected Vector2f clippingPosStop = Vector2f.ZERO; // !< Clipping stop position
	protected Color color = Color.BLACK; // !< The text foreground color
	protected Color colorBg = Color.NONE; // !< The text background color
	protected Color colorCursor = Color.BLACK; // !< The text cursor color
	protected Color colorSelection = Color.OLIVE; // !< The text Selection color
	protected Color colorSelectionFg = Color.BLACK; // !< The color of the selected text
	// selection)
	protected int cursorPos = -100; // !< Cursor position (default no cursor == > -100)
	protected Color defaultColorBg = Color.NONE; // !< The text background color
	protected Color defaultColorFg = Color.BLACK; // !< The text foreground color
	// this section is reserved for HTML parsing and display:
	public String htmlCurrentLine = ""; // !< current line for HTML display

	public List<TextDecoration> htmlDecoration = new ArrayList<>(); // !< current decoration for the HTML display
	public TextDecoration htmlDecoTmp = new TextDecoration(); // !< current decoration
	protected boolean kerning = true; // !< Kerning enable or disable on the next elements displayed
	protected FontMode mode = FontMode.REGULAR; // !< font display property : Regular/Bold/Italic/BoldItalic
	protected int nbCharDisplayed = 0; // !< prevent some error in calculation size.
	protected boolean needDisplay = true; // !< This just need the display and not the size rendering.
	protected int oGLMatrixProjection = -1; //!< openGL id on the element (Projection matrix)
	protected int oGLMatrixTransformation = -1; //!< openGL id on the element (transformation matrix)
	protected int oGLMatrixView = -1; //!< openGL id on the element (view matrix)
	protected ResourceProgram oGLprogram = null; // !< pointer on the opengl display program
	protected int oGLtexID = -1; // !< openGL id on the element (texture ID)
	protected int oGLtextHeight = -1; // !< openGL Id on the texture height
	protected int oGLtextWidth = -1; // !< openGL Id on the texture width
	protected Vector2f position = Vector2f.ZERO; // !< The current position to draw
	protected Character previousCharcode = '\0'; // !< we remember the previous charcode to perform the kerning. @ref Kerning
	protected int selectionStartPos = -100; // !< start position of the Selection (if == this.cursorPos ==> no
	protected Vector2f sizeDisplayStart = Vector2f.ZERO; // !< The start windows of the display.
	protected Vector2f sizeDisplayStop = Vector2f.ZERO; // !< The end windows of the display.
	protected float startTextPos = 0; // !< start position of the Alignment (when \n the text return at this
	// position)
	protected float stopTextPos = 0; // !< end of the alignment (when a string is too height it cut at the word
	protected ResourceVirtualArrayObject vbo = null;
	protected CompositingDrawing vectorialDraw = new CompositingGC();

	/**
	 * generic constructor
	 */
	public TextBase() {
		this(new Uri("DATA", "text.vert", "ewol"), new Uri("DATA", "text.frag", "ewol"));
	}

	public TextBase(final Uri vertexShader, final Uri fragmentShader) {
		this(vertexShader, fragmentShader, true);
	}

	public TextBase(final Uri vertexShader, final Uri fragmentShader, final boolean loadProgram) {
		if (loadProgram) {
			loadProgram(vertexShader, fragmentShader);
		}
		// Create the VBO:
		this.vbo = own(ResourceVirtualArrayObject.createDynamic());
		// TO facilitate some debugs we add a name of the VBO:
		this.vbo.setName("[VBO] of super.TextBase");
	}

	/**
	 * calculate a theoric charcode size
	 * @param charcode The Unicode value to calculate dimention.
	 * @return The theoric size used.
	 */
	public Vector2f calculateSize(final Character charcode) {
		return calculateSizeChar(charcode);
	}

	/**
	 * calculate a theoric text size
	 * @param text The string to calculate dimention.
	 * @return The theoric size used.
	 */
	public Vector2f calculateSize(final String text) {
		Vector2f outputSize = Vector2f.ZERO;
		for (int iii = 0; iii < text.length(); iii++) {
			final Vector2f tmpp = calculateSize(text.charAt(iii));
			if (outputSize.y() == 0) {
				outputSize = outputSize.withY(tmpp.y());
			}
			outputSize = outputSize.withX(outputSize.x() + tmpp.x());
		}
		return outputSize;
	}

	// ! @previous
	public abstract Vector2f calculateSizeChar(Character charcode);

	/**
	 * calculate a theoric text size
	 * @param text The string to calculate dimention.
	 * @return The theoric size used.
	 */
	public Vector2f calculateSizeDecorated(final String text) {
		if (text.length() == 0) {
			return Vector2f.ZERO;
		}

		final StringBuilder tmpData = new StringBuilder("<html><body>");
		tmpData.append(text);
		tmpData.append("</body></html>");
		return calculateSizeHTML(tmpData.toString());
	}

	/**
	 * calculate a theoric text size
	 * @param text The string to calculate dimention.
	 * @return The theoric size used.
	 */
	public Vector2f calculateSizeHTML(final String text) {
		// remove intermediate result
		reset();
		// LOGGER.debug(" 0 size for=\n" + text);
		// disable display system
		this.needDisplay = false;

		setPos(Vector2f.ZERO);
		// same as print without the end display ...
		printHTML(text);
		//LOGGER.error(" ]]]] position={}", this.position);
		//LOGGER.error(" ]]]] sizeDisplayStart={}", this.sizeDisplayStart);
		//LOGGER.error(" ]]]] sizeDisplayStop={}", this.sizeDisplayStop);

		// get the last elements
		this.sizeDisplayStop = Vector2f.max(this.position, this.sizeDisplayStop);
		this.sizeDisplayStart = Vector2f.min(this.position, this.sizeDisplayStart);

		// LOGGER.debug(" 2 Start pos=" + this.sizeDisplayStart);
		// LOGGER.debug(" 2 Stop pos=" + this.sizeDisplayStop);
		// set back the display system
		this.needDisplay = true;

		return new Vector2f(this.sizeDisplayStop.x() - this.sizeDisplayStart.x(),
				this.sizeDisplayStop.y() - this.sizeDisplayStart.y());
	}

	/**
	 * clear all the registered element in the current element
	 */
	@Override
	public void clear() {
		// call upper class
		super.clear();
		// remove sub draw system
		this.vectorialDraw.clear();
		// reset Buffer:
		this.vbo.clear();
		// reset temporal variables:
		reset();
	}

	/**
	 * disable the alignment system
	 */
	public void disableAlignment() {
		this.alignment = AlignMode.DISABLE;
	}

	/**
	 * remove the cursor display
	 */
	public void disableCursor() {
		this.selectionStartPos = -100;
		this.cursorPos = -100;
	}

	/**
	 * draw All the registered text in the current element on openGL
	 */
	@Override
	public void draw(final boolean disableDepthTest) {
		drawDepth(disableDepthTest);
	}

	// ! @previous
	public void draw(final Matrix4f transformationMatrix, final boolean enableDepthTest) {
		drawMatrix(transformationMatrix, enableDepthTest);
	}

	/**
	 * draw All the refistered text in the current element on openGL
	 */
	public abstract void drawDepth(final boolean disableDepthTest);

	// ! @previous
	public abstract void drawMatrix(final Matrix4f transformationMatrix, final boolean enableDepthTest);

	/**
	 * calculate the element number that is the first out the alignment
	 *        range (start at the specify ID, and use start pos with current one)
	 * @param text The string that might be parsed.
	 * @param start The first element that might be used to calculate.
	 * @param stop The last Id available in the current string.
	 * @param space Number of space in the string.
	 * @param freeSpace This represent the number of pixel present in the
	 *             right white space.
	 * @return true if the right has free space that can be use for justify.
	 * false if we find '\n'
	 */
	public boolean extrapolateLastId(
			final String text,
			final int start,
			final Dynamic<Integer> stop,
			final Dynamic<Integer> space,
			final Dynamic<Integer> freeSpace) {
		return extrapolateLastId(text, start, stop, space, freeSpace, List.of());
	}

	/**
	 * calculate the element number that is the first out the alignment range, each character measured in the font
	 * mode of its decoration (a bold word as wide as it is drawn), as {@link #print(String, List)} draws it; the mode
	 * is given back afterwards.
	 * @param text The string that might be parsed.
	 * @param start The first element that might be used to calculate.
	 * @param stop The last Id available in the current string.
	 * @param space Number of space in the string.
	 * @param freeSpace This represent the number of pixel present in the right white space.
	 * @param decoration The decoration of each character (shorter: the last one given goes on).
	 * @return true if the right has free space that can be use for justify. false if we find '\n'
	 */
	public boolean extrapolateLastId(
			final String text,
			final int start,
			final Dynamic<Integer> stop,
			final Dynamic<Integer> space,
			final Dynamic<Integer> freeSpace,
			final List<TextDecoration> decoration) {
		// store previous :
		final Character storePrevious = this.previousCharcode;
		final FontMode storeMode = this.mode;

		stop.value = text.length();
		space.value = 0;

		int lastSpacePosition = start;
		int lastSpacefreeSize = 0;

		float endPos = this.position.x();
		boolean endOfLine = false;

		float stopPosition = this.stopTextPos;
		if (!this.needDisplay || this.stopTextPos == this.startTextPos) {
			stopPosition = this.startTextPos + 3999999999.0f;
		}

		for (int iii = start; iii < text.length(); iii++) {
			if (iii < decoration.size()) {
				setFontMode(decoration.get(iii).mode());
			}
			final Vector2f tmpSize = calculateSize(text.charAt(iii));
			// check overflow :
			if (endPos + tmpSize.x() > stopPosition) {
				stop.value = iii;
				break;
			}
			// save number of space :
			if (text.charAt(iii) == (char) Character.SPACE_SEPARATOR) {
				space.value++;
				lastSpacePosition = iii;
				lastSpacefreeSize = (int) (stopPosition - endPos);
			} else if (text.charAt(iii) == (char) Character.LINE_SEPARATOR) {
				stop.value = iii;
				endOfLine = true;
				break;
			}
			// update local size :
			endPos += tmpSize.x();
		}
		freeSpace.value = (int) (stopPosition - endPos);
		// restore previous :
		this.previousCharcode = storePrevious;
		this.mode = storeMode;
		// need to align left or right ...
		if (stop.value == (long) text.length()) {
			return true;
		}
		if (endOfLine) {
			return true;
		}
		if (space.value == 0) {
			return true;
		}
		stop.value = lastSpacePosition;
		freeSpace.value = lastSpacefreeSize;
		return false;
	}

	@Override
	public void flush() {
		this.vectorialDraw.flush();
	}

	/**
	 * This generate the line return == > it return to the alignment
	 *        position start and at the correct line position ==> it might be use to
	 *        not know the line height
	 */
	public void forceLineReturn() {
		// reset position :
		setPos(new Vector2f(this.startTextPos, this.position.y() - getHeight()));
	}

	/**
	 * get the current alignment property
	 * @return the current alignment type
	 */
	public AlignMode getAlignment() {
		return this.alignment;
	}

	// This is used to draw background selection and other things ...
	public CompositingDrawing getDrawing() {
		return this.vectorialDraw;
	}

	/**
	 * get the current font mode
	 * @return The font mode applied
	 */
	public FontMode getFontMode() {
		return this.mode;
	}

	public abstract GlyphProperty getGlyphPointer(Character charcode);

	public abstract float getHeight();

	/**
	 * get the current display position (sometime needed in the gui control)
	 * @return the current position.
	 */
	public Vector2f getPos() {
		return this.position;
	}

	public abstract float getSize();

	/**
	 * Escape a plain text so that it is shown literally by the decorated print (the text is parsed as markup).
	 * @param text The plain text.
	 * @return The text with '&amp;', '&lt;' and '&gt;' replaced by entities.
	 */
	public static String escapeMarkup(final String text) {
		final StringBuilder out = new StringBuilder(text.length() + 8);
		for (int iii = 0; iii < text.length(); iii++) {
			final char ch = text.charAt(iii);
			switch (ch) {
				case '&':
					out.append("&amp;");
					break;
				case '<':
					out.append("&lt;");
					break;
				case '>':
					out.append("&gt;");
					break;
				default:
					out.append(ch);
					break;
			}
		}
		return out.toString();
	}

	/**
	 * Decode the entities of a text part of the markup: &amp;lt; &amp;gt; &amp;amp; &amp;quot; &amp;apos; &amp;nbsp;
	 * and numeric ones (&amp;#233; or &amp;#xE9;). Unknown sequences (a lone '&amp;') are kept as is.
	 * @param text The text part.
	 * @return The decoded text.
	 */
	public static String unescapeMarkup(final String text) {
		if (text.indexOf('&') < 0) {
			return text;
		}
		final StringBuilder out = new StringBuilder(text.length());
		int pos = 0;
		while (pos < text.length()) {
			final char ch = text.charAt(pos);
			if (ch == '&') {
				final int semi = text.indexOf(';', pos);
				if (semi > pos + 1 && semi - pos <= 10) {
					final String name = text.substring(pos + 1, semi);
					final int decoded = decodeEntity(name);
					if (decoded >= 0) {
						out.appendCodePoint(decoded);
						pos = semi + 1;
						continue;
					}
				}
			}
			out.append(ch);
			pos++;
		}
		return out.toString();
	}

	private static int decodeEntity(final String name) {
		switch (name) {
			case "lt":
				return '<';
			case "gt":
				return '>';
			case "amp":
				return '&';
			case "quot":
				return '"';
			case "apos":
				return '\'';
			case "nbsp":
				return 0xA0;
			default:
				break;
		}
		if (name.length() > 1 && name.charAt(0) == '#') {
			try {
				final int value;
				if (name.charAt(1) == 'x' || name.charAt(1) == 'X') {
					value = Integer.parseInt(name.substring(2), 16);
				} else {
					value = Integer.parseInt(name.substring(1));
				}
				if (Character.isValidCodePoint(value)) {
					return value;
				}
			} catch (final NumberFormatException e) {
				return -1;
			}
		}
		return -1;
	}

	/**
	 * add a line with the current this.htmlDecoTmp decoration
	 * @param data The cuurent data to add.
	 */
	public void htmlAddData(final String rawData) {
		final String data = unescapeMarkup(rawData);
		//LOGGER.error("Add data '{}' @pos=", data, this.position);
		// The text goes as it is written, its spaces kept by the parser: "Some <b>bold</b> words" has its two spaces.
		// Nothing is put between two pieces (a separator, (char) Character.SPACE_SEPARATOR, was a form feed: no width
		// in the measure, a space in the drawing, so a text with a tag was drawn wider than measured and clipped).
		this.htmlCurrentLine += data;
		for (int iii = 0; iii < data.length(); iii++) {
			this.htmlDecoration.add(this.htmlDecoTmp);
		}
	}

	/**
	 * draw the current line
	 */
	public void htmlFlush() {
		if (this.htmlCurrentLine.length() > 0) {
			print(this.htmlCurrentLine, this.htmlDecoration);
		}
		this.htmlCurrentLine = "";
		this.htmlDecoration.clear();
	}

	/**
	 * load the openGL program and get all the ID needed
	 */
	public void loadProgram(final Uri vertexShader, final Uri fragmentShader) {
		final ResourceProgram old = this.oGLprogram;
		this.oGLprogram = own(ResourceProgram.create(vertexShader, fragmentShader));
		if (this.oGLprogram != null) {
			this.oGLMatrixTransformation = this.oGLprogram.getUniform("in_matrixTransformation");
			this.oGLMatrixProjection = this.oGLprogram.getUniform("in_matrixProjection");
			this.oGLMatrixView = this.oGLprogram.getUniform("in_matrixView");
			this.oGLtexID = this.oGLprogram.getUniform("in_texID");
			this.oGLtextWidth = this.oGLprogram.getUniform("in_texWidth");
			this.oGLtextHeight = this.oGLprogram.getUniform("in_texHeight");
			releaseOwned(old);
		} else {
			LOGGER.error("Can not load the program => create previous one...");
			this.oGLprogram = old;
		}
	}

	/**
	 * Release the resources of the text and of its background drawing.
	 */
	@Override
	public void release() {
		super.release();
		this.vectorialDraw.release();
	}

	/**
	 * Parse HTML-like markup and process text/elements for display.
	 * Uses a lightweight state-machine parser instead of DOM.
	 * @param input The HTML content to parse (inside body tags).
	 */
	public void parseHtmlContent(final String input) {
		int pos = 0;
		final int len = input.length();
		final StringBuilder textBuf = new StringBuilder();
		while (pos < len) {
			final char ch = input.charAt(pos);
			if (ch == '<') {
				// flush accumulated text
				if (textBuf.length() > 0) {
					htmlAddData(textBuf.toString());
					LOGGER.trace("XML add : {}", textBuf);
					textBuf.setLength(0);
				}
				// find end of tag
				final int closeAngle = input.indexOf('>', pos);
				if (closeAngle < 0) {
					break; // malformed, stop
				}
				final String tagContent = input.substring(pos + 1, closeAngle).trim();
				pos = closeAngle + 1;
				if (tagContent.startsWith("!--")) {
					// comment: skip until -->
					final int commentEnd = input.indexOf("-->", pos);
					if (commentEnd >= 0) {
						pos = commentEnd + 3;
					}
					continue;
				}
				if (tagContent.startsWith("/")) {
					// closing tag — handled by the recursive caller
					continue;
				}
				// self-closing check
				final boolean selfClosing = tagContent.endsWith("/");
				final String tagStripped = selfClosing ? tagContent.substring(0, tagContent.length() - 1).trim() : tagContent;
				// parse tag name and attributes
				final String tagName;
				final String attrPart;
				final int spaceIdx = indexOfWhitespace(tagStripped);
				if (spaceIdx >= 0) {
					tagName = tagStripped.substring(0, spaceIdx).toLowerCase();
					attrPart = tagStripped.substring(spaceIdx).trim();
				} else {
					tagName = tagStripped.toLowerCase();
					attrPart = "";
				}
				// find inner content up to matching closing tag (unless self-closing)
				final String innerContent;
				if (selfClosing) {
					innerContent = null;
				} else {
					final String closingTag = "</" + tagName;
					final int closingIdx = findMatchingClose(input, pos, tagName);
					if (closingIdx >= 0) {
						innerContent = input.substring(pos, closingIdx);
						// skip past </tagName>
						final int afterClose = input.indexOf('>', closingIdx);
						pos = (afterClose >= 0) ? afterClose + 1 : input.length();
					} else {
						innerContent = input.substring(pos);
						pos = len;
					}
				}
				// dispatch tag
				switch (tagName) {
					case "br":
						htmlFlush();
						LOGGER.trace("XML flush  newLine");
						forceLineReturn();
						break;
					case "font":
						LOGGER.trace("XML Font ...");
						final TextDecoration fontDeco = this.htmlDecoTmp;
						final String colorAttr = getAttributeValue(attrPart, "color");
						if (colorAttr != null && !colorAttr.isEmpty()) {
							try {
								this.htmlDecoTmp = this.htmlDecoTmp.withFG(Color.valueOf(colorAttr));
							} catch (final Exception e) {
								LOGGER.error("Can not parse attribute 'color' in XML: {}", e.getMessage());
							}
						}
						final String colorBgAttr = getAttributeValue(attrPart, "colorBg");
						if (colorBgAttr != null && !colorBgAttr.isEmpty()) {
							try {
								this.htmlDecoTmp = this.htmlDecoTmp.withBG(Color.valueOf(colorBgAttr));
							} catch (final Exception e) {
								LOGGER.error("Can not parse attribute 'colorBg' in XML: {}", e.getMessage());
							}
						}
						if (innerContent != null) {
							parseHtmlContent(innerContent);
						}
						this.htmlDecoTmp = fontDeco;
						break;
					case "b":
					case "bold":
						LOGGER.trace("XML bold ...");
						final TextDecoration boldDeco = this.htmlDecoTmp;
						if (this.htmlDecoTmp.mode() == FontMode.REGULAR) {
							this.htmlDecoTmp = this.htmlDecoTmp.withMode(FontMode.BOLD);
						} else if (this.htmlDecoTmp.mode() == FontMode.ITALIC) {
							this.htmlDecoTmp = this.htmlDecoTmp.withMode(FontMode.BOLD_ITALIC);
						}
						if (innerContent != null) {
							parseHtmlContent(innerContent);
						}
						this.htmlDecoTmp = boldDeco;
						break;
					case "i":
					case "italic":
						LOGGER.trace("XML italic ...");
						final TextDecoration italicDeco = this.htmlDecoTmp;
						if (this.htmlDecoTmp.mode() == FontMode.REGULAR) {
							this.htmlDecoTmp = this.htmlDecoTmp.withMode(FontMode.ITALIC);
						} else if (this.htmlDecoTmp.mode() == FontMode.BOLD) {
							this.htmlDecoTmp = this.htmlDecoTmp.withMode(FontMode.BOLD_ITALIC);
						}
						if (innerContent != null) {
							parseHtmlContent(innerContent);
						}
						this.htmlDecoTmp = italicDeco;
						break;
					case "u":
					case "underline":
						LOGGER.trace("XML underline ...");
						if (innerContent != null) {
							parseHtmlContent(innerContent);
						}
						break;
					case "p":
					case "paragraph":
						LOGGER.trace("XML paragraph ...");
						htmlFlush();
						this.alignment = AlignMode.LEFT;
						forceLineReturn();
						if (innerContent != null) {
							parseHtmlContent(innerContent);
						}
						forceLineReturn();
						break;
					case "center":
						LOGGER.trace("XML center ...");
						htmlFlush();
						this.alignment = AlignMode.CENTER;
						if (innerContent != null) {
							parseHtmlContent(innerContent);
						}
						break;
					case "left":
						LOGGER.trace("XML left ...");
						htmlFlush();
						this.alignment = AlignMode.LEFT;
						if (innerContent != null) {
							parseHtmlContent(innerContent);
						}
						break;
					case "right":
						LOGGER.trace("XML right ...");
						htmlFlush();
						this.alignment = AlignMode.RIGHT;
						if (innerContent != null) {
							parseHtmlContent(innerContent);
						}
						break;
					case "justify":
						LOGGER.trace("XML justify ...");
						htmlFlush();
						this.alignment = AlignMode.JUSTIFY;
						if (innerContent != null) {
							parseHtmlContent(innerContent);
						}
						break;
					default:
						LOGGER.error("unsupported HTML tag: '{}'", tagName);
						break;
				}
			} else {
				textBuf.append(ch);
				pos++;
			}
		}
		// flush remaining text
		if (textBuf.length() > 0) {
			htmlAddData(textBuf.toString());
			LOGGER.trace("XML add : {}", textBuf);
		}
	}

	/**
	 * Find the index of the matching closing tag, handling nested same-name tags.
	 */
	private static int findMatchingClose(final String input, final int startPos, final String tagName) {
		int depth = 1;
		int pos = startPos;
		final int len = input.length();
		while (pos < len) {
			final int nextAngle = input.indexOf('<', pos);
			if (nextAngle < 0) {
				return -1;
			}
			if (nextAngle + 1 < len && input.charAt(nextAngle + 1) == '/') {
				// closing tag
				final int closeEnd = input.indexOf('>', nextAngle);
				if (closeEnd < 0) {
					return -1;
				}
				final String closeName = input.substring(nextAngle + 2, closeEnd).trim().toLowerCase();
				if (closeName.equals(tagName)) {
					depth--;
					if (depth == 0) {
						return nextAngle;
					}
				}
				pos = closeEnd + 1;
			} else if (nextAngle + 1 < len && input.charAt(nextAngle + 1) == '!') {
				// comment or other, skip
				pos = nextAngle + 1;
			} else {
				// opening tag — check if same name
				final int closeEnd = input.indexOf('>', nextAngle);
				if (closeEnd < 0) {
					return -1;
				}
				final String tagContent = input.substring(nextAngle + 1, closeEnd).trim();
				final boolean selfClose = tagContent.endsWith("/");
				final String stripped = selfClose ? tagContent.substring(0, tagContent.length() - 1).trim() : tagContent;
				final int sp = indexOfWhitespace(stripped);
				final String openName = (sp >= 0) ? stripped.substring(0, sp).toLowerCase() : stripped.toLowerCase();
				if (openName.equals(tagName) && !selfClose) {
					depth++;
				}
				pos = closeEnd + 1;
			}
		}
		return -1;
	}

	/**
	 * Find the first whitespace character in the string.
	 */
	private static int indexOfWhitespace(final String str) {
		for (int i = 0; i < str.length(); i++) {
			if (Character.isWhitespace(str.charAt(i))) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * Extract an attribute value from a raw attribute string.
	 * Handles: attrName="value" or attrName='value'
	 */
	private static String getAttributeValue(final String attrPart, final String attrName) {
		final int idx = attrPart.indexOf(attrName);
		if (idx < 0) {
			return null;
		}
		int eqIdx = attrPart.indexOf('=', idx + attrName.length());
		if (eqIdx < 0) {
			return null;
		}
		eqIdx++;
		// skip whitespace
		while (eqIdx < attrPart.length() && Character.isWhitespace(attrPart.charAt(eqIdx))) {
			eqIdx++;
		}
		if (eqIdx >= attrPart.length()) {
			return null;
		}
		final char quote = attrPart.charAt(eqIdx);
		if (quote == '"' || quote == '\'') {
			final int endQuote = attrPart.indexOf(quote, eqIdx + 1);
			if (endQuote < 0) {
				return null;
			}
			return attrPart.substring(eqIdx + 1, endQuote);
		}
		// unquoted value — read until whitespace
		final int endIdx = indexOfWhitespace(attrPart.substring(eqIdx));
		if (endIdx < 0) {
			return attrPart.substring(eqIdx);
		}
		return attrPart.substring(eqIdx, eqIdx + endIdx);
	}

	/**
	 * display a compleat string in the current element.
	 * @param text The string to display.
	 */
	public void print(final String text) {
		final List<TextDecoration> decorationEmpty = new ArrayList<>();
		print(text, decorationEmpty);
	}

	/**
	 * display a compleat string in the current element whith specific
	 *        decorations (advance mode).
	 * @param text The string to display.
	 * @param decoration The text decoration for the text that might be display
	 *            (if the vector is smaller, the last 0,·;2p!arameter is get)
	 */
	public void print(final String text, final List<TextDecoration> decoration) {
		Color tmpFg = this.color;
		Color tmpBg = this.colorBg;
		if (this.alignment == AlignMode.DISABLE) {
			// LOGGER.debug(" 1 print in not aligned mode : start=" + this.sizeDisplayStart + " stop=" + this.sizeDisplayStop + " pos=" + this.position);
			// display the cursor if needed (if it is at the start position...)
			if (this.needDisplay) {
				if (0 == this.cursorPos) {
					this.vectorialDraw.setPos(this.position);
					setColorBg(this.colorCursor);
					printCursor(false);
				}
			}
			// note this is faster when nothing is requested ...
			for (int iii = 0; iii < text.length(); iii++) {
				// check if we have decoration
				if (iii < decoration.size()) {
					tmpFg = decoration.get(iii).colorFG();
					tmpBg = decoration.get(iii).colorBG();
					setFontMode(decoration.get(iii).mode());
				}
				// if real display : ( not display is for size calculation)
				if (this.needDisplay) {
					if ((this.selectionStartPos - 1 < (long) iii && (long) iii <= this.cursorPos - 1)
							|| (this.selectionStartPos - 1 >= (long) iii && (long) iii > this.cursorPos - 1)) {
						setColor(this.colorSelectionFg);
						setColorBg(this.colorSelection);
					} else {
						setColor(tmpFg);
						setColorBg(tmpBg);
					}
				}
				if (this.needDisplay && this.colorBg.a() != 0) {
					final Vector2f pos = this.position;
					this.vectorialDraw.setPos(pos);
					printChar(text.charAt(iii));
					final float fontHeigh = getHeight();
					this.vectorialDraw.rectangleWidth(new Vector2f(this.position.x() - pos.x(), fontHeigh));
					this.nbCharDisplayed++;
				} else {
					printChar(text.charAt(iii));
					this.nbCharDisplayed++;
				}
				// display the cursor if needed (if it is at the other position...)
				if (this.needDisplay) {
					if ((long) iii == this.cursorPos - 1) {
						this.vectorialDraw.setPos(this.position);
						setColorBg(this.colorCursor);
						printCursor(false);
					}
				}
			}
			// LOGGER.debug(" 2 print in not aligned mode : start=" + this.sizeDisplayStart +
			// " stop=" + this.sizeDisplayStop + " pos=" + this.position);
		} else {
			// LOGGER.debug(" 3 print in not aligned mode : start=" + this.sizeDisplayStart +
			// " stop=" + this.sizeDisplayStop + " pos=" + this.position);
			// special start case at the right of the endpoint :
			if (this.stopTextPos < this.position.x()) {
				forceLineReturn();
			}
			final float basicSpaceWidth = calculateSize(' ').x();
			int currentId = 0;
			final Dynamic<Integer> stop = new Dynamic<>(0);
			final Dynamic<Integer> space = new Dynamic<>(0);
			final Dynamic<Integer> freeSpace = new Dynamic<>(0);
			while (currentId < (long) text.length()) {
				final boolean needNoJustify = extrapolateLastId(text, currentId, stop, space, freeSpace, decoration);
				float interpolation = basicSpaceWidth;
				switch (this.alignment) {
					case JUSTIFY:
						if (!needNoJustify) {
							interpolation += (float) freeSpace.value / (float) (space.value - 1);
						}
						break;
					case DISABLE: // must not came from here ...
					case LEFT:
						// nothing to do ...
						break;
					case RIGHT:
						if (this.needDisplay) {
							// Move the first char at the right :
							setPos(new Vector2f(this.position.x() + freeSpace.value, this.position.y()));
						}
						break;
					case CENTER:
						if (this.needDisplay) {
							// Move the first char at the right :
							setPos(new Vector2f(this.position.x() + freeSpace.value / 2, this.position.y()));
						}
						break;
					default:
						break;
				}
				// display all the elements
				if (this.needDisplay && this.cursorPos == 0) {
					this.vectorialDraw.setPos(this.position);
					setColorBg(this.colorCursor);
					printCursor(false);
				}
				for (int iii = currentId; (long) iii < stop.value && iii < text.length(); iii++) {
					final float fontHeigh = getHeight();
					// get specific decoration if provided
					if (iii < decoration.size()) {
						tmpFg = decoration.get(iii).colorFG();
						tmpBg = decoration.get(iii).colorBG();
						setFontMode(decoration.get(iii).mode());
					}
					if (this.needDisplay) {
						if ((this.selectionStartPos - 1 < (long) iii && (long) iii <= this.cursorPos - 1)
								|| (this.selectionStartPos - 1 >= (long) iii && (long) iii > this.cursorPos - 1)) {
							setColor(this.colorSelectionFg);
							setColorBg(this.colorSelection);
						} else {
							setColor(tmpFg);
							setColorBg(tmpBg);
						}
					}
					// special for the justify mode
					if (text.charAt(iii) == (char) Character.SPACE_SEPARATOR) {
						// LOGGER.debug(" generateString : \" \"");
						if (this.needDisplay && this.colorBg.a() != 0) {
							this.vectorialDraw.setPos(this.position);
						}
						// Must generate a dynamic space :
						setPos(new Vector2f(this.position.x() + interpolation, this.position.y()));
						if (this.needDisplay && this.colorBg.a() != 0) {
							this.vectorialDraw.rectangleWidth(new Vector2f(interpolation, fontHeigh));
						}
					} else // LOGGER.debug(" generateString : \"" + (char)text[iii] + "\"");
					if (this.needDisplay && this.colorBg.a() != 0) {
						final Vector2f pos = this.position;
						this.vectorialDraw.setPos(pos);
						printChar(text.charAt(iii));
						this.vectorialDraw.rectangleWidth(new Vector2f(this.position.x() - pos.x(), fontHeigh));
						this.nbCharDisplayed++;
					} else {
						printChar(text.charAt(iii));
						this.nbCharDisplayed++;
					}
					if (this.needDisplay) {
						if ((long) iii == this.cursorPos - 1) {
							this.vectorialDraw.setPos(this.position);
							setColorBg(this.colorCursor);
							printCursor(false);
						}
					}
				}
				if (stop.value >= text.length()) {
					currentId = stop.value;
					continue;
				}
				if (currentId == stop.value) {
					currentId++;
				} else if (text.charAt(stop.value) == (char) Character.SPACE_SEPARATOR) {
					currentId = stop.value + 1;
					// reset position :
					setPos(new Vector2f(this.startTextPos, this.position.y() - getHeight()));
					this.nbCharDisplayed++;
				} else if (text.charAt(stop.value) == (char) Character.LINE_SEPARATOR) {
					currentId = stop.value + 1;
					// reset position :
					setPos(new Vector2f(this.startTextPos, this.position.y() - getHeight()));
					this.nbCharDisplayed++;
				} else {
					currentId = stop.value;
				}
			}
			LOGGER.trace(" 4 print in not alligned mode : start={} stop={} pos={}", this.sizeDisplayStart, this.sizeDisplayStop, this.position);
		}
	}

	/**
	 * display the current char in the current element (note that the kerning
	 *        is available if the position is not changed)
	 * @param charcode Char that might be dispalyed
	 */
	public abstract void printChar(Character charcode);

	/**
	 * draw a cursor at the specify position
	 * @param isInsertMode True if the insert mode is activated
	 */
	public void printCursor(final boolean isInsertMode) {
		printCursor(isInsertMode, 20.0f);
	}

	public void printCursor(final boolean isInsertMode, final float cursorSize) {
		final int fontHeigh = (int) getHeight();
		if (isInsertMode) {
			this.vectorialDraw.rectangleWidth(new Vector2f(cursorSize, fontHeigh));
		} else {
			this.vectorialDraw.setThickness(2);
			this.vectorialDraw.lineRel(new Vector2f(0, fontHeigh));
			this.vectorialDraw.setThickness(0);
		}
	}

	/**
	 * display a compleat string in the current element with the generic
	 *        decoration specification. (basic html data)
	 *
	 *        [code style=xml] <br/>
	 *        <br/>
	 *        <br/>
	 *        <br/>
	 *        <center> text exemple <b>in bold</b> other text <b>bold part
	 *        <i>boldItalic part</i></b> an other thext
	 *        <font color="#FF0000">colored text <b>bold color text</b> <i>bold
	 *        italic text</i> normal color text</font> the end of the string<br/>
	 *        an an other thext </center> <br/>
	 *        <br/>
	 *        <br/>
	 *        <left> plop 1 </left> <br/>
	 *        <br/>
	 *        <br/>
	 *        <right> plop 2 </right> <br/>
	 *        <br/>
	 *        <br/>
	 *        <justify> Un exemple de text </justify> [/code]
	 *
	 * @note This is parsed with tiny xml, then be carfull that the XML is correct,
	 *       and all balises are closed ... otherwite the display can not be done
	 * @param text The string to display.
	 * @TODO : implementation not done ....
	 */
	public void printDecorated(final String text) {
		final StringBuilder tmpData = new StringBuilder("<html><body>");
		tmpData.append(text);
		tmpData.append("</body></html>");
		// LOGGER.debug("plop : " + tmpData);
		printHTML(tmpData.toString());
	}

	/**
	 * display a compleat string in the current element with the generic
	 *        decoration specification. (basic html data)
	 *
	 *        [code style=xml] <html> <body> <br/>
	 *        <br/>
	 *        <br/>
	 *        <br/>
	 *        <center> text exemple <b>in bold</b> other text <b>bold part
	 *        <i>boldItalic part</i></b> an other thext
	 *        <font color="#FF0000">colored text <b>bold color text</b> <i>bold
	 *        italic text</i> normal color text</font> the end of the string<br/>
	 *        an an other thext </center> <br/>
	 *        <br/>
	 *        <br/>
	 *        <left> plop 1 </left> <br/>
	 *        <br/>
	 *        <br/>
	 *        <right> plop 2 </right> <br/>
	 *        <br/>
	 *        <br/>
	 *        <justify> Un exemple de text </justify> </body> </html> [/code]
	 *
	 * @note This is parsed with tiny xml, then be carfull that the XML is correct,
	 *       and all balises are closed ... otherwite the display can not be done
	 * @param text The string to display.
	 * @TODO : implementation not done ....
	 */
	public void printHTML(final String text) {
		// reset parameter :
		this.htmlDecoTmp = new TextDecoration(this.defaultColorFg, this.defaultColorBg, FontMode.REGULAR);
		try {
			// Extract body content from <html><body>...</body></html>
			final String lower = text.toLowerCase();
			final int bodyStart = lower.indexOf("<body");
			if (bodyStart < 0) {
				LOGGER.error("can not load XML: main node not find: 'body'");
				return;
			}
			final int bodyContentStart = text.indexOf('>', bodyStart);
			if (bodyContentStart < 0) {
				LOGGER.error("can not load XML: malformed 'body' tag");
				return;
			}
			final int bodyEnd = lower.indexOf("</body>", bodyContentStart);
			final String bodyContent;
			if (bodyEnd >= 0) {
				bodyContent = text.substring(bodyContentStart + 1, bodyEnd);
			} else {
				bodyContent = text.substring(bodyContentStart + 1);
			}
			parseHtmlContent(bodyContent);
			htmlFlush();
		} catch (final Exception e) {
			LOGGER.error("Error in parsing HTML data in printHTML: {}", e.getMessage());
			e.printStackTrace();
		}
	}

	/**
	 * clear all the intermediate result detween 2 prints
	 */
	public void reset() {
		this.position = Vector2f.ZERO;
		this.clippingPosStart = Vector2f.ZERO;
		this.clippingPosStop = Vector2f.ZERO;
		this.sizeDisplayStart = this.position;
		this.sizeDisplayStop = this.position;
		this.nbCharDisplayed = 0;
		this.clippingEnable = false;
		this.color = this.defaultColorFg;
		this.colorBg = this.defaultColorBg;
		this.mode = FontMode.REGULAR;
		this.previousCharcode = 0;
		this.startTextPos = 0;
		this.stopTextPos = 0;
		this.alignment = AlignMode.DISABLE;
		this.htmlCurrentLine = "";
		this.selectionStartPos = -100;
		this.cursorPos = -100;
		this.htmlDecoration.clear();
		this.needDisplay = true;
		this.nbCharDisplayed = 0;
	}

	@Override
	public void rotate(final Vector2f vect, final float angle) {
		super.rotate(vect, angle);
		this.vectorialDraw.rotate(vect, angle);
	}

	@Override
	public void scale(final Vector2f vect) {
		super.scale(vect);
		this.vectorialDraw.scale(vect);
	}

	/**
	 * Request a clipping area for the text (next draw only)
	 * @param pos Start position of the clipping
	 * @param posEnd End position of the clipping
	 */
	public void setClipping(final Vector2f pos, final Vector2f posEnd) {
		// note the internal system all time request to have a bounding all time in the
		// same order
		this.clippingPosStop = Vector2f.max(pos, posEnd);
		this.clippingPosStart = Vector2f.min(pos, posEnd);
		this.clippingEnable = true;
		this.vectorialDraw.setClipping(this.clippingPosStart, this.clippingPosStop);
	}

	/**
	 * enable/Disable the clipping (without lose the current clipping
	 *        position)
	 * newMode The new status of the clipping
	 */
	// TODO : Rename setClippingActivity
	public void setClippingMode(final boolean newMode) {
		this.clippingEnable = newMode;
		this.vectorialDraw.setClippingMode(this.clippingEnable);
	}
	
	/**
	 * Request a clipping area for the text (next draw only)
	 * @param pos Start position of the clipping
	 * @param width Width size of the clipping
	 */
	public void setClippingWidth(final Vector2f pos, final Vector2f width) {
		setClipping(pos, pos.add(width));
	}

	/**
	 * set the Color of the current foreground font
	 * @param color Color to set on foreground (for next print)
	 */
	public void setColor(final Color color) {
		this.color = color;
	}

	/**
	 * set the background color of the font (for selected Text (not the
	 *        global BG))
	 * @param color Color to set on background (for next print)
	 */
	public void setColorBg(final Color color) {
		this.colorBg = color;
		this.vectorialDraw.setColor(color);
	}

	/**
	 * change the cursor color
	 * @param color New color for the Selection
	 */
	public void setCursorColor(final Color color) {
		this.colorCursor = color;
	}

	/**
	 * set a cursor at a specific position:
	 * @param cursorPos id of the cursor position
	 */
	public void setCursorPos(final int cursorPos) {
		this.selectionStartPos = cursorPos;
		this.cursorPos = cursorPos;
	}

	/**
	 * set a cursor at a specific position with his associated selection:
	 * @param cursorPos id of the cursor position
	 * @param selectionStartPos id of the starting of the selection
	 */
	public void setCursorSelection(final int cursorPos, final int selectionStartPos) {
		this.selectionStartPos = selectionStartPos;
		this.cursorPos = cursorPos;
	}

	/**
	 * set the default background color of the font (when reset, set this
	 *        value ...)
	 * @param color Color to set on background
	 */
	public void setDefaultColorBg(final Color color) {
		this.defaultColorBg = color;
	}

	/**
	 * set the default Foreground color of the font (when reset, set this
	 *        value ...)
	 * @param color Color to set on foreground
	 */
	public void setDefaultColorFg(final Color color) {
		this.defaultColorFg = color;
	}

	/**
	 * Specify the font property (this reset the internal element of the
	 *        current text (system requirement)
	 * @param fontName Current name of the selected font
	 * @param fontSize New font size
	 */
	public abstract void setFont(final String fontName, final int fontSize);

	/**
	 * enable or disable the bold mode
	 * @param status The new status for this display property
	 */
	public void setFontBold(final boolean status) {
		if (status) {
			// enable
			if (this.mode == FontMode.REGULAR) {
				setFontMode(FontMode.BOLD);
			} else if (this.mode == FontMode.ITALIC) {
				setFontMode(FontMode.BOLD_ITALIC);
			}
		} else // disable
		if (this.mode == FontMode.BOLD) {
			setFontMode(FontMode.REGULAR);
		} else if (this.mode == FontMode.BOLD_ITALIC) {
			setFontMode(FontMode.ITALIC);
		}
	}

	/**
	 * enable or disable the italic mode
	 * @param status The new status for this display property
	 */
	public void setFontItalic(final boolean status) {
		if (status) {
			// enable
			if (this.mode == FontMode.REGULAR) {
				setFontMode(FontMode.ITALIC);
			} else if (this.mode == FontMode.BOLD) {
				setFontMode(FontMode.BOLD_ITALIC);
			}
		} else // disable
		if (this.mode == FontMode.ITALIC) {
			setFontMode(FontMode.REGULAR);
		} else if (this.mode == FontMode.BOLD_ITALIC) {
			setFontMode(FontMode.BOLD);
		}
	}

	/**
	 * Specify the font mode for the next @ref print
	 * @param mode The font mode requested
	 */
	public abstract void setFontMode(FontMode mode);

	/**
	 * Specify the font name (this reset the internal element of the current
	 *        text (system requirement)
	 * @param fontName Current name of the selected font
	 */
	public abstract void setFontName(final String fontName);

	/**
	 * Specify the font size (this reset the internal element of the current
	 *        text (system requirement)
	 * @param fontSize New font size
	 */
	public abstract void setFontSize(final int fontSize);

	/**
	 * set the activation of the Kerning for the display (if it existed)
	 * @param newMode enable/Diasable the kerning on this font.
	 */
	public void setKerningMode(final boolean newMode) {
		this.kerning = newMode;
	}

	/**
	 * set position for the next text writen
	 * @param pos Position of the text (in 3D)
	 */
	public void setPos(final Vector2f pos) {
		// check min max for display area
		if (this.nbCharDisplayed != 0) {
			//LOGGER.trace("update size 1 " + this.sizeDisplayStart + " " + this.sizeDisplayStop);
			this.sizeDisplayStop = Vector2f.max(this.position, this.sizeDisplayStop);
			this.sizeDisplayStart = Vector2f.min(this.position, this.sizeDisplayStart);
		}
		// update position
		this.position = pos;
		this.previousCharcode = 0;
		this.vectorialDraw.setPos(this.position);
		// update min max of the display area:
		if (this.nbCharDisplayed == 0) {
			this.sizeDisplayStart = this.position;
			this.sizeDisplayStop = this.position.withY(this.sizeDisplayStop.y() + getHeight());
			//LOGGER.trace("update size 0 " + this.sizeDisplayStart + " " + this.sizeDisplayStop);
		} else {
			//LOGGER.trace("update size 3 " + this.sizeDisplayStart + " " + this.sizeDisplayStop);
			this.sizeDisplayStop = Vector2f.max(this.position, this.sizeDisplayStop);
			this.sizeDisplayStart = Vector2f.min(this.position, this.sizeDisplayStart);
			//LOGGER.trace("update size 4 " + this.sizeDisplayStart + " " + this.sizeDisplayStop);
		}
	}

	/**
	 * set relative position for the next text written
	 * @param pos offset apply of the text (in 3D)
	 */
	public void setRelPos(final Vector2f pos) {
		this.position = this.position.add(pos);
		this.previousCharcode = 0;
		this.vectorialDraw.setPos(this.position);
	}

	/**
	 * set the color of the selected text (black by default)
	 * @param color Color of the selected characters
	 */
	public void setSelectionTextColor(final Color color) {
		this.colorSelectionFg = color;
	}

	/**
	 * set the background color of the selected text
	 * @param color Color of the selection
	 */
	public void setSelectionColor(final Color color) {
		this.colorSelection = color;
	}

	/**
	 * This generate the possibility to generate the big text property
	 * @param startTextPos The x text start position of the display.
	 * @param stopTextPos The x text stop position of the display.
	 * @note The text align in center change of line every display done (even if it
	 *       was just a char)
	 */
	public void setTextAlignment(final float startTextPos, final float stopTextPos) {
		setTextAlignment(startTextPos, stopTextPos, AlignMode.DISABLE);
	}

	public void setTextAlignment(final float startTextPos, final float stopTextPos, final AlignMode alignment) {
		this.startTextPos = startTextPos;
		this.stopTextPos = stopTextPos + 1;
		this.alignment = alignment;
		if (this.startTextPos >= this.stopTextPos) {
			// TODO understand why this flush ...
			LOGGER.trace("Request alignment with Borne position error : {} => {}", startTextPos, stopTextPos);
		}
	}

	@Override
	public void translate(final Vector2f vect) {
		super.translate(vect);
		this.vectorialDraw.translate(vect);
	}

}