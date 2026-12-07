#version 450

// Native twin of color3.frag: the colour of the vertex, its alpha multiplied by the opacity of what is drawn (an overlay that fades in
// or out, 1 otherwise). The push constants are the ones of the vertex stage.
layout(push_constant, std430) uniform Push {
	mat4 in_matrixTransformation;
	float in_opacity;
};

layout(location = 0) in vec4 io_color;

layout(location = 0) out vec4 out_Color;

void main(void) {
	out_Color = io_color;
	out_Color.a = out_Color.a * in_opacity;
}
