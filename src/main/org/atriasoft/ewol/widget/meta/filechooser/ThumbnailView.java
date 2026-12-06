/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingImage;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.widget.Widget;

/**
 * The picture of the preview pane: an image at its own size (a thumbnail, already scaled), or
 * the big icon of a kind of file in the color the list gives it, centered. Its size does not
 * depend on what it shows, so a new picture never changes the layout.
 */
final class ThumbnailView extends Widget {
	private static final int ICON_SIZE = 64;
	private static final List<String> ICONS;
	static {
		final List<String> names = new ArrayList<>();
		for (final FileKind kind : FileKind.values()) {
			names.add(kind.icon());
		}
		ICONS = List.copyOf(names);
	}

	private final FileList list;
	private final Vector2f boxSize;
	private CompositingImage image = null;
	private BufferedImage shownImage = null;
	private FileKind shownKind = FileKind.FOLDER;
	private final CompositingIcons icon = new CompositingIcons();

	/**
	 * @param list    the list whose style gives the color of each kind of file
	 * @param boxSize the size of the picture
	 */
	ThumbnailView(final FileList list, final Vector2f boxSize) {
		this.list = list;
		this.boxSize = boxSize;
	}

	/**
	 * Show the icon of a kind of file (the image shown before is released).
	 * @param kind the kind
	 */
	void showIcon(final FileKind kind) {
		dropImage();
		this.shownKind = kind;
		requestRedraw();
	}

	/**
	 * Show an image at its own size (the image shown before is released).
	 * @param picture the image, at most the size of the box
	 */
	void showImage(final BufferedImage picture) {
		dropImage();
		this.shownImage = picture;
		this.image = new CompositingImage();
		this.image.setSource(picture);
		requestRedraw();
	}

	/** Release the texture of the image shown now: the next one has a texture of its own. */
	private void dropImage() {
		if (this.image != null) {
			this.image.release();
			this.image = null;
		}
		this.shownImage = null;
	}

	@Override
	protected void measure() {
		// the height of the box; the width is what the frame gives (at least the big icon), the picture is fitted to it
		this.minSize = px(new Vector2f(ICON_SIZE, this.boxSize.y()));
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		requestRedraw();
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		this.icon.clear();
		if (this.shownImage != null && this.image != null) {
			this.image.clear();
			// the picture keeps its proportions and fits the view: smaller when the view is narrower than it
			final float fit = Math.min(1.0f, Math.min(this.size.x() / px(this.shownImage.getWidth()),
					this.size.y() / px(this.shownImage.getHeight())));
			final float width = px(this.shownImage.getWidth()) * fit;
			final float height = px(this.shownImage.getHeight()) * fit;
			this.image.setPos(new Vector2f(Math.round((this.size.x() - width) * 0.5f),
					Math.round((this.size.y() - height) * 0.5f)));
			this.image.print(new Vector2f(width, height));
			this.image.flush();
		} else {
			final int iconPx = Math.round(px(ICON_SIZE));
			this.icon.setAtlas(IconAtlas.get(iconPx, ICONS));
			final Color color = this.list.getStyle().color(
					"icon-" + this.shownKind.name().toLowerCase(Locale.ROOT), this.list.getStyleState(), Color.GRAY);
			this.icon.print(this.shownKind.icon(), new Vector2f(Math.round((this.size.x() - iconPx) * 0.5f),
					Math.round((this.size.y() - iconPx) * 0.5f)), color);
		}
		this.icon.flush();
	}

	@Override
	protected void onDraw() {
		if (this.shownImage != null && this.image != null) {
			this.image.draw();
		} else {
			this.icon.draw();
		}
	}
}
