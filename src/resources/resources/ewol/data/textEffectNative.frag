#version 450
#extension GL_EXT_terminate_invocation : require

// Native twin of textEffect.frag: one pass of a text with effects. The atlas holds the coverage of each glyph (one channel per font
// mode) with empty room around it (the "pad" of the font): the outline and the blur read in that room. The texture and its sampler are
// set 1, the parameters of the pass the Draw block of set 2 (the same block as the vertex stage's), the opacity the push constants.
// The size of the atlas is read from the texture (textureSize), not passed: it is the size of what is sampled, even on the frame an
// atlas that grew is sent. The samples are taken at level 0 (textureLod: the atlas has no mipmaps, the filter is the same), which keeps
// them out of the derivatives of the loops below. The clipping ends the invocation with terminateInvocation, not discard (the shader
// build takes no discard: glslc turns it into a demote that spirv-cross cannot write back as GLSL).
layout(set = 1, binding = 0) uniform sampler2D in_texID;

layout(set = 2, binding = 0, std140) uniform Draw {
	mat4 in_matrixProjection;
	mat4 in_matrixView;
	vec2 u_offset;
	int u_kind;
	float u_dilate;
	float u_sigma;
	float u_reach;
	vec4 u_color;
	vec4 u_clip;
};

layout(push_constant, std430) uniform Push {
	mat4 in_matrixTransformation;
	float in_opacity;
};

layout(location = 0) in vec4 io_color;
layout(location = 1) in vec2 io_texcoord;
layout(location = 2) in vec4 io_patern;
layout(location = 3) in vec2 io_place;

layout(location = 0) out vec4 out_Color;

float coverage(vec2 uv) {
	return dot(textureLod(in_texID, uv, 0.0), io_patern);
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
		terminateInvocation;
	}
	if (u_kind == 0) {
		out_Color = io_color;
		out_Color.a = out_Color.a * coverage(io_texcoord) * in_opacity;
		return;
	}
	ivec2 size = textureSize(in_texID, 0);
	vec2 texel = vec2(1.0 / float(size.x), 1.0 / float(size.y));
	float alphaCoef;
	if (u_kind == 1 || u_sigma <= 0.0) {
		alphaCoef = grown(io_texcoord, texel, u_dilate);
	} else {
		alphaCoef = blurred(io_texcoord, texel, u_dilate, u_sigma);
	}
	out_Color = u_color;
	out_Color.a = out_Color.a * alphaCoef * in_opacity;
}
