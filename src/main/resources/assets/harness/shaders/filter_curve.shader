// Not a filter's primitive: the gate checks it is left out.
#domain ui
Material { Primitive Curve }

void surface(in CgUiInput i, inout CgUiSurface s) {
    s.color = vec4(1.0, 0.0, 1.0, 1.0);
}
