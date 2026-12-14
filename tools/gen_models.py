"""
Generates models (assets/nightmarenight/models_spec/<id>.json) and pixel-art textures
(assets/nightmarenight/textures/entity/<id>.png) for every creature.

Model space: pixels, 16 px = 1 block, feet at y = 24, front is -z, right side is -x.
Run:  python3 tools/gen_models.py
Edit a creature function below and re-run to change a model; the Java code never needs to change.
"""
import json
import math
import os
import random
import sys

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "nightmarenight")
SPEC_DIR = os.path.join(ROOT, "models_spec")
TEX_DIR = os.path.join(ROOT, "textures", "entity")
os.makedirs(SPEC_DIR, exist_ok=True)
os.makedirs(TEX_DIR, exist_ok=True)

# ----------------------------------------------------------------------------- palette
MATS = {
    'skin_pale': ((214, 200, 190), 6), 'skin_grey': ((148, 152, 158), 6), 'skin_dead': ((112, 128, 118), 7),
    'skin_tan': ((196, 150, 110), 6),
    'bone': ((226, 220, 200), 5), 'bone_dark': ((170, 160, 140), 6),
    'cloth_white': ((228, 228, 232), 4), 'cloth_red': ((150, 18, 24), 6), 'cloth_black': ((26, 26, 32), 3),
    'cloth_grey': ((88, 88, 96), 5), 'cloth_green': ((50, 90, 60), 6), 'cloth_brown': ((96, 68, 44), 6),
    'cloth_blue': ((46, 70, 130), 5), 'cloth_purple': ((70, 40, 90), 5),
    'hair_black': ((16, 14, 18), 3), 'hair_white': ((235, 235, 240), 4), 'hair_blonde': ((222, 190, 96), 6),
    'fur_black': ((22, 22, 26), 9), 'fur_brown': ((92, 62, 40), 10), 'fur_white': ((236, 232, 226), 8),
    'fur_orange': ((206, 100, 36), 9), 'fur_grey': ((110, 110, 120), 9), 'fur_red': ((160, 30, 30), 9),
    'metal': ((136, 140, 150), 6), 'dark_metal': ((60, 62, 70), 5), 'gold': ((222, 182, 56), 6),
    'wood': ((96, 66, 40), 7), 'straw': ((208, 176, 92), 9),
    'blood': ((112, 10, 12), 8), 'flesh_raw': ((176, 48, 52), 10),
    'stone': ((126, 126, 134), 8), 'stone_blue': ((70, 110, 150), 8),
    'membrane': ((74, 46, 60), 6), 'membrane_moth': ((156, 146, 160), 7),
    'feather_gold': ((224, 170, 40), 8), 'feather_red': ((190, 40, 36), 8),
    'pumpkin': ((232, 124, 22), 7), 'glow': ((130, 210, 255), 4),
    'ghost': ((200, 220, 235), 4), 'ghost_dark': ((70, 80, 110), 5),
    'scale_green': ((60, 160, 110), 6), 'scale_gold': ((220, 180, 60), 6),
    'leather': ((70, 46, 30), 6), 'red_bright': ((225, 40, 40), 3), 'black': ((8, 8, 10), 2),
}


class Creature:
    def __init__(self, cid):
        self.id = cid
        self.parts = []
        self.by = {}

    def part(self, name, pivot, parent=None, rot=None):
        p = {"name": name, "parent": parent, "pivot": [float(v) for v in pivot],
             "rot": [float(v) for v in rot] if rot else None, "boxes": []}
        self.parts.append(p)
        self.by[name] = p
        return p

    def box(self, part, frm, size, mat, grow=0.0, detail=None, pat=None):
        self.by[part]["boxes"].append({
            "from": [float(v) for v in frm], "size": [max(1, int(round(v))) for v in size],
            "mat": mat, "grow": float(grow), "detail": detail, "pat": pat})


# ----------------------------------------------------------------------------- archetypes
def biped(c, skin='skin_pale', cloth='cloth_black', pants='cloth_black', legL=12, torsoH=12, tw=8, td=4,
          hs=8, armL=12, aw=4, lw=4, face='eyes:white', body=None, sleeve=None, hover=0, head=True,
          hd=None, hh=None):
    """Standard two-legged body. Returns (hip_y, shoulder_y)."""
    hip = 24 - hover - legL
    sh = hip - torsoH
    c.part('body', (0, sh, 0))
    c.box('body', (-tw / 2, 0, -td / 2), (tw, torsoH, td), cloth, detail=body)
    if head:
        w = hs
        h = hh or hs
        d = hd or hs
        c.part('head', (0, sh, 0))
        c.box('head', (-w / 2, -h, -d / 2), (w, h, d), skin, detail=face)
    for side, sx in (('right', -1), ('left', 1)):
        c.part(side + '_arm', (sx * (tw / 2 + aw / 2), sh + 2, 0))
        if sleeve:
            c.box(side + '_arm', (-aw / 2, -2, -aw / 2), (aw, armL - 4, aw), sleeve)
            c.box(side + '_arm', (-aw / 2, armL - 6, -aw / 2), (aw, 4, aw), skin)
        else:
            c.box(side + '_arm', (-aw / 2, -2, -aw / 2), (aw, armL, aw), cloth)
        c.part(side + '_leg', (sx * lw / 2, hip, 0))
        c.box(side + '_leg', (-lw / 2, 0, -lw / 2), (lw, legL, lw), pants)
    return hip, sh


