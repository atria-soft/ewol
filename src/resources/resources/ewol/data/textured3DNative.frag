#version 450

// Native twin of textured3D.frag: the texel (set 1, the texture and the sampler of its resource) multiplied by the colour of the
// vertex, the alpha multiplied by the opacity of what is drawn (an overlay that fades in or out, 1 otherwise). The push constants are
// the ones of the vertex stage.
layout(set = 1, binding = 0) uniform sampler2D in_texID;

layout(push_constant, std430) uniform Push {
	mat4 in_matrixTransformation;
	float in_opacity;
};

layout(location = 0) in vec4 io_color;
layout(location = 1) in vec2 io_texcoord;

layout(location = 0) out vec4 out_Color;

void main(void) {
	vec4 map = texture(in_texID, io_texcoord);
	out_Color = map * io_color;
	out_Color.a = out_Color.a * in_opacity;
}
