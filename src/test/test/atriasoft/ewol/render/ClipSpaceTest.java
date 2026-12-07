package test.atriasoft.ewol.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector4f;
import org.atriasoft.ewol.render.ClipSpace;
import org.junit.jupiter.api.Test;

/**
 * The conversion of the projection of ewol to the depth range [0, 1] of the render API (lot R4.2c): only the row of z moves, so the
 * pixels do not.
 */
class ClipSpaceTest {
	@Test
	void onlyTheRowOfZChangesSoXAndYStayBitForBit() {
		final Matrix4f ortho = Matrix4f.createMatrixOrtho(-480.3f, 480.3f, -270.7f, 270.7f, -500, 500);
		final Matrix4f converted = ClipSpace.zeroToOne(ortho);
		assertEquals(Float.floatToIntBits(ortho.a1()), Float.floatToIntBits(converted.a1()));
		assertEquals(Float.floatToIntBits(ortho.b2()), Float.floatToIntBits(converted.b2()));
		assertEquals(Float.floatToIntBits(ortho.d1()), Float.floatToIntBits(converted.d1()));
		assertEquals(Float.floatToIntBits(ortho.d2()), Float.floatToIntBits(converted.d2()));
		assertEquals(Float.floatToIntBits(ortho.a4()), Float.floatToIntBits(converted.a4()));
		assertEquals(Float.floatToIntBits(ortho.d4()), Float.floatToIntBits(converted.d4()));
	}

	@Test
	void theVolumeThatIsClippedIsTheSameOne() {
		final Matrix4f ortho = Matrix4f.createMatrixOrtho(-100, 100, -50, 50, -500, 500);
		final Matrix4f converted = ClipSpace.zeroToOne(ortho);
		// the camera looks down -z: z = 500 is the first plane the volume meets, z = -500 the last one
		final Vector4f frontBefore = ortho.multiply(new Vector4f(30, 20, 500, 1));
		final Vector4f backBefore = ortho.multiply(new Vector4f(30, 20, -500, 1));
		final Vector4f frontAfter = converted.multiply(new Vector4f(30, 20, 500, 1));
		final Vector4f backAfter = converted.multiply(new Vector4f(30, 20, -500, 1));
		// [-w, w] becomes [0, w]: the same two planes, at the two ends of the range
		assertEquals(-1.0f, frontBefore.z() / frontBefore.w(), 1e-6f);
		assertEquals(1.0f, backBefore.z() / backBefore.w(), 1e-6f);
		assertEquals(0.0f, frontAfter.z() / frontAfter.w(), 1e-6f);
		assertEquals(1.0f, backAfter.z() / backAfter.w(), 1e-6f);
		final Vector4f nearBefore = frontBefore;
		final Vector4f nearAfter = frontAfter;
		assertEquals(nearBefore.x(), nearAfter.x());
		assertEquals(nearBefore.y(), nearAfter.y());
		assertEquals(nearBefore.w(), nearAfter.w());
	}
}
