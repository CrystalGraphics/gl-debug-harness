// Its texture over the whole box: what scene-capture draws into a render target.
#domain ui
Material { Primitive Element }

void surface(in CgUiInput i, inout CgUiSurface s) {
    s.color = texture(_MainTex, i.uv);
}
