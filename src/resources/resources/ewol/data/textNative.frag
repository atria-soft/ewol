#version 450

// Native twin of text.frag: the coverage of the glyph (the channel of the style, picked by the vertex shader) multiplied into the alpha
// of the colour of the vertex, then by the opacity of what is drawn (an overlay that fades in or out, 1 otherwise). The texture and its
// sampler are set 1; the push constants are the ones of the vertex stage.
layout(set = 1, binding = 0) uniform sampler2D in_texID;

layout(push_constant, std430) uniform Push {
	mat4 in_matrixTransformation;
	float in_opacity;
};

layout(location = 0) in vec4 io_color;
layout(location = 1) in vec2 io_texcoord;
layout(location = 2) in vec4 io_patern;

layout(location = 0) out vec4 out_Color;

void main(void) {
	out_Color = io_color;
	vec4 map = texture(in_texID, io_texcoord);
	float alphaCoef = dot(map, io_patern);
	out_Color.a = out_Color.a * alphaCoef * in_opacity;
}
