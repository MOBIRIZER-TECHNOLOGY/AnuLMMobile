"""Writes the अनु launcher icon, splash icon and mark (option D) as Android vectors, drawn from the same shapes as
Anu.kt (the mascot): the body tile with its indigo-purple-saffron gradient, the cream face, eyes, cheeks, smile and
the sprout. Run from the repo root:  python3 docs/branding/make_anu_icon.py"""
import os
RES = "android/app/src/main/res/drawable"
INDIGO, MID, SAFFRON, DEEP, LEAF, MARI, CREAM = "#FF26337A", "#FF6A3FA0", "#FFD9730D", "#FF1A2360", "#FF1E9E6A", "#FFFFB627", "#FFFFF9F1"
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- {what}. Made by docs/branding/make_anu_icon.py: edit that and run it again rather than this file. -->\n' \
       '<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"\n' \
       '    android:width="{w}dp" android:height="{w}dp" android:viewportWidth="108" android:viewportHeight="108">\n'

def rr(x, y, w, h, r):  # a rounded rectangle path
    return (f"M{x+r},{y}H{x+w-r}A{r},{r} 0 0,1 {x+w},{y+r}V{y+h-r}A{r},{r} 0 0,1 {x+w-r},{y+h}"
            f"H{x+r}A{r},{r} 0 0,1 {x},{y+h-r}V{y+r}A{r},{r} 0 0,1 {x+r},{y}Z")
def circ(cx, cy, r): return f"M{cx-r},{cy}A{r},{r} 0 1,0 {cx+r},{cy}A{r},{r} 0 1,0 {cx-r},{cy}Z"
def oval(cx, cy, rx, ry): return f"M{cx-rx},{cy}A{rx},{ry} 0 1,0 {cx+rx},{cy}A{rx},{ry} 0 1,0 {cx-rx},{cy}Z"
def fill(d, c): return f'    <path android:pathData="{d}" android:fillColor="{c}"/>\n'
def grad(d, stops, x0, y0, x1, y1):
    items = "".join(f'                <item android:offset="{o}" android:color="{c}"/>\n' for o, c in stops)
    return (f'    <path android:pathData="{d}">\n        <aapt:attr name="android:fillColor">\n'
            f'            <gradient android:type="linear" android:startX="{x0}" android:startY="{y0}" android:endX="{x1}" android:endY="{y1}">\n'
            f'{items}            </gradient>\n        </aapt:attr>\n    </path>\n')
def stroke(d, c, w): return f'    <path android:pathData="{d}" android:strokeColor="{c}" android:strokeWidth="{w}" android:strokeLineCap="round" android:fillColor="#00000000"/>\n'

def anu(ox=0, oy=0, k=1.0, mono=False):
    """अनु inside the 66 dp safe circle of a 108 grid (centre 54,56)."""
    X = lambda v: round(ox + v * k, 2)
    Y = lambda v: round(oy + v * k, 2)
    K = lambda v: round(v * k, 2)
    out = ""
    ink = "#FFFFFFFF" if mono else DEEP
    # sprout: stem and two leaves
    out += stroke(f"M{X(54)},{Y(36)}Q{X(53)},{Y(30)} {X(55)},{Y(25)}", "#FFFFFFFF" if mono else LEAF, K(2.6))
    out += fill(f"M{X(55)},{Y(25)}C{X(49)},{Y(20)} {X(42)},{Y(22)} {X(40)},{Y(27)}C{X(46)},{Y(30)} {X(52)},{Y(29)} {X(55)},{Y(25)}Z", "#FFFFFFFF" if mono else LEAF)
    out += fill(f"M{X(55)},{Y(25)}C{X(59)},{Y(19)} {X(66)},{Y(19)} {X(69)},{Y(23)}C{X(64)},{Y(27)} {X(59)},{Y(27)} {X(55)},{Y(25)}Z", "#FFFFFFFF" if mono else "#FF35B97F")
    body = rr(X(31), Y(35), K(46), K(46), K(16))
    if mono:
        # one colour: the body as an outline, the eyes and smile filled, so the face still reads when themed
        out += stroke(body, "#FFFFFFFF", K(3.2))
        for ex in (47.5, 60.5): out += fill(oval(X(ex), Y(56), K(2.9), K(3.6)), "#FFFFFFFF")
        out += stroke(f"M{X(49.5)},{Y(62.5)}Q{X(54)},{Y(67)} {X(58.5)},{Y(62.5)}", "#FFFFFFFF", K(2.4))
        return out
    out += grad(body, [(0, INDIGO), (0.55, MID), (1, SAFFRON)], X(31), Y(35), X(77), Y(81))
    out += fill(oval(X(43), Y(42), K(9), K(4.5)), "#29FFFFFF")          # gloss
    out += fill(rr(X(38), Y(45), K(32), K(27), K(12)), CREAM)            # face
    for ex in (47.5, 60.5):
        out += fill(oval(X(ex), Y(56), K(2.9), K(3.6)), ink)
        out += fill(circ(X(ex + 1), Y(54.6), K(1.1)), "#FFFFFFFF")
    out += fill(circ(X(42.5), Y(62), K(2.6)), "#8CFFB627")               # cheeks
    out += fill(circ(X(65.5), Y(62), K(2.6)), "#8CFFB627")
    out += stroke(f"M{X(49.5)},{Y(62.5)}Q{X(54)},{Y(67)} {X(58.5)},{Y(62.5)}", ink, K(2.1))   # smile
    # a spark at the top right: the "LM" part, learning
    out += fill(f"M{X(76)},{Y(28)}Q{X(76.8)},{Y(32.2)} {X(81)},{Y(33)}Q{X(76.8)},{Y(33.8)} {X(76)},{Y(38)}Q{X(75.2)},{Y(33.8)} {X(71)},{Y(33)}Q{X(75.2)},{Y(32.2)} {X(76)},{Y(28)}Z", MARI)
    return out

def write(name, what, body, w=108):
    with open(os.path.join(RES, name), "w") as f:
        f.write(HEAD.format(what=what, w=w) + body + "</vector>\n")

# background: warm light, so the indigo-saffron body stands out on any wallpaper
write("ic_launcher_option_d_background.xml", "Launcher icon option D (अनु): background layer",
      grad("M0,0H108V108H0Z", [(0, "#FFFFF4DC"), (1, "#FFFFD889")], 0, 0, 108, 108))
write("ic_launcher_option_d_foreground.xml", "Launcher icon option D (अनु): foreground layer, inside the 66 dp safe circle", anu())
write("ic_launcher_option_d_monochrome.xml", "Launcher icon option D (अनु): one-colour layer for themed icons", anu(mono=True))
# splash icon (Android 12+: drawn inside a 160 dp circle of 240): अनु a little larger
write("ic_splash_option_d.xml", "System splash icon option D (अनु)", anu(-8, -9, 1.15))
write("ic_anu_mark_option_d.xml", "अनु mark option D, for notifications-free places (in-app badges)", anu(-16, -18, 1.3))
print("written")
