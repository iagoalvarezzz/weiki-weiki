"""Genera el icono de weiki-weiki como una sola silueta (huecos incluidos).

Requiere: pip install shapely fonttools
  python3 tools/make_icon.py svg comparativa.svg      -> las variantes, con máscaras y en pequeño
  python3 tools/make_icon.py xml G app/src/main/res/drawable
                                                       -> ic_launcher_foreground.xml (la G es la actual)
Tras regenerar, cambia fillColor a @color/ink y copia el pathData a ic_stat_alarm.xml."""
import sys, math
from shapely.geometry import Point, LineString, Polygon, MultiPolygon, box
from shapely.affinity import rotate, scale, translate
from shapely.ops import unary_union
from fontTools.ttLib import TTFont
from fontTools.pens.basePen import BasePen

Y, K = "#FFE500", "#0D0D0D"
import os
FONT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "font", "unbounded_black.ttf")

def circ(cx, cy, r): return Point(cx, cy).buffer(r, quad_segs=48)
def ell(cx, cy, rx, ry): return translate(scale(Point(0, 0).buffer(1, quad_segs=48), rx, ry), cx, cy)
def line(pts, w): return LineString(pts).buffer(w / 2, quad_segs=24)

class FlatPen(BasePen):
    def __init__(s, gs): super().__init__(gs); s.rings = []; s.cur = []
    def _moveTo(s, p): s.cur = [p]
    def _lineTo(s, p): s.cur.append(p)
    def _curveToOne(s, a, b, c):
        p0 = s.cur[-1]
        for i in range(1, 17):
            t = i / 16; u = 1 - t
            s.cur.append(tuple(u**3*p0[k] + 3*u*u*t*a[k] + 3*u*t*t*b[k] + t**3*c[k] for k in (0, 1)))
    def _qCurveToOne(s, a, b):
        p0 = s.cur[-1]
        for i in range(1, 13):
            t = i / 12; u = 1 - t
            s.cur.append(tuple(u*u*p0[k] + 2*u*t*a[k] + t*t*b[k] for k in (0, 1)))
    def _closePath(s): s.rings.append(s.cur); s.cur = []
    _endPath = _closePath

def text_geom(txt):
    f = TTFont(FONT); gs = f.getGlyphSet(); cm = f.getBestCmap(); x = 0; parts = []
    for ch in txt:
        g = cm[ord(ch)]; pen = FlatPen(gs); gs[g].draw(pen)
        polys = [Polygon([(px + x, -py) for px, py in r]) for r in pen.rings if len(r) > 2]
        # Regla par-impar: XOR de todos los anillos.
        acc = Polygon()
        for p in polys: acc = acc.symmetric_difference(p.buffer(0))
        parts.append(acc); x += f["hmtx"][g][0]
    return unary_union(parts)

def fit(g, radius=32.0, c=(54, 54)):
    """Centra la silueta y la escala para que ningún punto quede a más de `radius` del centro
    (zona segura de 66 dp: lo que se ve con cualquier máscara)."""
    minx, miny, maxx, maxy = g.bounds
    g = translate(g, c[0] - (minx + maxx) / 2, c[1] - (miny + maxy) / 2)
    pts = []
    for p in (g.geoms if hasattr(g, "geoms") else [g]): pts += list(p.exterior.coords)
    far = max(math.hypot(x - c[0], y - c[1]) for x, y in pts)
    return scale(g, radius / far, radius / far, origin=c)

