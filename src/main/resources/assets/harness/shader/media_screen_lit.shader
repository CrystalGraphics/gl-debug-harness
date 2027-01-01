// media-screen (CgMediaScreenScene): a film on a surface the world lights.
#domain surface
Material { ShadingModel WorldLit  Faces Both  Fog Off }

Properties {
    _MainTex ("The film", sampler2D) = "black"
}

struct v2f { vec2 uv; };

void vertex(inout CgVertex v, out v2f o) {
    // The mesh's v runs up; a picture's rows run down
    o.uv = vec2(cg_TexCoord0.x, 1.0 - cg_TexCoord0.y);
}

void surface(in v2f i, inout CgSurface s) {
    s.baseColor = texture(_MainTex, i.uv).rgb;
}
