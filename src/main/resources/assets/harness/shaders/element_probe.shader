// What an Element material is handed, written as colours for the box-shadow gate to read back.
#domain ui
Material { Primitive Element }

Properties {
    _Mode ("0: black, 1: the box's inputs, 2: a shadow's", float) = 0
}

void surface(in CgUiInput i, inout CgUiSurface s) {
    if (_Mode < 0.5) {
        s.color = vec4(0.0, 0.0, 0.0, 1.0);
    } else if (_Mode < 1.5) {
        s.color = vec4(i.size.x / 255.0, i.local.x / 255.0, cg_ui_corner_radius(i) / 255.0, 1.0);
    } else {
        s.color = vec4(i.distance.x * 8.0 / 255.0, i.distance.z * 32.0 / 255.0, i.size.x / 255.0, 1.0);
    }
    s.premultiplied = true;
}
