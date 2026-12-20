#!/usr/bin/env python3
"""
Makes the app's Lottie files from code, so they are our own art, can be remade on any machine and reviewed as a diff:

  anu.json     अनु, the mascot (the same shapes as the drawing it replaced), one named marker per state:
               idle, hello, listen, think, speak, cheer, oops. Each state loops on its own; the app picks one by
               marker name (Anu.kt). The speaking mouth is the group "speak_mouth", which the app scales to the words.
  star.json    a right answer: a star pops in with rays and sparkles (1.2 s, played once).
  trophy.json  a chapter or a goal done: a trophy drops in on a turning burst of light, sparkles round it (2 s).

A designer's file can take the place of anu.json later if it keeps the marker names and the "speak_mouth" group.
Run from android/:  python3 tools/lottie/make_lottie.py   (writes app/src/main/assets/lottie/). No packages needed.
"""
import json
import math
import os

S = 512            # the canvas, in Lottie pixels; every length below is a share of it, as in the drawing
FR = 30            # frames a second

# the brand colours (Brand.kt)
INDIGO = 0x26337A
INDIGO_DEEP = 0x1A2360
BODY_MID = 0x6A3FA0
SAFFRON = 0xD9730D
MARIGOLD = 0xFFB627
LEAF = 0x1E9E6A
CREAM = 0xFFF9F1
PINK = 0xFF7A8A
WHITE = 0xFFFFFF
GOLD_DARK = 0xC77800
GOLD_LIGHT = 0xFFD45C


# ---------------------------------------------------------------- the format, in small pieces

def rgb(c, a=1.0):
    return [((c >> 16) & 255) / 255, ((c >> 8) & 255) / 255, (c & 255) / 255, a]


def px(x, y):
    """A point given as shares of the canvas."""
    return [round(x * S, 2), round(y * S, 2)]


def still(v):
    return {"a": 0, "k": v}


EASE = ({"x": [0.333], "y": [0]}, {"x": [0.667], "y": [1]})      # the usual ease in and out
LINEAR = ({"x": [0.0], "y": [0.0]}, {"x": [1.0], "y": [1.0]})


def keys(pairs, ease=EASE, hold=False):
    """An animated value from (frame, value) pairs; numbers become one-item lists."""
    out = []
    for i, (t, v) in enumerate(pairs):
        k = {"t": t, "s": v if isinstance(v, list) else [v]}
        if i < len(pairs) - 1:
            if hold:
                k["h"] = 1
            else:
                k["o"], k["i"] = ease
        out.append(k)
    return {"a": 1, "k": out}


def tr(p=(0, 0), a=(0, 0), s=None, r=None, o=None):
    """A group's transform. Any part may be a ready animated value (a dict)."""
    def v(x, d):
        return x if isinstance(x, dict) else still(d if x is None else (list(x) if isinstance(x, tuple) else x))
    return {"ty": "tr", "p": v(p, [0, 0]), "a": v(a, [0, 0]), "s": v(s, [100, 100]), "r": v(r, 0),
            "o": v(o, 100), "sk": still(0), "sa": still(0)}


def group(name, items, **t):
    return {"ty": "gr", "nm": name, "it": items + [tr(**t)]}


def ellipse(c, size):
    return {"ty": "el", "p": still(c), "s": still(size), "d": 1}


def rect(c, size, r):
    return {"ty": "rc", "p": still(c), "s": still(size), "r": still(r), "d": 1}


def path(vs, ins=None, outs=None, closed=False):
    n = len(vs)
    return {"ty": "sh", "d": 1, "ks": still({"c": closed, "v": vs, "i": ins or [[0, 0]] * n, "o": outs or [[0, 0]] * n})}


def fill(c, a=100):
    return {"ty": "fl", "c": still(rgb(c)), "o": still(a) if not isinstance(a, dict) else a, "r": 1}


def stroke(c, w, a=100):
    return {"ty": "st", "c": still(rgb(c)), "o": still(a) if not isinstance(a, dict) else a, "w": still(w), "lc": 2, "lj": 2}