def quad(c, body='fur_black', legs=None, bw=8, bh=9, bl=16, legL=9, lw=3, hw=8, hh=8, hl=8,
         headmat=None, face='eyes:red+muzzle', tail_mat=None, tail_len=8, body_detail=None):
    """Four-legged body facing -z. Returns top_y of the body."""
    legs = legs or body
    top = 24 - legL - bh
    c.part('body', (0, top, 0))
    c.box('body', (-bw / 2, 0, -bl / 2), (bw, bh, bl), body, detail=body_detail)
    c.part('head', (0, top + 2, -bl / 2 + 1))
    c.box('head', (-hw / 2, -hh, -hl), (hw, hh, hl), headmat or body, detail=face)
    for nm, sx, sz in (('leg_fr', -1, -1), ('leg_fl', 1, -1), ('leg_br', -1, 1), ('leg_bl', 1, 1)):
        c.part(nm, (sx * (bw / 2 - lw / 2), 24 - legL, sz * (bl / 2 - lw / 2)))
        c.box(nm, (-lw / 2, 0, -lw / 2), (lw, legL, lw), legs)
    if tail_mat:
        c.part('tail', (0, top + 2, bl / 2), rot=(-35, 0, 0))
        c.box('tail', (-1.5, 0, 0), (3, 3, tail_len), tail_mat)
    return top


def wings(c, mat, span, hgt, sh, z=2.5, pat='veins', bx=3):
    c.part('right_wing', (-bx, sh + 1, z))
    c.box('right_wing', (-span, 0, 0), (span, hgt, 1), mat, pat=pat)
    c.part('left_wing', (bx, sh + 1, z))
    c.box('left_wing', (0, 0, 0), (span, hgt, 1), mat, pat=pat)


def hair(c, part, hs, length, mat, sides=True, cap=True, hh=None):
    h = hh or hs
    if cap:
        c.box(part, (-hs / 2, -h, -hs / 2), (hs, 2, hs), mat, grow=0.5)
        c.box(part, (-hs / 2, -h, -hs / 2), (hs, 3, 1), mat, grow=0.5)   # fringe
    c.box(part, (-hs / 2, -h + 1, hs / 2 - 1), (hs, length, 2), mat, grow=0.5)
    if sides:
        c.box(part, (-hs / 2 - 1, -h + 1, -hs / 2 + 2), (2, length - 4, 4), mat, grow=0.3)
        c.box(part, (hs / 2 - 1, -h + 1, -hs / 2 + 2), (2, length - 4, 4), mat, grow=0.3)


