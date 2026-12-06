/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.resource;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

import javax.imageio.ImageIO;

import org.atriasoft.etk.Uri;
import org.atriasoft.gale.TextureFilter;
import org.atriasoft.gale.render.BorderColor;
import org.atriasoft.gale.render.Filter;
import org.atriasoft.gale.render.MipFilter;
import org.atriasoft.gale.render.SamplerDesc;
import org.atriasoft.gale.render.Wrap;
import org.atriasoft.gale.resource.ResourceTexture2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An image of a theme (a frame cut in nine, a background tile) as a texture, read with {@code javax.imageio}, shared
 * by every box that shows it with the same sampling: the filter (linear, or the nearest texel for pixel art) and the
 * wrap of each axis (tiled, or transparent outside the image) are part of its name, since a texture takes them when
 * it is made.
 */
public final class ResourceThemeImage extends ResourceTexture2 {
	private static final Logger LOGGER = LoggerFactory.getLogger(ResourceThemeImage.class);

	private final Wrap wrapU;
	private final Wrap wrapV;
	private boolean valid = false;

	/**
	 * The texture of an image, shared (kept) if it exists already with the same sampling.
	 * @param uri the image (PNG, JPEG...)
	 * @param nearest true to sample the nearest texel (pixel art), false to filter linearly
	 * @param wrapU the wrap along x
	 * @param wrapV the wrap along y
	 * @return the texture; give it back with {@link #release()} (or own it). An image that can not be read gives a
	 *     texture that is not {@link #isValid()} (logged once).
	 */
	public static ResourceThemeImage create(final Uri uri, final boolean nearest, final Wrap wrapU, final Wrap wrapV) {
		final String name = uri + "#" + (nearest ? "nearest" : "linear") + "," + wrapU + "," + wrapV;
		final ResourceThemeImage existing = keepExisting(name, ResourceThemeImage.class);
		if (existing != null) {
			return existing;
		}
		return new ResourceThemeImage(name, uri, nearest, wrapU, wrapV);
	}

	private ResourceThemeImage(final String name, final Uri uri, final boolean nearest, final Wrap wrapU, final Wrap wrapV) {
		super(name);
		this.wrapU = wrapU;
		this.wrapV = wrapV;
		setFilterMode(nearest ? TextureFilter.NEAREST : TextureFilter.LINEAR);
		try {
			load(uri);
		} catch (final RuntimeException | Error ex) {
			abandonConstruction();
			throw ex;
		}
	}

	private void load(final Uri uri) {
		final BufferedImage image;
		try (InputStream in = Uri.getStream(uri)) {
			if (in == null) {
				LOGGER.error("Theme image '{}': not found", uri);
				return;
			}
			image = ImageIO.read(in);
		} catch (final IOException ex) {
			LOGGER.error("Theme image '{}': can not be read: {}", uri, ex.getMessage());
			return;
		}
		if (image == null) {
			LOGGER.error("Theme image '{}': not an image javax.imageio reads", uri);
			return;
		}
		this.valid = true;
		set(image);
	}

	/** Whether the image was read (else nothing is drawn with it). */
	public boolean isValid() {
		return this.valid;
	}

	/**
	 * Whether the texture is on the graphic card: it is sent at the next update of the resources, so a box that made it
	 * in this frame must not draw with it yet (the texture unit would hold another one).
	 */
	public boolean isLoaded() {
		return this.loaded;
	}

	/** The width of the image in its pixels. */
	public int getImageWidth() {
		return this.realImageSize.x();
	}

	/** The height of the image in its pixels. */
	public int getImageHeight() {
		return this.realImageSize.y();
	}

	@Override
	public SamplerDesc samplerDesc() {
		final Filter sampling = this.filter == TextureFilter.LINEAR ? Filter.LINEAR : Filter.NEAREST;
		return new SamplerDesc(sampling, sampling, MipFilter.NONE, this.wrapU, this.wrapV, this.wrapV,
				BorderColor.TRANSPARENT_BLACK, null, 1f);
	}
}
