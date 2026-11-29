"""WCAG contrast for this mod's screens.

    python tools/ui/contrast.py pair 404040 C6C6C6
        the contrast ratio of two colours, and whether it passes for text (4.5:1) and non-text (3:1)
    python tools/ui/contrast.py region shot.png X Y W H [--top N]
        the most common colours in a rectangle of a screenshot, each measured against the most common one
        (usually the background); use it on real tour screenshots, where the pixels are what the player sees
    python tools/ui/contrast.py dyes
        the 16 dye colours (DyeColor.getTextureDiffuseColor in 1.21.1), the inputs for any tinted screen
    python tools/ui/contrast.py palette [DYE]
        ScreenPalette.of for one dye (a name or hex) or all 16: every role, and how each reads
    python tools/ui/contrast.py sweep FG BG [--min N]
        one colour on another across all 16 dyes, worst first, flagging those under N (default 4.5; use 3 for
        icons, bars and outlines). FG and BG are a hex, a palette role (dye, tint, window, slotTint, text,
        cardText, cardDim, barFill, barTrack, slotSprite, buttonTint, field, fieldHint), or a product such as
        8B8B8B*slotSprite: a sprite grey multiplied by a tint, the way Style.blit and setColor draw it.
        Example: python tools/ui/contrast.py sweep 404040 C6C6C6*buttonTint --min 3

palette and sweep mirror client/golem/ScreenPalette.java (float maths included). The Java and its
ScreenPaletteTest are the source of truth: if you change one, change the other.

Screenshots are taken at the GUI scale, so one GUI pixel is several screenshot pixels; colours are unaffected.
Vanilla text with a shadow shows up as two colours: measure the face colour, not the shadow.
"""
import math
import struct
import sys
from collections import Counter

TEXT, NON_TEXT = 4.5, 3.0
DYES = [("white", 0xF9FFFE), ("orange", 0xF9801D), ("magenta", 0xC74EBD), ("light_blue", 0x3AB3DA),
        ("yellow", 0xFED83D), ("lime", 0x80C71F), ("pink", 0xF38BAA), ("gray", 0x474F52),
        ("light_gray", 0x9D9D97), ("cyan", 0x169C9C), ("purple", 0x8932B8), ("blue", 0x3C44AA),
        ("brown", 0x835432), ("green", 0x5E7C16), ("red", 0xB02E26), ("black", 0x1D1D21)]


def channel(v):
    v /= 255
    return v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4


def luminance(rgb):
    r, g, b = rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255
    return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)


def ratio(a, b):
    la, lb = luminance(a), luminance(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)


def verdict(r):
    if r >= TEXT:
        return "ok for text"
    if r >= NON_TEXT:
        return "non-text only"
    return "FAILS"


def parse(hex_str):
    return int(hex_str.strip().lstrip("#").removeprefix("0x")[-6:], 16)


def cmd_pair(args):
    a, b = parse(args[0]), parse(args[1])
    r = ratio(a, b)
    print(f"{a:06X} on {b:06X}: {r:.2f}:1  {verdict(r)}")


def cmd_region(args):
    from PIL import Image
    top = 8
    if "--top" in args:
        i = args.index("--top")
        top = int(args[i + 1])
        args = args[:i] + args[i + 2:]
    path, x, y, w, h = args[0], *map(int, args[1:5])
    img = Image.open(path).convert("RGB").crop((x, y, x + w, y + h))
    raw = img.tobytes()
    counts = Counter(raw[i] << 16 | raw[i + 1] << 8 | raw[i + 2] for i in range(0, len(raw), 3))
    total = sum(counts.values())
    common = counts.most_common(top)
    bg = common[0][0]
    print(f"{w}x{h} at {x},{y}; background (most common) {bg:06X}")
    for c, n in common:
        r = ratio(c, bg)
        print(f"  {c:06X}  {100 * n / total:5.1f}%  {r:5.2f}:1  {'' if c == bg else verdict(r)}")


def cmd_dyes(_):
    for name, rgb in DYES:
        print(f"{name:<11} {rgb:06X}")


# --- a mirror of client/golem/ScreenPalette.java, Java float rounding included
def f32(x):
    return struct.unpack("f", struct.pack("f", x))[0]


def java_round(x):
    return math.floor(x + 0.5)


def blend(a, b, t):
    out = 0
    for shift in (16, 8, 0):
        fa, fb = a >> shift & 255, b >> shift & 255
        out |= java_round(f32(fa + f32(t * (fb - fa)))) << shift
    return out


def mix(color, grey, amount):
    out = 0
    for shift in (16, 8, 0):
        c, g = color >> shift & 255, grey >> shift & 255
        out |= int(f32(c + f32(amount * (g - c)))) << shift
    return out


