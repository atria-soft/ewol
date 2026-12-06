#version 400 core

#ifdef GL_ES
precision mediump float;
precision mediump int;
#endif

// The text with its effects (CompositingText.setTextEffects): the same vertices as text.vert, drawn once per
// pass (each shadow, the outline, then the text), each pass moved by its offset.
layout (location = 0) in vec3 in_position;
layout (location = 1) in vec2 in_textureCoords;
layout (location = 3) in vec4 in_colors;
uniform mat4 in_matrixTransformation;
uniform mat4 in_matrixProjection;
uniform mat4 in_matrixView;
// offset of the pass, in pixels (y up)
uniform vec2 u_offset;

varying vec4  io_color;
varying vec2  io_texcoord;
varying vec4  io_patern;
// the place of the fragment where the text is clipped (CompositingText.setClipping), the offset included
varying vec2  io_place;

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
