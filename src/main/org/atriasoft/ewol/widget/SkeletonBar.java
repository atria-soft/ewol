package org.atriasoft.ewol.widget;

import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.Gradient;
import org.atriasoft.ewol.compositing.Gradient.Stop;
import org.atriasoft.ewol.theme.StyleState;

/**
 * One grey shape of a {@link Skeleton}: a box of the {@code Skeleton} style whose fill carries a lighter band that
 * moves across it (the shimmer). The skeleton gives the phase of the band; without one (the animations are off) the
 * shape is plain.
 */
final class SkeletonBar extends AbstractBox {
	private static final float DEFAULT_BAND = 0.5f;
	private static final float ANGLE_RIGHT = 90.0f;

	/** Where the band lies, 0 (it enters at the left) to 1 (it has left at the right); negative for no band. */
	private float phase = -1.0f;

	SkeletonBar(final String styleName) {
		setStyleName(styleName);
		setFocusable(false);
		setTabStop(false);
	}

	/** @return where the band lies, negative for none */
	float getPhase() {
		return this.phase;
	}

	/** @param phase 0 (the band enters at the left) to 1 (it has left at the right), negative for none */
	void setPhase(final float phase) {
		if (this.phase != phase) {
			this.phase = phase;
			requestRedraw();
		}
	}

	/** The size of the shape: its inside, the theme's padding and border come around it. */
	void setShapeSize(final float width, final float height) {
		setLeastInside(width, height);
	}

	@Override
	public Gradient getBackgroundGradient() {
		if (this.phase < 0.0f) {
			return super.getBackgroundGradient();
		}
		final Color base = getBackground();
		final Color light = getStyle().color("highlight", StyleState.NORMAL);
		if (light == null) {
			return null;
		}
		final float band = Math.max(0.05f, getStyle().number("shimmer-width", StyleState.NORMAL, DEFAULT_BAND));
		// the band is wider than the shape: it enters beyond the left edge and leaves beyond the right one
		final float center = -band / 2.0f + this.phase * (1.0f + band);
		final float before = clamp(center - band / 2.0f);
		final float middle = clamp(center);
		final float after = clamp(center + band / 2.0f);
		return Gradient.linear(ANGLE_RIGHT, List.of(new Stop(base, 0.0f), new Stop(base, before), new Stop(light, middle),
				new Stop(base, after), new Stop(base, 1.0f)));
	}

	private static float clamp(final float value) {
		return Math.max(0.0f, Math.min(1.0f, value));
	}

	/** A shape is only to be seen: the pointer goes to what is under it. */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		return null;
	}
}
