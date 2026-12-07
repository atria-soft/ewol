#version 450

// Native twin of text.vert, the program of the texts of ewol (lot R4.2e of gale/doc/RENDER_R4_EWOL.md, UiText): the same arithmetic and
// the same product as color3Native.vert and the legacy program, in the same order (projection, view, transformation, never
// premultiplied). The projection (depth in [0, 1], ClipSpace) and the view are the Draw block of set 2, written once for each scope of a
// widget; the transformation of the compositing and the opacity of the overlay (1 for what does not fade) are the push constants (68
// bytes). The atlas of the fonts holds four styles, one in each channel (normal in the alpha, italic, bold and bold italic in R, G, B):
// the integer part of the x of the texture coordinates picks the channel, its fraction is the place in the atlas.
layout(set = 2, binding = 0, std140) uniform Draw {
	mat4 in_matrixProjection;
	mat4 in_matrixView;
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

void main(void) {
	gl_Position = in_matrixProjection * in_matrixView * in_matrixTransformation * vec4(in_position, 1.0);
	io_color = in_colors;
	if (in_textureCoords.x < 1.0) {
		// normal font
		io_patern = vec4(0.0, 0.0, 0.0, 1.0);
	} else if (in_textureCoords.x < 2.0) {
		// italic font
		io_patern = vec4(1.0, 0.0, 0.0, 0.0);
	} else if (in_textureCoords.x < 3.0) {
		// bold font
		io_patern = vec4(0.0, 1.0, 0.0, 0.0);
	} else {
		// bold italic font
		io_patern = vec4(0.0, 0.0, 1.0, 0.0);
	}
	io_texcoord = mod(in_textureCoords, 1.0);
}
