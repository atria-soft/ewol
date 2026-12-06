package org.atriasoft.ewol.widget.media;

/**
 * A point of a stroke of a {@link SignaturePad}: where the pen was, and when.
 * @param x the distance from the left edge of the pad (inside its margins and border), in logical pixels
 * @param y the distance from the top edge of the pad, in logical pixels (downward)
 * @param time the time of the point, in milliseconds (any origin: only the gaps count, they give the speed of the pen;
 *        0 for all the points of a stroke that has no speed)
 */
public record SignaturePoint(float x, float y, long time) {
}