def gradient(stops, start, end):
    """A linear gradient fill; stops are (place 0..1, colour)."""
    k = []
    for place, c in stops:
        k += [place] + rgb(c)[:3]
    return {"ty": "gf", "o": still(100), "r": 1, "s": still(start), "e": still(end), "t": 1, "g": {"p": len(stops), "k": still(k)}}


def trim(end, start=None):
    return {"ty": "tm", "s": start if isinstance(start, dict) else still(start or 0), "e": end, "o": still(0), "m": 1}


def arc(c, rx, ry, a0, a1):
    """An open arc of the ellipse round c, from a0 to a1 degrees (y down, as on a Canvas), as one curve."""
    t0, t1 = math.radians(a0), math.radians(a1)
    k = 4 / 3 * math.tan((t1 - t0) / 4)
    def pt(t): return [c[0] + rx * math.cos(t), c[1] + ry * math.sin(t)]
    def d(t): return [-rx * math.sin(t), ry * math.cos(t)]
    p0, p1, d0, d1 = pt(t0), pt(t1), d(t0), d(t1)
    return path([p0, p1], ins=[[0, 0], [-k * d1[0], -k * d1[1]]], outs=[[k * d0[0], k * d0[1]], [0, 0]])


def star4(r):
    """A four-point star round (0, 0): each side curves in towards the middle."""
    vs = [[0, -r], [r, 0], [0, r], [-r, 0]]
    h = [[-2 / 3 * x, -2 / 3 * y] for x, y in vs]
    return path(vs, ins=h, outs=h, closed=True)


def star5(r_out, r_in):
    vs = []
    for i in range(10):
        a = math.radians(-90 + 36 * i)
        r = r_out if i % 2 == 0 else r_in
        vs.append([round(r * math.cos(a), 2), round(r * math.sin(a), 2)])
    return path(vs, closed=True)


def line(a, b):
    return path([a, b])


class Comp:
    def __init__(self, name, frames):
        self.name, self.frames, self.layers, self.markers, self.n = name, frames, [], [], 0

    def layer(self, name, shapes, ip, op, parent=None, null=False, **t):
        """Adds a layer under the ones already added (the first added is drawn on top). Returns its index."""
        self.n += 1
        ks = tr(**t)
        del ks["ty"], ks["sk"], ks["sa"]
        lay = {"ddd": 0, "ind": self.n, "ty": 3 if null else 4, "nm": name, "sr": 1, "ks": ks, "ao": 0,
               "ip": ip, "op": op, "st": 0, "bm": 0}
        if not null:
            lay["shapes"] = shapes
        if parent:
            lay["parent"] = parent
        self.layers.append(lay)
        return self.n

    def json(self):
        d = {"v": "5.7.4", "fr": FR, "ip": 0, "op": self.frames, "w": S, "h": S, "nm": self.name, "ddd": 0,
             "assets": [], "layers": self.layers}
        if self.markers:
            d["markers"] = self.markers
        return d


def wave(t0, n, lo, hi, cycles=1):
    """A value that swings lo → hi → lo, [cycles] times in n frames, starting at lo (eased, so it moves like a sine)."""
    pairs = []
    for i in range(2 * cycles + 1):
        pairs.append((t0 + round(i * n / (2 * cycles)), hi if i % 2 else lo))
    return pairs


# ---------------------------------------------------------------- अनु

# (state, frames). cheer is one jump (0.9 s); the others loop every 2.4 s.
STATES = [("idle", 72), ("hello", 72), ("listen", 72), ("think", 72), ("speak", 72), ("cheer", 27), ("oops", 72)]

INK = INDIGO_DEEP
M = (0.5, 0.6)      # the mouth's middle


