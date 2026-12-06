#version 400 core
#ifdef GL_ES
precision mediump float;
precision mediump int;
#endif

// One pass of a text with effects (textEffect.vert). The atlas holds the coverage of each glyph (one channel per
// font mode) with empty room around it (the "pad" of the font): the outline and the blur read in that room.
uniform sampler2D in_texID;
uniform int in_texWidth;
uniform int in_texHeight;
// 0: the text (its vertex colors), 1: the outline, 2: a shadow
uniform int u_kind;
// the width of the outline, in texels (0 for none)
uniform float u_dilate;
// the deviation of the blur of a shadow, in texels (0 for a sharp shadow)
uniform float u_sigma;
// the empty room around each glyph, in texels: no sample goes farther
uniform float u_reach;
// the color of the outline or of the shadow
uniform vec4 u_color;
// the clipping of the text: x0, y0, x1, y1 (the quads are not cut on the CPU: a shadow is moved here)
uniform vec4 u_clip;
// the opacity of what is drawn (an overlay that fades in or out), 1 otherwise
uniform float in_opacity;

varying vec2  io_texcoord;
varying vec4  io_color;
varying vec4  io_patern;
varying vec2  io_place;

float coverage(vec2 uv) {
	return dot(texture2D(in_texID, uv), io_patern);
}

// The coverage of the letters grown by a width: the most of it on rings around the point (16 directions).
float grown(vec2 uv, vec2 texel, float width) {
	float outValue = coverage(uv);
	if (width <= 0.0) {
		return outValue;
	}
	int rings = int(clamp(ceil(width), 1.0, 8.0));
	for (int rrr = 1; rrr <= rings; rrr++) {
		float radius = width * float(rrr) / float(rings);
		for (int iii = 0; iii < 16; iii++) {
			float angle = 0.39269908 * float(iii);
			outValue = max(outValue, coverage(uv + vec2(cos(angle), sin(angle)) * radius * texel));
		}
	}
	return outValue;
}

// The same, cheaper (5 samples): the outline under a blur.
float grownCheap(vec2 uv, vec2 texel, float width) {
	float outValue = coverage(uv);
	if (width <= 0.0) {
		return outValue;
	}
	outValue = max(outValue, coverage(uv + vec2(width, 0.0) * texel));
	outValue = max(outValue, coverage(uv - vec2(width, 0.0) * texel));
	outValue = max(outValue, coverage(uv + vec2(0.0, width) * texel));
	outValue = max(outValue, coverage(uv - vec2(0.0, width) * texel));
	return outValue;
}

// A gaussian blur of the letters (grown by the outline): 9 x 9 samples over 3 deviations.
float blurred(vec2 uv, vec2 texel, float width, float sigma) {
	float range = min(3.0 * sigma, max(1.0, u_reach - width));
	float stepSize = range / 4.0;
	float total = 0.0;
	float weights = 0.0;
	for (int yyy = -4; yyy <= 4; yyy++) {
		for (int xxx = -4; xxx <= 4; xxx++) {
			vec2 delta = vec2(float(xxx), float(yyy)) * stepSize;
			float weight = exp(-dot(delta, delta) / (2.0 * sigma * sigma));
			total += weight * grownCheap(uv + delta * texel, texel, width);
			weights += weight;
		}
	}
	return total / weights;
}

void main(void) {
	if (io_place.x < u_clip.x || io_place.y < u_clip.y || io_place.x > u_clip.z || io_place.y > u_clip.w) {
		discard;
	}
	if (u_kind == 0) {
		gl_FragColor = io_color;
		gl_FragColor.a = gl_FragColor.a * coverage(io_texcoord) * in_opacity;
		return;
	}
	vec2 texel = vec2(1.0 / float(in_texWidth), 1.0 / float(in_texHeight));
	float alphaCoef;
	if (u_kind == 1 || u_sigma <= 0.0) {
		alphaCoef = grown(io_texcoord, texel, u_dilate);
	} else {
		alphaCoef = blurred(io_texcoord, texel, u_dilate, u_sigma);
	}
	gl_FragColor = u_color;
	gl_FragColor.a = gl_FragColor.a * alphaCoef * in_opacity;
}
