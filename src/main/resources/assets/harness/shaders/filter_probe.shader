// A filter material for the filter-material gate.
#domain ui
Material { Primitive Element  Reach _Reach }

Properties {
    _Mode  ("0: as it is, 1: the inputs as colours, 2: read 10 right and 6 down", float) = 0
    _Reach ("How far past the element it draws", float) = 12
}

void surface(in CgUiInput i, inout CgUiSurface s) {
    if (_Mode > 1.5) {
        s.color = texture(_MainTex, cg_ui_uv_offset(i, vec2(10.0, 6.0)));
    } else if (_Mode > 0.5) {
        s.color = vec4(i.size.x / 255.0, i.size.y / 255.0, i.local.x * 4.0 / 255.0, 1.0);
    }
}
