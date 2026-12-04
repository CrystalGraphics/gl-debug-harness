// animated-pictures (CgAnimatedPicturesScene): the world's quad of a picture's frame for now.
#domain surface
Material { BlendMode Translucent  ShadingModel Unlit  Faces Both  Fog Off }

Properties {
    _Picture ("The picture", sampler2DArray) = "black"
}

struct v2f { vec2 uv; };

void vertex(inout CgVertex v, out v2f o) {
    // The mesh's v runs up; a picture's rows run down
    o.uv = vec2(cg_TexCoord0.x, 1.0 - cg_TexCoord0.y);
}

void surface(in v2f i, inout CgSurface s) {
    vec4 c = texture(_Picture, vec3(i.uv, CG_IMAGE_FRAME(_Picture)));
    s.emissive = c.rgb;
    s.opacity = c.a;
}
