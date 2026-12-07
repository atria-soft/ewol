#version 450

// Native twin of color3.vert, the program of the shapes of ewol (lot R4.2c of gale/doc/RENDER_R4_EWOL.md, UiShapes): the same
// arithmetic and the same product, in the same order (projection, view, transformation, never premultiplied: another order moves the
// last bits and so the edges). The projection (depth in [0, 1], ClipSpace) and the view are the Draw block of set 2, written once for
// each scope of a widget; the transformation of the compositing and the opacity of the overlay (1 for what does not fade) are the push
// constants (68 bytes).
layout(set = 2, binding = 0, std140) uniform Draw {
	mat4 in_matrixProjection;
	mat4 in_matrixView;
};

layout(push_constant, std430) uniform Push {
	mat4 in_matrixTransformation;
	float in_opacity;
};

layout(location = 0) in vec3 in_position;
layout(location = 3) in vec4 in_colors;

layout(location = 0) out vec4 io_color;

void main(void) {
	gl_Position = in_matrixProjection * in_matrixView * in_matrixTransformation * vec4(in_position, 1.0);
	io_color = in_colors;
}
