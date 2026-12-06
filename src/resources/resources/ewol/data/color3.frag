#version 400 core

#ifdef GL_ES
precision mediump float;
precision mediump int;
#endif

varying vec4 io_color;
// the opacity of what is drawn (an overlay that fades in or out), 1 otherwise
uniform float in_opacity;

void main(void) {
	gl_FragColor = io_color;
	gl_FragColor.a = gl_FragColor.a * in_opacity;
	//gl_FragColor = vec4(1.0,1.0,1.0,1.0);
}