def ghost(c, dress='cloth_white', skin='skin_pale', hair_mat='hair_black', hover=3, torsoH=10, hs=8,
          face='eyes:glow', long_hair=14, skirt=18, armL=14, small=False):
    """Floating woman: torso + flared dress, no legs."""
    sh = 24 - hover - skirt - torsoH
    tw = 8 if not small else 6
    c.part('body', (0, sh, 0))
    c.box('body', (-tw / 2, 0, -2), (tw, torsoH, 4), dress, detail='buttons' if not small else None)
    c.box('body', (-tw / 2 - 1, torsoH, -3), (tw + 2, skirt // 3, 6), dress, pat='ragged')
    c.box('body', (-tw / 2 - 2, torsoH + skirt // 3, -4), (tw + 4, skirt // 3, 8), dress, pat='ragged')
    c.box('body', (-tw / 2 - 3, torsoH + 2 * (skirt // 3), -5), (tw + 6, skirt - 2 * (skirt // 3), 10), dress, pat='ragged')
    c.part('head', (0, sh, 0))
    c.box('head', (-hs / 2, -hs, -hs / 2), (hs, hs, hs), skin, detail=face)
    if long_hair:
        hair(c, 'head', hs, long_hair, hair_mat)
    for side, sx in (('right', -1), ('left', 1)):
        c.part(side + '_arm', (sx * (tw / 2 + 1.5), sh + 2, 0))
        c.box(side + '_arm', (-1.5, -2, -1.5), (3, armL - 4, 3), dress, pat='ragged')
        c.box(side + '_arm', (-1.5, armL - 6, -1.5), (3, 4, 3), skin)
    return sh


# ----------------------------------------------------------------------------- NIGHTMARES
def teke_teke(c):
    c.part('body', (0, 14, 0))
    c.box('body', (-4, 0, -2), (8, 8, 4), 'cloth_white', detail='blood', pat='ragged')
    c.box('body', (-4, 8, -2), (8, 2, 4), 'blood', pat='ragged')
    c.part('head', (0, 14, 0))
    c.box('head', (-4, -8, -4), (8, 8, 8), 'skin_pale', detail='eyes:black+grin')
    hair(c, 'head', 8, 16, 'hair_black')
    for side, sx in (('right', -1), ('left', 1)):
        c.part(side + '_arm', (sx * 5.5, 18, 0), rot=(-75, 0, 0))
        c.box(side + '_arm', (-2, 0, -2), (4, 14, 4), 'skin_pale', pat='blood')


def kuchisake_onna(c):
    biped(c, 'skin_pale', 'cloth_red', 'cloth_black', face='eyes:black+mask', sleeve='cloth_red', body='buttons')
    c.box('body', (-4, 12, -2), (8, 8, 4), 'cloth_red', grow=0.5, pat='ragged')
    hair(c, 'head', 8, 22, 'hair_black')
    c.box('right_arm', (-0.5, 10, -10), (1, 2, 10), 'metal')          # giant scissors
    c.box('right_arm', (-0.5, 12, -9), (1, 1, 9), 'metal')


def skinwalker(c):
    biped(c, 'bone', 'fur_brown', 'fur_black', legL=14, torsoH=13, tw=7, td=4, hs=8, armL=16, aw=3, lw=3,
          face='skull', body='ribs')
    c.box('body', (-4.5, -1, -2.5), (9, 5, 5), 'fur_black', pat='fur')           # pelt cloak
    c.part('antler_r', (-2, -8, 0), parent='head', rot=(0, 0, -25))
    c.box('antler_r', (-0.5, -9, -0.5), (1, 9, 1), 'bone')
    c.part('tine_r', (0, -6, 0), parent='antler_r', rot=(0, 0, -40))
    c.box('tine_r', (-0.5, -5, -0.5), (1, 5, 1), 'bone')
    c.part('antler_l', (2, -8, 0), parent='head', rot=(0, 0, 25))
    c.box('antler_l', (-0.5, -9, -0.5), (1, 9, 1), 'bone')
    c.part('tine_l', (0, -6, 0), parent='antler_l', rot=(0, 0, 40))
    c.box('tine_l', (-0.5, -5, -0.5), (1, 5, 1), 'bone')
    for side in ('right', 'left'):
        c.box(side + '_arm', (-1.5, 14, -1.5), (3, 4, 3), 'bone_dark')            # claws


def jersey_devil(c):
    hip, sh = biped(c, 'fur_brown', 'fur_brown', 'fur_brown', legL=11, torsoH=11, tw=7, td=4, armL=11, aw=3,
                    lw=3, body='ribs', head=False)
    for side in ('right', 'left'):
        c.box(side + '_leg', (-1.5, 9, -1.5), (3, 2, 3), 'black', grow=0.2)        # hooves
    c.part('head', (0, sh, 0))
    c.box('head', (-3, -6, -4), (6, 6, 8), 'fur_brown', detail='eyes:red')
    c.box('head', (-2, -4, -9), (4, 4, 5), 'fur_brown', detail='muzzle')           # horse snout
    c.box('head', (-3, -8, 0), (2, 3, 1), 'fur_brown')
    c.box('head', (1, -8, 0), (2, 3, 1), 'fur_brown')
    c.part('horn_r', (-2, -6, -1), parent='head', rot=(-20, 0, -15))
    c.box('horn_r', (-0.5, -6, -0.5), (1, 6, 1), 'bone_dark')
    c.part('horn_l', (2, -6, -1), parent='head', rot=(-20, 0, 15))
    c.box('horn_l', (-0.5, -6, -0.5), (1, 6, 1), 'bone_dark')
    wings(c, 'membrane', 20, 16, sh)
    c.part('tail', (0, hip - 1, 2), rot=(40, 0, 0))
    c.box('tail', (-0.5, 0, 0), (1, 1, 12), 'fur_brown')
    c.box('tail', (-1.5, 0, 11), (3, 1, 3), 'red_bright')


def doppelganger(c):
    biped(c, 'skin_grey', 'cloth_black', 'cloth_black', face='eyes:black+grin', body='tie')
    c.box('head', (-4, -8, -4), (8, 2, 8), 'hair_black', grow=0.4)
    c.box('body', (-2, 0, -2.5), (4, 2, 1), 'cloth_white')


def black_shuck(c):
    top = quad(c, 'fur_black', None, bw=8, bh=9, bl=16, legL=9, lw=3, hw=7, hh=7, hl=8,
               face='eyes:red+muzzle', tail_mat='fur_black', tail_len=8)
    c.box('head', (-3.5, -9, -2), (2, 3, 2), 'fur_black')
    c.box('head', (1.5, -9, -2), (2, 3, 2), 'fur_black')
    c.box('body', (-4.5, 0, -8.5), (9, 3, 2), 'metal', pat='stripes')              # chain collar
    c.box('head', (-2, -3, -9), (4, 2, 3), 'fur_black', detail='muzzle')


def wendigo(c):
    biped(c, 'skin_grey', 'skin_grey', 'fur_black', legL=16, torsoH=14, tw=6, td=4, hs=6, hh=10, hd=6,
          armL=19, aw=3, lw=3, face='skull', body='ribs')
    for side, sx in (('r', -1), ('l', 1)):
        c.part('antler_' + side, (sx * 2, -10, 0), parent='head', rot=(0, 0, sx * 22))
        c.box('antler_' + side, (-0.5, -12, -0.5), (1, 12, 1), 'bone_dark')
        c.part('tine1_' + side, (0, -8, 0), parent='antler_' + side, rot=(0, 0, sx * 40))
        c.box('tine1_' + side, (-0.5, -6, -0.5), (1, 6, 1), 'bone_dark')
        c.part('tine2_' + side, (0, -4, 0), parent='antler_' + side, rot=(0, 0, -sx * 35))
        c.box('tine2_' + side, (-0.5, -5, -0.5), (1, 5, 1), 'bone_dark')
    for side in ('right', 'left'):
        c.box(side + '_arm', (-1.5, 17, -1.5), (3, 5, 3), 'bone_dark')


def slender_man(c):
    biped(c, 'cloth_white', 'cloth_black', 'cloth_black', legL=18, torsoH=15, tw=6, td=3, hs=7, armL=21, aw=3, lw=3,
          face='blank', body='tie')
    for side, sx in (('r', -1), ('l', 1)):
        c.part('tentacle_' + side, (sx * 2, 4, 2), parent='body', rot=(35, 0, sx * 35))
        c.box('tentacle_' + side, (-0.5, 0, -0.5), (1, 16, 1), 'cloth_black')


def la_llorona(c):
    ghost(c, 'cloth_white', 'skin_pale', 'hair_black', hover=3, face='eyes:glow', long_hair=16)
    c.box('head', (-3.5, -4, -4.1), (1, 6, 1), 'glow')       # tear streaks
    c.box('head', (2.5, -4, -4.1), (1, 6, 1), 'glow')


def baba_yaga(c):
    hip, sh = biped(c, 'skin_tan', 'cloth_green', 'cloth_brown', legL=10, torsoH=11, tw=7, td=5, hs=8, armL=11,
                    aw=3, lw=3, face='eyes:yellow+grin', sleeve='cloth_green')
    c.by['body']['rot'] = [14.0, 0.0, 0.0]
    c.box('body', (-4, 11, -2.5), (8, 8, 5), 'cloth_green', grow=0.3, pat='ragged')
    c.box('head', (-1, -3, -6), (2, 4, 2), 'skin_tan')                              # hooked nose
    c.box('head', (-4.5, -9, -4.5), (9, 4, 9), 'cloth_purple')                      # kerchief
    c.box('head', (-4.5, -9, 3), (9, 8, 2), 'cloth_purple')
    c.box('right_arm', (-0.5, -8, -2), (1, 26, 1), 'wood')                          # walking staff


def banshee(c):
    ghost(c, 'ghost', 'ghost', 'hair_white', hover=4, face='eyes:black+grin', long_hair=20, skirt=20)


def krampus(c):
    biped(c, 'fur_brown', 'fur_brown', 'fur_black', legL=13, torsoH=14, tw=10, td=6, hs=9, armL=15, aw=5, lw=5,
          face='eyes:yellow+grin', body='ribs')
    for side, sx in (('r', -1), ('l', 1)):
        c.part('horn_' + side, (sx * 3, -8, 0), parent='head', rot=(-10, 0, sx * 35))
        c.box('horn_' + side, (-1, -9, -1), (2, 9, 2), 'bone_dark')
    c.box('head', (-1, -2, -5), (2, 5, 1), 'red_bright')                            # tongue
    c.box('body', (-5.5, 0, -3.5), (3, 14, 1), 'metal', pat='stripes', grow=0.2)    # chains
    c.box('body', (2.5, 0, -3.5), (3, 14, 1), 'metal', pat='stripes', grow=0.2)
    c.box('body', (-3, 1, 3), (6, 10, 3), 'wood', pat='stripes')                    # birch bundle


def headless_horseman(c):
    hip, sh = biped(c, 'skin_grey', 'cloth_black', 'cloth_black', legL=13, torsoH=13, tw=9, td=5, armL=13, aw=4,
                    lw=4, body='buttons', head=False)
    c.box('body', (-2, -3, -2), (4, 3, 4), 'flesh_raw')                             # neck stump
    c.box('body', (-5, 0, 2.5), (10, 18, 1), 'cloth_red', pat='ragged')             # cape
    c.box('left_arm', (-4, 8, -8), (8, 8, 8), 'pumpkin', detail='jack')             # carried head
    c.box('right_arm', (-0.5, 9, -16), (1, 2, 18), 'metal')                         # sword
    c.box('right_arm', (-2.5, 9, -1), (5, 2, 1), 'gold')


def nuckelavee(c):
    top = quad(c, 'flesh_raw', 'flesh_raw', bw=10, bh=11, bl=20, legL=12, lw=4, hw=6, hh=7, hl=11,
               face='eyes:yellow+grin', tail_mat='black', tail_len=12, body_detail='ribs')
    c.box('body', (-3, -12, -8), (6, 12, 5), 'flesh_raw', detail='ribs')
    c.box('body', (-3, -19, -8), (6, 7, 6), 'flesh_raw', detail='eyes:black+grin')
    c.box('body', (-7, -12, -7), (3, 15, 3), 'flesh_raw')
    c.box('body', (4, -12, -7), (3, 15, 3), 'flesh_raw')


def mothman(c):
    hip, sh = biped(c, 'fur_grey', 'fur_grey', 'fur_grey', legL=13, torsoH=14, tw=9, td=5, armL=14, aw=4, lw=4,
                    body='ribs', head=False)
    c.part('head', (0, sh, 0))
    c.box('head', (-4, -7, -4), (8, 7, 8), 'fur_grey')
    c.box('head', (-3.5, -6, -4.6), (3, 3, 1), 'red_bright')
    c.box('head', (0.5, -6, -4.6), (3, 3, 1), 'red_bright')
    c.box('head', (-3, -10, -1), (1, 3, 1), 'fur_grey')
    c.box('head', (2, -10, -1), (1, 3, 1), 'fur_grey')
    wings(c, 'membrane_moth', 26, 26, sh, bx=4)


def shade(c):
    ghost(c, 'ghost_dark', 'ghost_dark', 'black', hover=2, torsoH=6, hs=6, face='eyes:glow', long_hair=0,
          skirt=9, armL=8, small=True)


# ----------------------------------------------------------------------------- SAVIOURS
def el_silbon(c):
    biped(c, 'bone', 'bone', 'bone_dark', legL=14, torsoH=12, tw=6, td=3, hs=8, armL=15, aw=3, lw=3,
          face='skull', body='ribs')
    c.box('head', (-7, -9, -7), (14, 1, 14), 'straw', pat='fur')                    # straw hat
    c.box('head', (-4, -13, -4), (8, 4, 8), 'straw', pat='fur')
    c.box('body', (-4, 1, 1.5), (8, 11, 5), 'cloth_brown', pat='ragged')            # sack of bones
    c.box('body', (-1, -3, 3), (1, 5, 1), 'bone')
    c.box('body', (2, -2, 4), (1, 4, 1), 'bone')


def kitsune(c):
    quad(c, 'fur_white', 'fur_orange', bw=7, bh=8, bl=14, legL=8, lw=3, hw=7, hh=6, hl=8, headmat='fur_white',
         face='eyes:gold+muzzle', tail_mat='fur_orange', tail_len=12, body_detail='stripe:red_bright')
    c.box('head', (-3.5, -9, -2), (2, 3, 1), 'fur_orange')
    c.box('head', (1.5, -9, -2), (2, 3, 1), 'fur_orange')
    for k in range(1, 9):
        c.part('tail%d' % k, (0, 0, 0), parent='tail', rot=(-10 - 4 * (k % 3), (k - 4.5) * 11, 0))
        c.box('tail%d' % k, (-1.5, 0, 0), (3, 3, 11), 'fur_white' if k % 2 else 'fur_orange')


def domovoi(c):
    biped(c, 'skin_tan', 'cloth_brown', 'cloth_brown', legL=6, torsoH=8, tw=7, td=5, hs=7, armL=8, aw=3, lw=3,
          face='eyes:white', body='belt')
    c.box('head', (-3, -3, -4.5), (6, 7, 1), 'fur_grey', pat='fur')                  # big beard
    c.box('head', (-3.5, -8, -3.5), (7, 2, 7), 'fur_grey', grow=0.4)
    c.box('head', (-3, -5.5, -4), (6, 1, 1), 'fur_grey')
    c.box('right_arm', (-2, 4, -5), (3, 4, 3), 'gold')                              # ember lantern
    c.box('right_arm', (-1.5, 4.5, -4.5), (2, 3, 2), 'red_bright')


def shisa(c):
    quad(c, 'stone', 'stone', bw=10, bh=9, bl=14, legL=7, lw=4, hw=9, hh=9, hl=8, headmat='stone',
         face='eyes:gold+grin', tail_mat='fur_red', tail_len=7)
    c.box('head', (-5.5, -10, -2), (11, 11, 4), 'fur_red', pat='fur', grow=0.3)    # mane
    c.box('head', (-4, -11, -7), (2, 2, 2), 'stone')
    c.box('head', (2, -11, -7), (2, 2, 2), 'stone')
    c.box('body', (-5.5, 0, -7), (11, 2, 3), 'stone_blue')


def garuda(c):
    hip, sh = biped(c, 'feather_gold', 'feather_gold', 'scale_gold', legL=13, torsoH=13, tw=8, td=4, armL=12,
                    aw=3, lw=3, body='ribs', head=False)
    c.part('head', (0, sh, 0))
    c.box('head', (-3.5, -7, -3.5), (7, 7, 7), 'fur_white', detail='eyes:red')
    c.box('head', (-1, -4, -7), (2, 3, 4), 'gold')                                   # beak
    c.box('head', (-3.5, -9, -3.5), (7, 2, 7), 'gold', grow=0.3)                     # crown
    wings(c, 'feather_gold', 28, 22, sh, bx=4)


def valkyrie(c):
    biped(c, 'skin_pale', 'metal', 'cloth_blue', face='eyes:white', sleeve='metal', body='belt')
    c.box('head', (-4, -8, -4), (8, 4, 8), 'metal', grow=0.5)                        # winged helm
    c.box('head', (-8, -8, -1), (4, 2, 1), 'feather_gold')
    c.box('head', (4, -8, -1), (4, 2, 1), 'feather_gold')
    c.box('head', (-1.5, -9, 4), (3, 18, 2), 'hair_blonde')                         # braid
    c.box('right_arm', (-0.5, 9, -18), (1, 1, 28), 'wood')                          # spear
    c.box('right_arm', (-1.5, 8, -22), (3, 3, 5), 'metal')


def anubis(c):
    hip, sh = biped(c, 'fur_black', 'fur_black', 'fur_black', legL=14, torsoH=13, tw=8, td=4, armL=13, aw=3,
                    lw=3, body='ribs', head=False)
    c.box('body', (-4, 13, -2), (8, 7, 4), 'cloth_white', grow=0.4)                  # kilt
    c.box('body', (-5, -1, -3), (10, 3, 6), 'gold')                                  # collar
    c.part('head', (0, sh, 0))
    c.box('head', (-3, -7, -3.5), (6, 7, 7), 'fur_black', detail='eyes:gold')
    c.box('head', (-2, -4, -9), (4, 3, 6), 'fur_black', detail='muzzle')
    c.box('head', (-3, -13, 0), (2, 6, 1), 'fur_black')
    c.box('head', (1, -13, 0), (2, 6, 1), 'fur_black')
    c.box('right_arm', (-0.5, 10, -2), (1, 1, 1), 'gold')
    c.box('right_arm', (-0.5, -10, -1), (1, 24, 1), 'gold')                          # staff


def qilin(c):
    top = quad(c, 'scale_green', 'scale_green', bw=9, bh=10, bl=18, legL=11, lw=3, hw=7, hh=8, hl=10,
               face='eyes:gold+muzzle', tail_mat='fur_orange', tail_len=12, body_detail='stripe:scale_gold')
    c.box('body', (-4.5, 0, -9), (9, 3, 18), 'scale_gold', pat='stripes', grow=0.1)
    c.part('horn', (0, -8, -3), parent='head', rot=(-15, 0, 0))
    c.box('horn', (-0.5, -8, -0.5), (1, 8, 1), 'gold')
    c.box('head', (-3, -10, -1), (2, 3, 1), 'scale_green')
    c.box('head', (1, -10, -1), (2, 3, 1), 'scale_green')
    c.box('head', (-3.5, -9, 1), (7, 3, 6), 'fur_orange', pat='fur')                 # flame mane


CREATURES = {
    'teke_teke': teke_teke, 'kuchisake_onna': kuchisake_onna, 'skinwalker': skinwalker,
    'jersey_devil': jersey_devil, 'doppelganger': doppelganger, 'black_shuck': black_shuck,
    'wendigo': wendigo, 'slender_man': slender_man, 'la_llorona': la_llorona, 'baba_yaga': baba_yaga,
    'banshee': banshee, 'krampus': krampus, 'headless_horseman': headless_horseman,
    'nuckelavee': nuckelavee, 'mothman': mothman, 'shade': shade,
    'el_silbon': el_silbon, 'kitsune': kitsune, 'domovoi': domovoi, 'shisa': shisa, 'garuda': garuda,
    'valkyrie': valkyrie, 'anubis': anubis, 'qilin': qilin,
}


# ----------------------------------------------------------------------------- texture painter
def pack(boxes, tex):
    """Shelf packing of box unwraps. boxes: list of dicts with size. Returns True if everything fits."""
    items = sorted(boxes, key=lambda b: -(b['size'][2] + b['size'][1]))
    x = y = row = 0
    for b in items:
        w, h, d = b['size']
        bw, bh = 2 * d + 2 * w, d + h
        if x + bw > tex:
            x, y, row = 0, y + row, 0
        if y + bh > tex:
            return False
        b['uv'] = [x, y]
        x += bw
        row = max(row, bh)
    return True


def shade_px(rgb, f, noise, rng):
    n = rng.normal(0, noise, 3).mean() if noise else 0
    return tuple(int(max(0, min(255, v * f + n))) for v in rgb)


def put(px, x, y, color):
    if 0 <= x < px.shape[1] and 0 <= y < px.shape[0]:
        px[y, x] = (color[0], color[1], color[2], 255)


def rect(px, x0, y0, w, h, color):
    for yy in range(h):
        for xx in range(w):
            put(px, x0 + xx, y0 + yy, color)


def apply_front_detail(px, x0, y0, w, h, detail, rng):
    for tok in detail.split('+'):
        kind, _, arg = tok.partition(':')
        ey = y0 + int(h * 0.38)
        ew = max(1, w // 4)
        eh = max(1, h // 6)
        ex1 = x0 + max(0, int(w * 0.18))
        ex2 = x0 + w - max(0, int(w * 0.18)) - ew
        if kind == 'eyes':
            col = {'red': (255, 30, 30), 'white': (245, 245, 245), 'black': (4, 4, 6), 'glow': (140, 225, 255),
                   'gold': (255, 205, 60), 'yellow': (255, 235, 70)}.get(arg, (255, 255, 255))
            rect(px, ex1, ey, ew, eh, col)
            rect(px, ex2, ey, ew, eh, col)
            if arg in ('white', 'gold', 'yellow', 'glow'):
                put(px, ex1 + ew // 2, ey, (10, 10, 10))
                put(px, ex2 + ew // 2, ey, (10, 10, 10))
        elif kind == 'grin':
            my = y0 + int(h * 0.74)
            rect(px, x0 + 1, my, max(1, w - 2), 1, (10, 4, 6))
            for tx in range(x0 + 2, x0 + w - 2, 2):
                put(px, tx, my - 1, (240, 240, 235))
                put(px, tx, my + 1, (240, 240, 235))
        elif kind == 'slit':
            rect(px, x0, y0 + int(h * 0.7), w, 1, (170, 10, 15))
        elif kind == 'mask':
            rect(px, x0, y0 + int(h * 0.55), w, h - int(h * 0.55), (235, 235, 240))
        elif kind == 'skull':
            rect(px, ex1, ey, ew + 1, eh + 1, (6, 6, 8))
            rect(px, ex2 - 1, ey, ew + 1, eh + 1, (6, 6, 8))
            put(px, x0 + w // 2, y0 + int(h * 0.62), (30, 26, 24))
            my = y0 + int(h * 0.82)
            for tx in range(x0 + 1, x0 + w - 1):
                put(px, tx, my, (40, 36, 32) if tx % 2 else (235, 230, 215))
        elif kind == 'muzzle':
            ly = y0 + int(h * 0.55)
            for yy in range(ly, y0 + h):
                for xx in range(x0 + 1, x0 + w - 1):
                    r, g, b, _ = px[yy, xx]
                    px[yy, xx] = (min(255, int(r * 1.25) + 12), min(255, int(g * 1.25) + 12), min(255, int(b * 1.25) + 12), 255)
            put(px, x0 + w // 2, ly, (14, 10, 12))
            put(px, x0 + w // 2 - 1, ly, (14, 10, 12))
        elif kind == 'jack':
            rect(px, ex1, ey, ew + 1, eh + 1, (255, 235, 90))
            rect(px, ex2 - 1, ey, ew + 1, eh + 1, (255, 235, 90))
            my = y0 + int(h * 0.7)
            for tx in range(x0 + 1, x0 + w - 1):
                put(px, tx, my + (tx % 2), (255, 235, 90))
        elif kind == 'buttons':
            for yy in range(y0 + 1, y0 + h - 1, 3):
                put(px, x0 + w // 2, yy, (20, 20, 20))
        elif kind == 'ribs':
            for yy in range(y0 + 2, y0 + h - 1, 3):
                rect(px, x0 + 1, yy, max(1, w - 2), 1, (50, 44, 40))
        elif kind == 'tie':
            rect(px, x0 + w // 2 - 0, y0, 1, max(1, h - 2), (150, 15, 20))
            put(px, x0 + w // 2, y0, (150, 15, 20))
        elif kind == 'belt':
            by = y0 + int(h * 0.75)
            rect(px, x0, by, w, 1, (60, 40, 25))
            put(px, x0 + w // 2, by, (222, 182, 56))
        elif kind == 'blood':
            for _ in range(max(3, w * h // 10)):
                put(px, x0 + int(rng.integers(0, w)), y0 + int(rng.integers(0, h)), (125, 10, 12))
        elif kind == 'stripe':
            col = MATS.get(arg, ((200, 40, 40), 0))[0]
            rect(px, x0 + w // 2, y0, 1, h, col)
            if w > 6:
                rect(px, x0 + w // 2 - 1, y0, 1, h, col)


def paint_box(px, b, rng):
    u, v = b['uv']
    w, h, d = b['size']
    base, noise = MATS[b['mat']]
    faces = {'top': (u + d, v, w, d, 1.12), 'bottom': (u + d + w, v, w, d, 0.68),
             'right': (u, v + d, d, h, 0.88), 'front': (u + d, v + d, w, h, 1.0),
             'left': (u + d + w, v + d, d, h, 0.88), 'back': (u + 2 * d + w, v + d, w, h, 0.8)}
    for name, (x0, y0, fw, fh, f) in faces.items():
        for yy in range(fh):
            for xx in range(fw):
                ff = f
                if fw > 3 and fh > 3 and (xx in (0, fw - 1) or yy in (0, fh - 1)):
                    ff *= 0.9
                if b['pat'] == 'stripes' and (xx + yy) % 4 == 0:
                    ff *= 0.72
                if b['pat'] == 'fur' and rng.random() < 0.25:
                    ff *= 0.8
                col = shade_px(base, ff, noise, rng)
                put(px, x0 + xx, y0 + yy, col)
                if b['pat'] == 'veins' and (xx * 3 + yy * 5) % 11 == 0:
                    put(px, x0 + xx, y0 + yy, shade_px(base, 0.55, 0, rng))
                if b['pat'] == 'blood' and rng.random() < 0.08:
                    put(px, x0 + xx, y0 + yy, (125, 10, 12))
                if b['pat'] == 'ragged' and name in ('front', 'back', 'left', 'right') and yy >= fh - 2 and rng.random() < 0.4:
                    px[y0 + yy, x0 + xx] = (0, 0, 0, 0)
    if b['detail']:
        x0, y0, fw, fh, _ = faces['front']
        apply_front_detail(px, x0, y0, fw, fh, b['detail'], rng)


def build(cid, fn):
    c = Creature(cid)
    fn(c)
    boxes = [b for p in c.parts for b in p['boxes']]
    tex = 64
    while not pack(boxes, tex):
        tex *= 2
        if tex > 512:
            raise RuntimeError('texture too large for ' + cid)
    rng = np.random.default_rng(abs(hash(cid)) % (2 ** 32) if False else sum(ord(ch) for ch in cid) * 7919)
    px = np.zeros((tex, tex, 4), dtype=np.uint8)
    for b in boxes:
        paint_box(px, b, rng)
    Image.fromarray(px, 'RGBA').save(os.path.join(TEX_DIR, cid + '.png'))

    spec = {"texW": tex, "texH": tex, "parts": []}
    for p in c.parts:
        entry = {"name": p['name'], "pivot": p['pivot'], "boxes": [
            {"uv": b['uv'], "from": b['from'], "size": b['size'], "grow": b['grow']} for b in p['boxes']]}
        if p['parent']:
            entry["parent"] = p['parent']
        if p['rot']:
            entry["rot"] = p['rot']
        spec["parts"].append(entry)
    with open(os.path.join(SPEC_DIR, cid + '.json'), 'w') as f:
        json.dump(spec, f, indent=1)
    return c


def abs_boxes(c):
    """Absolute (x0,x1,y0,y1,z0,z1,mat) for a rough silhouette preview (rotations ignored)."""
    off = {}
    out = []
    for p in c.parts:
        base = off.get(p['parent'], (0, 0, 0)) if p['parent'] else (0, 0, 0)
        piv = tuple(base[i] + p['pivot'][i] for i in range(3))
        off[p['name']] = piv
        for b in p['boxes']:
            f, s = b['from'], b['size']
            out.append((piv[0] + f[0], piv[0] + f[0] + s[0], piv[1] + f[1], piv[1] + f[1] + s[1],
                        piv[2] + f[2], piv[2] + f[2] + s[2], b['mat']))
    return out


def preview(built):
    S = 4
    cell_w, cell_h = 56 * S, 60 * S
    cols = 6
    rows = (len(built) + cols - 1) // cols
    img = Image.new('RGB', (cols * cell_w, rows * cell_h), (30, 30, 36))
    dr = ImageDraw.Draw(img)
    for i, (cid, c) in enumerate(built):
        ox = (i % cols) * cell_w + cell_w // 2
        oy = (i // cols) * cell_h + cell_h - 8 * S
        dr.line([(ox - 26 * S, oy), (ox + 26 * S, oy)], fill=(70, 70, 80))
        for (x0, x1, y0, y1, z0, z1, mat) in abs_boxes(c):
            col = MATS[mat][0]
            dr.rectangle([ox + x0 * S, oy + (y0 - 24) * S, ox + x1 * S, oy + (y1 - 24) * S], fill=col, outline=(0, 0, 0))
        dr.text((ox - 26 * S, oy - 54 * S), cid, fill=(255, 255, 255))
    img.save(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'preview_front.png'))


if __name__ == '__main__':
    built = []
    for cid, fn in CREATURES.items():
        built.append((cid, build(cid, fn)))
        print('built', cid)
    preview(built)
