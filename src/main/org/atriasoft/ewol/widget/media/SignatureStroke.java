package org.atriasoft.ewol.widget.media;

import java.util.List;

/**
 * A stroke of a {@link SignaturePad}: the points of the pen from the moment it touched to the moment it left, spaced
 * by the pad (a point is kept when it is far enough from the one before). A single point is a dot. A stroke is
 * immutable: it can be kept, saved and given back with {@link SignaturePad#setStrokes(List)}.
 * @param points the points, in order (copied; not empty for a stroke the pad draws)
 */
public record SignatureStroke(List<SignaturePoint> points) {
	public SignatureStroke {
		points = List.copyOf(points);
	}
}
