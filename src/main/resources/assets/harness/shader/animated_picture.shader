// animated-pictures (CgAnimatedPicturesScene): a picture's frame for now, a quad at custom.xy of size custom.zw.
#domain global
Material { ColorSpace sRGB  Queue Geometry  Media On }

RenderState {
    Blend SRC_ALPHA ONE_MINUS_SRC_ALPHA
    DepthTest ALWAYS
    DepthWrite OFF
    Cull OFF
}

Properties {
    _Picture ("The picture", sampler2DArray) = "black"
}

struct v2f {
    vec2 uv;
};

void vertex(out v2f o) {
    o.uv = CG_VERTEX_CORNER;
    gl_Position = CG_MATRIX_MVP * vec4(CG_OBJECT_CUSTOM0.xy + CG_VERTEX_CORNER * CG_OBJECT_CUSTOM0.zw, 0.0, 1.0);
}

void fragment(in v2f i, out vec4 fragColor) {
    fragColor = texture(_Picture, vec3(i.uv, CG_IMAGE_FRAME(_Picture)));
}