def multiply(a, b):
    return sum(((a >> s & 255) * (b >> s & 255) // 255) << s for s in (16, 8, 0))


def toward(start, end, bg):
    step = 1 if end > start else -1
    for g in range(start, end + step, step):
        c = g << 16 | g << 8 | g
        if ratio(c, bg) >= TEXT:
            return c
    return end << 16 | end << 8 | end


def readable(bg):
    prefer_light = ratio(0xF0F0F0, bg) > ratio(0x202020, bg)
    dark, light = toward(0x20, 0x00, bg), toward(0xF0, 0xFF, bg)
    dr, lr = ratio(dark, bg) >= TEXT, ratio(light, bg) >= TEXT
    if dr and lr:
        return light if prefer_light else dark
    if dr or lr:
        return dark if dr else light
    return light if ratio(light, bg) > ratio(dark, bg) else dark


def fade(text, bg, minimum):
    low, high = f32(0), f32(1)
    for _ in range(16):
        mid = f32(f32(low + high) / 2)
        if ratio(blend(text, bg, mid), bg) >= minimum:
            low = mid
        else:
            high = mid
    return blend(text, bg, low)


def palette(dye):
    tint = mix(dye, 0xB4B4B4, f32(0.62))
    slot = mix(dye, 0xE6E6E6, f32(0.70))
    window = multiply(0xC6C6C6, tint)
    card_text = readable(slot)
    slot_sprite = until(tint, 0x000000, lambda t: ratio(multiply(0x8B8B8B, t), window) >= 1.9)
    button_tint = until(slot, 0xFFFFFF, lambda t: ratio(multiply(0xC6C6C6, t), 0x4B4B4B) >= 3.0)
    field = multiply(0x6E6E6E, tint)
    return {"dye": dye, "tint": tint, "window": window, "slotTint": slot, "text": readable(window),
            "cardText": card_text, "cardDim": fade(card_text, slot, 4.5), "barFill": card_text,
            "barTrack": fade(card_text, slot, 1.4), "slotSprite": slot_sprite, "buttonTint": button_tint,
            "field": field, "fieldHint": fade(0xFFFFFF, field, 4.5)}


def until(start, end, good):
    for i in range(101):
        c = blend(start, end, f32(i / 100))
        if good(c):
            return c
    return end


def dye_arg(arg):
    named = dict(DYES)
    return [(arg, named[arg])] if arg in named else [(arg, parse(arg))]


def evaluate(expr, roles):
    out = 0xFFFFFF
    for term in expr.split("*"):
        out = multiply(out, roles[term] if term in roles else parse(term))
    return out


def cmd_palette(args):
    pairs = [("text", "window"), ("cardText", "slotTint"), ("cardDim", "slotTint"), ("barFill", "barTrack"),
             ("slotTint", "window"), ("fieldHint", "field")]
    print(f"{'dye':<11} " + " ".join(f"{k:>9}" for k in ("tint", "window", "slotTint", "text", "cardText",
                                                          "cardDim", "barTrack")) + "   "
          + "  ".join(f"{a}/{b}" for a, b in pairs))
    for name, dye in (dye_arg(args[0]) if args else DYES):
        p = palette(dye)
        p["slotFace"] = multiply(0x8B8B8B, p["slotSprite"])
        p["button"] = multiply(0xC6C6C6, p["buttonTint"])
        print(f"{name:<11} " + " ".join(f"   {p[k]:06X}" for k in ("tint", "window", "slotTint", "text", "cardText",
                                                                     "cardDim", "barTrack")) + "   "
              + "  ".join(f"{ratio(p[a], p[b]):{len(a) + len(b) + 1}.2f}" for a, b in pairs)
              + f"   slot face/window {ratio(p['slotFace'], p['window']):.2f}"
              + f"  4B4B4B/button {ratio(0x4B4B4B, p['button']):.2f}")


def cmd_sweep(args):
    minimum = TEXT
    if "--min" in args:
        i = args.index("--min")
        minimum = float(args[i + 1])
        args = args[:i] + args[i + 2:]
    fg, bg = args[0], args[1]
    rows = []
    for name, dye in DYES:
        roles = palette(dye)
        a, b = evaluate(fg, roles), evaluate(bg, roles)
        rows.append((ratio(a, b), name, a, b))
    rows.sort()
    fails = [r for r in rows if r[0] < minimum]
    print(f"{fg} on {bg}: worst {rows[0][0]:.2f}:1 ({rows[0][1]}), best {rows[-1][0]:.2f}:1; "
          f"{len(fails)} of 16 under {minimum}")
    for r, name, a, b in rows:
        print(f"  {name:<11} {a:06X} on {b:06X}  {r:5.2f}:1  {'UNDER' if r < minimum else ''}")


COMMANDS = {"pair": cmd_pair, "region": cmd_region, "dyes": cmd_dyes, "palette": cmd_palette, "sweep": cmd_sweep}

if __name__ == "__main__":
    if len(sys.argv) < 2 or sys.argv[1] not in COMMANDS:
        print(__doc__)
        sys.exit(1)
    COMMANDS[sys.argv[1]](sys.argv[2:])