def mouth_shapes(state, t0, n):
    """The mouth for one state, as shapes in comp space."""
    m = px(*M)
    if state == "cheer":
        # an open happy mouth (a D on its back) with the tongue
        x, y = m
        w, top, ctl = 0.07 * S, -0.01 * S, 0.12 * S
        c1 = [2 / 3 * w, 2 / 3 * (ctl - top)]
        d = path([[x - w, y + top], [x + w, y + top]], ins=[[0, 0], [-c1[0], c1[1]]], outs=[[c1[0], c1[1]], [0, 0]], closed=True)
        return [group("tongue", [ellipse([x, y + 0.04 * S], [0.05 * S, 0.05 * S]), fill(PINK)]),
                group("mouth", [d, fill(INK)])]
    if state == "think":
        return [group("mouth", [ellipse(px(0.53, 0.61), [0.036 * S, 0.036 * S]), stroke(INK, 0.016 * S)])]
    if state == "oops":
        return [group("mouth", [arc(px(0.5, 0.64), 0.05 * S, 0.03 * S, 200, 340), stroke(INK, 0.02 * S)])]
    if state == "speak":
        # one open mouth, scaled: sx, sy below give the drawing's width and height for an opening u (0..1)
        def scale(u): return [round((0.09 + 0.03 * u) / 0.12 * 100, 1), round((0.025 + 0.075 * u) / 0.1 * 100, 1)]
        opens = [0.15, 0.8, 0.3, 0.7, 0.2, 0.9, 0.25, 0.6, 0.15, 0.85, 0.3, 0.75, 0.15]
        step = n / (len(opens) - 1)
        s = keys([(t0 + round(i * step), scale(u)) for i, u in enumerate(opens)])
        return [group("speak_mouth", [
            group("tongue", [ellipse([m[0], m[1] + 0.024 * S], [0.0672 * S, 0.038 * S]), fill(PINK)]),
            group("open", [ellipse(m, [0.12 * S, 0.1 * S]), fill(INK)]),
        ], p=m, a=m, s=s)]
    # a smile
    return [group("mouth", [arc(px(0.5, 0.6), 0.06 * S, 0.04 * S, 20, 160), stroke(INK, 0.022 * S)])]


def eyes(state, t0, n):
    look = {"think": (0.015, -0.02), "oops": (0, 0.01), "listen": (0.02, 0)}.get(state, (0, 0))
    out = []
    for ex in (0.41, 0.59):
        c = px(ex + look[0], 0.47 + look[1])
        r = 0.045 * S
        if state == "cheer":
            # eyes shut in a smile
            out.append(group("eye", [arc([c[0], c[1] + 0.4 * r], r, r, 200, 340), stroke(INK, 0.022 * S)]))
            continue
        # a blink near the end of each loop; hello blinks twice, quickly, like a wink to the child
        b = t0 + n - 14
        bk = [(t0, [100, 100]), (b, [100, 100]), (b + 2, [100, 12]), (b + 4, [100, 100])]
        if state == "hello":
            bk += [(b + 6, [100, 100]), (b + 8, [100, 12]), (b + 10, [100, 100])]
        blink = keys(bk, ease=LINEAR)
        # idle and hello: the eyes look to one side, then the other, then back at the child
        if state in ("idle", "hello"):
            d = 0.012 * S
            at = lambda dx: [round(c[0] + dx, 1), c[1]]
            look_k = keys([(t0, at(0)), (t0 + 8, at(-d)), (t0 + 24, at(-d)), (t0 + 32, at(d)), (t0 + 46, at(d)),
                           (t0 + 52, at(0)), (t0 + n, at(0))])
        else:
            look_k = c
        out.append(group("eye", [
            group("shine", [ellipse([c[0] + 0.25 * r, c[1] - 0.35 * r], [0.64 * r, 0.64 * r]), fill(WHITE)]),
            group("ball", [ellipse(c, [1.6 * r, 2 * r]), fill(INK)]),
        ], p=look_k, a=c, s=blink))
    return out


