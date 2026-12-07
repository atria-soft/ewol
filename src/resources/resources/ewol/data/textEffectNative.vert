#version 450

// Native twin of textEffect.vert (lot R4.2e of gale/doc/RENDER_R4_EWOL.md, UiText): the vertices of the text drawn once per pass (each
// shadow, the outline, then the text), each pass moved by its offset. The Draw block of set 2 holds what a pass changes: the
// projection (depth in [0, 1], ClipSpace) and the view of the scope of the widget, then the parameters of the pass (read by the
// fragment stage too); the transformation of the compositing and the opacity are the push constants. The product is the one of
// textNative.vert, in the same order.
layout(set = 2, binding = 0, std140) uniform Draw {
	mat4 in_matrixProjection;
	mat4 in_matrixView;
	// offset of the pass, in pixels (y up)
	vec2 u_offset;
	// 0: the text (its vertex colours), 1: the outline, 2: a shadow
	int u_kind;
	// the width of the outline, in texels (0 for none)
	float u_dilate;
	// the deviation of the blur of a shadow, in texels (0 for a sharp shadow)
	float u_sigma;
	// the empty room around each glyph, in texels: no sample goes farther
	float u_reach;
	// the colour of the outline or of the shadow
	vec4 u_color;
	// the clipping of the text: x0, y0, x1, y1 (the quads are not cut on the CPU: a shadow is moved here)
	vec4 u_clip;
};

layout(push_constant, std430) uniform Push {
	mat4 in_matrixTransformation;
	float in_opacity;
};

layout(location = 0) in vec3 in_position;
layout(location = 1) in vec2 in_textureCoords;
layout(location = 3) in vec4 in_colors;

layout(location = 0) out vec4 io_color;
layout(location = 1) out vec2 io_texcoord;
layout(location = 2) out vec4 io_patern;
// the place of the fragment where the text is clipped (CompositingText.setClipping), the offset included
layout(location = 3) out vec2 io_place;

void main(void) {
	io_place = in_position.xy + u_offset;
	gl_Position = in_matrixProjection * in_matrixView * in_matrixTransformation
			* vec4(in_position.xy + u_offset, in_position.z, 1.0);
	io_color = in_colors;
	if (in_textureCoords.x < 1.0) {
		io_patern = vec4(0.0, 0.0, 0.0, 1.0);
	} else if (in_textureCoords.x < 2.0) {
		io_patern = vec4(1.0, 0.0, 0.0, 0.0);
	} else if (in_textureCoords.x < 3.0) {
		io_patern = vec4(0.0, 1.0, 0.0, 0.0);
	} else {
		io_patern = vec4(0.0, 0.0, 1.0, 0.0);
	}
	io_texcoord = mod(in_textureCoords, 1.0);
}
