// animated-pictures (CgAnimatedPicturesScene): a 4x4 quad at custom.xy showing _Texel of the frame at custom.z seconds.
#domain global
Material { ColorSpace sRGB  Queue Geometry  Media On }

RenderState {
    Blend ONE ZERO
    DepthTest ALWAYS
    DepthWrite OFF
    Cull OFF
}

Properties {
    _Picture ("The picture", sampler2DArray) = "black"
    _Texel   ("The texel", int) = 0
}

struct v2f {
    float time;
};

void vertex(out v2f o) {
    o.time = CG_OBJECT_CUSTOM0.z;
    gl_Position = CG_MATRIX_MVP * vec4(CG_OBJECT_CUSTOM0.xy + CG_VERTEX_CORNER * 4.0, 0.0, 1.0);
}

void fragment(in v2f i, out vec4 fragColor) {
    ivec2 at = ivec2(_Texel % 256, _Texel / 256);
    fragColor = texelFetch(_Picture, ivec3(at, int(CG_IMAGE_FRAME_AT(_Picture, i.time) + 0.5)), 0);
}