def arm(name, shoulder, rot):
    """An arm hanging from [shoulder], turned by [rot] (Lottie degrees, clockwise)."""
    hand = [shoulder[0], shoulder[1] + 0.15 * S]
    return group(name, [
        group("hand", [ellipse(hand, [0.08 * S, 0.08 * S]), fill(INK)]),
        group("limb", [line(shoulder, hand), stroke(INK, 0.05 * S)]),
    ], p=shoulder, a=shoulder, r=rot)


def arm_angles(state, t0, n):
    """(left, right) arm angles as animated values. The drawing measured angles from straight down, positive to the
    right; Lottie turns clockwise, so the left arm is +la and the right one -ra."""
    def L(pairs): return keys([(t, v) for t, v in pairs])
    def R(pairs): return keys([(t, -v) for t, v in pairs])
    if state == "hello":
        return L([(t0, 30), (t0 + n, 30)]), R(wave(t0, n, 165, 115, cycles=2))
    if state == "listen":
        # the right hand cupped near the ear, nodding a little
        return L(wave(t0, n, 25, 29)), R(wave(t0, n, 160, 154))
    if state == "think":
        return L([(t0, 25), (t0 + n, 25)]), R(wave(t0, n, 120, 126))
    if state == "speak":
        return L(wave(t0, n, 22, 30)), R(wave(t0, n, 45, 75, cycles=2))
    if state == "cheer":
        return L(wave(t0, n, 140, 160)), R(wave(t0, n, 160, 140))
    if state == "oops":
        # scratching the head
        return L([(t0, 25), (t0 + n, 25)]), R(wave(t0, n, 160, 148, cycles=3))
    return L(wave(t0, n, 21, 29)), R(wave(t0, n, 29, 21))