def clock(face, bells="round", shake=False, knob=False):
    cx, cy, R = 54, 58, 24
    gap = circ(cx, cy, R + 3.2)
    parts = [circ(cx, cy, R)]
    if bells == "classic":
        parts.append(unary_union([circ(34.5, 36.5, 10.5), circ(73.5, 36.5, 10.5)]).difference(gap))
    elif bells == "round":  # dos círculos pequeños separados del cuerpo
        for sx in (-1, 1):
            a = math.radians(42) * sx
            d = R + 3.2 + 7
            parts.append(circ(cx + d * math.sin(a), cy - d * math.cos(a), 7))
    elif bells == "arcs":  # dos arcos gruesos que siguen el círculo
        for sx in (-1, 1):
            pts = [(cx + (R + 6.5) * math.sin(math.radians(t) * sx), cy - (R + 6.5) * math.cos(math.radians(t)))
                   for t in range(22, 63, 2)]
            parts.append(line(pts, 6))
    if knob:
        parts.append(circ(cx, cy - R - 5.6, 3.4))
    parts.append(unary_union([line([(41.5, 75.5), (36, 82.5)], 7.5), line([(66.5, 75.5), (72, 82.5)], 7.5)]))
    g = unary_union(parts)
    if face == "hands":
        holes = unary_union([line([(cx, cy), (cx, cy - 13)], 6.5), line([(cx, cy), (cx + 9, cy + 5)], 6.5)])
    else:  # cara de susto
        holes = unary_union([ell(cx - 7.8, cy - 5.5, 3.6, 5.0), ell(cx + 7.8, cy - 5.5, 3.6, 5.0),
                             ell(cx, cy + 8.5, 5.6, 7.0)])
    g = rotate(g.difference(holes), -12, origin=(cx, cy))
    if shake:
        g = unary_union([g, line([(20.5, 47.5), (14.5, 45)], 5), line([(19.5, 58), (13, 58.5)], 5),
                         line([(87.5, 47.5), (93.5, 45)], 5), line([(88.5, 58), (95, 58.5)], 5)])
    return g

V = {
    "B": dict(g=lambda: fit(clock("face", "classic", shake=True, knob=True), radius=32), bg=Y, fg=K,
              name="versión anterior"),
    "E": dict(g=lambda: fit(clock("face", "none"), radius=30), bg=Y, fg=K, name="sin campanas"),
    "F": dict(g=lambda: fit(clock("face", "round"), radius=30), bg=Y, fg=K, name="campanas redondas"),
    "G": dict(g=lambda: fit(clock("face", "arcs"), radius=30), bg=Y, fg=K, name="campanas en arco"),
}

def path_d(g, prec=2):
    out = []
    for p in (g.geoms if hasattr(g, "geoms") else [g]):
        for ring in [p.exterior, *p.interiors]:
            cs = list(ring.coords)[:-1]
            out.append("M" + " L".join(f"{x:.{prec}f},{y:.{prec}f}" for x, y in cs) + " Z")
    return " ".join(out)

if __name__ == "__main__":
    if sys.argv[1] == "svg":
        cells = ""; n = len(V)
        for i, (k, v) in enumerate(V.items()):
            d = path_d(v["g"]()); x = i * 250
            def icon(tx, ty, s, clip, fg=v["fg"], bg=v["bg"]):
                return (f'<g transform="translate({tx},{ty}) scale({s})"><clipPath id="c{k}{tx}{ty}">{clip}</clipPath>'
                        f'<g clip-path="url(#c{k}{tx}{ty})"><rect width="108" height="108" fill="{bg}"/>'
                        f'<path d="{d}" fill="{fg}" fill-rule="evenodd"/></g></g>')
            circle = '<circle cx="54" cy="54" r="36"/>'; sq = '<rect x="18" y="18" width="72" height="72" rx="22"/>'
            cells += icon(x - 20, -20, 3, circle) + icon(x - 20, 200, 3, sq)
            # tamaño real aprox. en pantalla (48 dp a 2x = 96 px visibles)
            cells += icon(x + 10, 430, 1.33, circle) + icon(x + 120, 430, 1.33, sq)
            # icono temático (monocromo) de Android 13
            cells += icon(x + 10, 560, 1.33, circle, fg="#D8E6C8", bg="#2E3A24")
            cells += f'<text x="{x+10}" y="720" font-size="18" font-family="sans-serif">{k}: {v["name"]}</text>'
        open(sys.argv[2], "w").write(f'<svg xmlns="http://www.w3.org/2000/svg" width="{250*n}" height="740">'
                                     f'<rect width="100%" height="100%" fill="#f2f2f2"/>'
                                     f'<rect y="420" width="100%" height="270" fill="#6d7f8f"/>{cells}</svg>')
    else:
        k, out = sys.argv[2], sys.argv[3]; v = V[k]
        open(out + "/ic_launcher_foreground.xml", "w").write(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            f'<!-- Icono de weiki-weiki ({v["name"]}). Una sola silueta: los huecos dejan ver el fondo.\n'
            '     Generado; cabe en la zona segura de 66 dp. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp"\n    android:height="108dp"\n'
            '    android:viewportWidth="108"\n    android:viewportHeight="108">\n'
            f'    <path\n        android:fillColor="{v["fg"]}"\n        android:fillType="evenOdd"\n'
            f'        android:pathData="{path_d(v["g"]().simplify(0.03), 2)}" />\n</vector>\n')