def anu_state(c, state, t0, n):
    ip, op = t0, t0 + n
    pivot = px(0.5, 0.85)

    # the whole body bobs and leans on one invisible rig, squashing a little as it goes down and stretching as it
    # comes up (a soft, breathing body); a cheer crouches first, jumps, and squashes as it lands
    if state == "cheer":
        dy = keys([(t0, 0), (t0 + 4, 0.012 * S), (t0 + n // 2, -0.10 * S), (t0 + n - 4, 0.012 * S), (t0 + n, 0)])
        sq = keys([(t0, [100, 100]), (t0 + 4, [110, 88]), (t0 + 8, [95, 107]), (t0 + n // 2, [98, 103]),
                   (t0 + n - 4, [108, 91]), (t0 + n, [100, 100])])
    else:
        cycles = 2 if state == "speak" else 1          # talking bounces a little quicker
        bob = wave(t0, n, 0.015 * S, -0.015 * S, cycles)
        dy = keys(bob)
        sq = keys([(t, [103, 97] if v > 0 else [98, 102]) for t, v in bob])
    py = {"a": 1, "k": [dict(k, s=[pivot[0], pivot[1] + k["s"][0]]) for k in dy["k"]]}
    tilt = {"oops": wave(t0, n, -6, -5), "think": wave(t0, n, 4, 5), "listen": wave(t0, n, 5, 2)}.get(state, wave(t0, n, 2, -2))
    rig = c.layer(f"{state} rig", None, ip, op, null=True, p=py, a=pivot, r=keys(tilt), s=sq)

    # around the body, on top: thinking dots, cheering sparks, or the sound coming in while listening
    around = []
    if state == "think":
        third = n // 3
        for i in range(3):
            on = [(t0, 100 if i == 0 else 35)]
            for j in range(1, 3):
                on.append((t0 + j * third, 100 if j == i else 35))
            on.append((t0 + n, 100 if i == 0 else 35))
            r = (0.022 + 0.006 * i) * S
            around.append(group(f"dot{i}", [ellipse(px(0.8 + 0.06 * i, 0.2 - 0.05 * i), [2 * r, 2 * r]), fill(INDIGO)],
                                o=keys(on, hold=True)))
    if state == "cheer":
        for i in range(5):
            a = 2 * math.pi * i / 5 - math.pi / 2
            at = px(0.5 + 0.44 * math.cos(a), 0.46 + 0.4 * math.sin(a))
            big, small = 100, 60
            k0 = small + (big - small) * (0.5 + 0.5 * math.sin(2 * math.pi * i / 5))
            sc = keys([(t0, [k0, k0]), (t0 + n // 2, [big + small - k0] * 2), (t0 + n, [k0, k0])])
            around.append(group(f"spark{i}", [star4(0.045 * S), fill(MARIGOLD)], p=at, s=sc))
    if state == "listen":
        ear = px(0.83, 0.40)
        for i, r in enumerate((0.05, 0.09, 0.13)):
            # the outer ring lights first, then the inner ones: sound arriving at the hand
            peak = t0 + (2 - i) * 8
            op_k = keys([(t0, 100 if i == 2 else 25), (peak, 100), (peak + 16, 25), (t0 + n, 100 if i == 2 else 25)]) \
                if i != 2 else keys([(t0, 100), (t0 + 16, 25), (t0 + 48, 25), (t0 + n, 100)])
            around.append(group(f"wave{i}", [arc(ear, r * S, r * S, -40, 40), stroke(LEAF, 0.02 * S)], o=op_k))
    if around:
        c.layer(f"{state} around", around, ip, op)

    # pink cheeks in every mood (C100); they glow stronger and a little bigger while अनु talks, says hello or cheers
    warm = state in ("speak", "hello", "cheer")
    cheeks = []
    for cx in (0.34, 0.66):
        cc = px(cx, 0.56)
        cheeks.append(group("cheek", [ellipse(cc, [0.07 * S, 0.07 * S]), fill(PINK, 45 if warm else 35)],
                            p=cc, a=cc, s=keys([(t, [v, v]) for t, v in wave(t0, n, 100, 115, 2)]) if warm else None))
    face = eyes(state, t0, n) + mouth_shapes(state, t0, n) + [group("cheeks", cheeks)]
    c.layer(f"{state} face", face, ip, op, parent=rig)
    c.layer(f"{state} plate", [group("plate", [rect(px(0.5, 0.53), px(0.46, 0.38), 0.18 * S), fill(CREAM)])], ip, op, parent=rig)
    c.layer(f"{state} body", [
        group("light", [ellipse(px(0.39, 0.31), px(0.26, 0.14)), fill(WHITE, 16)]),
        group("tile", [rect(px(0.5, 0.51), px(0.6, 0.62), 0.22 * S),
                       gradient([(0, INDIGO), (0.5, BODY_MID), (1, SAFFRON)], px(0.2, 0.2), px(0.8, 0.82))]),
    ], ip, op, parent=rig)
    base, top = px(0.5, 0.22), px(0.5, 0.11)
    c.layer(f"{state} sprout", [group("sprout", [
        # each leaf flutters on its own, a little out of step with the stem
        group("leaf2", [ellipse([top[0] + 0.05 * S, top[1]], px(0.1, 0.06)), fill(LEAF, 85)], p=top, a=top,
              r=keys(wave(t0, n, 30, 40, 2))),
        group("leaf1", [ellipse([top[0] - 0.065 * S, top[1]], px(0.13, 0.07)), fill(LEAF)], p=top, a=top,
              r=keys(wave(t0, n, -35, -27, 2))),
        group("stem", [line(base, top), stroke(LEAF, 0.025 * S)]),
    ], p=base, a=base, r=keys(wave(t0, n, -6, 6)))], ip, op, parent=rig)
    la, ra = arm_angles(state, t0, n)
    c.layer(f"{state} arms", [arm("arm_r", px(0.76, 0.55), ra), arm("arm_l", px(0.24, 0.55), la)], ip, op, parent=rig)
    c.layer(f"{state} feet", [group("feet", [ellipse(px(0.40, 0.835), px(0.14, 0.07)), ellipse(px(0.60, 0.835), px(0.14, 0.07)),
                                            fill(INK)])], ip, op, parent=rig)

    # the floor shadow stays on the floor: smaller and fainter while अनु is in the air
    sh_c = px(0.5, 0.915)
    if state == "cheer":
        s = keys([(t0, [100, 100]), (t0 + n // 2, [70, 100]), (t0 + n, [100, 100])])
        o = keys([(t0, 16), (t0 + n // 2, 11), (t0 + n, 16)])
    else:
        s, o = [100, 100], 16
    c.layer(f"{state} shadow", [group("shadow", [ellipse(sh_c, px(0.48, 0.06)), fill(0x000000)], p=sh_c, a=sh_c, s=s, o=o)], ip, op)


def make_anu():
    total = sum(n for _, n in STATES)
    c = Comp("anu", total)
    t0 = 0
    for state, n in STATES:
        anu_state(c, state, t0, n)
        # the clip ends one frame early, so a loop never shows the next state's first frame
        c.markers.append({"tm": t0, "cm": state, "dr": n - 1})
        t0 += n
    return c.json()


# ---------------------------------------------------------------- effects

def make_star():
    n = 36
    c = Comp("star", n)
    mid = px(0.5, 0.5)
    fade = keys([(0, 100), (26, 100), (n, 0)])
    # small sparkles that twinkle round the star
    sp = []
    for i in range(6):
        a = 2 * math.pi * i / 6 + 0.4
        at = px(0.5 + 0.36 * math.cos(a), 0.5 + 0.36 * math.sin(a))
        t = 6 + i * 2
        sp.append(group(f"twinkle{i}", [star4(0.035 * S), fill(MARIGOLD if i % 2 else WHITE)], p=at,
                        s=keys([(0, [0, 0]), (t, [0, 0]), (t + 5, [110, 110]), (t + 12, [0, 0]), (n, [0, 0])])))
    c.layer("twinkles", sp, 0, n, o=fade)
    c.layer("star", [group("star", [
        group("shine", [ellipse(px(0.44, 0.42), px(0.08, 0.05)), fill(WHITE, 70)], r=-30),
        group("face", [star5(0.2 * S, 0.09 * S), {"ty": "rd", "nm": "round", "r": still(0.03 * S)},
                       gradient([(0, GOLD_LIGHT), (1, SAFFRON)], px(0.5, 0.3), px(0.5, 0.7))]),
        group("edge", [star5(0.2 * S, 0.09 * S), {"ty": "rd", "nm": "round", "r": still(0.03 * S)}, stroke(GOLD_DARK, 0.018 * S)]),
    ], p=mid, a=[0, 0], s=keys([(0, [0, 0]), (8, [120, 120]), (13, [94, 94]), (17, [100, 100]), (n, [100, 100])]),
        r=keys([(0, -40), (12, 0), (n, 0)]))], 0, n, o=fade)
    # rays that shoot out once
    rays = []
    for i in range(8):
        a = 2 * math.pi * i / 8
        p0 = [mid[0] + 0.24 * S * math.cos(a), mid[1] + 0.24 * S * math.sin(a)]
        p1 = [mid[0] + 0.42 * S * math.cos(a), mid[1] + 0.42 * S * math.sin(a)]
        rays.append(group(f"ray{i}", [line(p0, p1), stroke(MARIGOLD, 0.022 * S)]))
    rays.append(trim(keys([(3, 0), (12, 100), (n, 100)]), keys([(3, 0), (10, 0), (20, 100), (n, 100)])))
    c.layer("rays", rays, 0, n)
    return c.json()


def make_trophy():
    n = 60
    c = Comp("trophy", n)
    # sparkles in front
    sp = []
    for i, (x, y, t) in enumerate([(0.24, 0.3, 14), (0.78, 0.26, 20), (0.82, 0.6, 26), (0.2, 0.62, 32), (0.5, 0.12, 38)]):
        sp.append(group(f"sparkle{i}", [star4(0.04 * S), fill(WHITE if i % 2 else MARIGOLD)], p=px(x, y),
                        s=keys([(0, [0, 0]), (t, [0, 0]), (t + 6, [120, 120]), (t + 14, [0, 0]), (n, [0, 0])]),
                        r=keys([(t, 0), (t + 14, 90)])))
    c.layer("sparkles", sp, 0, n)

    # the trophy drops in, squashes on landing and settles
    cup = []
    gold = gradient([(0, GOLD_LIGHT), (0.55, MARIGOLD), (1, GOLD_DARK)], px(0.32, 0.2), px(0.68, 0.6))
    cup.append(group("star", [star5(0.06 * S, 0.026 * S), fill(WHITE, 90)], p=px(0.5, 0.36)))
    cup.append(group("shine", [ellipse(px(0.41, 0.31), px(0.05, 0.14)), fill(WHITE, 45)], r=-12))
    # the bowl: a straight rim, then round sides down to a point at the stem
    bowl = path([px(0.31, 0.2), px(0.69, 0.2), px(0.5, 0.56)],
                ins=[[0, 0.2 * S], [0, 0], [0.19 * S, 0]], outs=[[0, 0], [0, 0.2 * S], [-0.19 * S, 0]], closed=True)
    cup.append(group("bowl", [bowl, gold]))
    cup.append(group("rim", [rect(px(0.5, 0.2), px(0.42, 0.04), 0.02 * S), fill(GOLD_DARK)]))
    cup.append(group("handles", [arc(px(0.31, 0.3), 0.08 * S, 0.08 * S, 90, 270), arc(px(0.69, 0.3), 0.08 * S, 0.08 * S, -90, 90),
                                 stroke(GOLD_DARK, 0.03 * S)]))
    cup.append(group("stem", [rect(px(0.5, 0.62), px(0.06, 0.1), 0.01 * S), fill(GOLD_DARK)]))
    cup.append(group("plinth", [rect(px(0.5, 0.72), px(0.3, 0.06), 0.015 * S), fill(MARIGOLD)]))
    cup.append(group("base", [rect(px(0.5, 0.8), px(0.4, 0.11), 0.03 * S), fill(INDIGO)]))
    cup.append(group("plate", [rect(px(0.5, 0.8), px(0.2, 0.04), 0.01 * S), fill(MARIGOLD)]))
    foot = px(0.5, 0.855)
    drop = keys([(0, [foot[0], foot[1] - 0.6 * S]), (10, [foot[0], foot[1]]), (n, [foot[0], foot[1]])],
                ease=({"x": [0.5], "y": [0]}, {"x": [0.9], "y": [1]}))
    squash = keys([(0, [90, 110]), (10, [118, 84]), (15, [94, 106]), (20, [102, 98]), (25, [100, 100]), (n, [100, 100])])
    c.layer("trophy", cup, 0, n, p=drop, a=foot, s=squash)

    # a slowly turning burst of light behind
    rays = []
    for i in range(12):
        a0 = 2 * math.pi * i / 12
        w = math.pi / 30
        pts = [[0, 0], [0.5 * S * math.cos(a0 - w), 0.5 * S * math.sin(a0 - w)], [0.5 * S * math.cos(a0 + w), 0.5 * S * math.sin(a0 + w)]]
        rays.append(path(pts, closed=True))
    rays.append(fill(MARIGOLD, 30))
    mid = px(0.5, 0.42)
    c.layer("light", [group("burst", rays, p=mid, r=keys([(0, 0), (n, 60)], ease=LINEAR),
                            s=keys([(0, [0, 0]), (12, [0, 0]), (24, [100, 100]), (n, [100, 100])]))], 0, n)
    return c.json()


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    out = os.path.join(here, "..", "..", "app", "src", "main", "assets", "lottie")
    os.makedirs(out, exist_ok=True)
    for name, make in (("anu", make_anu), ("star", make_star), ("trophy", make_trophy)):
        with open(os.path.join(out, name + ".json"), "w") as f:
            json.dump(make(), f, separators=(",", ":"))
        print(name, os.path.getsize(os.path.join(out, name + ".json")), "bytes")


if __name__ == "__main__":
    main()
