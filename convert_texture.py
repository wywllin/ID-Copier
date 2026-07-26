import sys
from PIL import Image

def hue_shift_red_to_blue(img_path, out_path):
    img = Image.open(img_path).convert("RGBA")
    pixels = img.load()
    for y in range(img.size[1]):
        for x in range(img.size[0]):
            r, g, b, a = pixels[x, y]
            # Red parts usually have higher R than G and B
            if r > g + 20 and r > b + 20:
                # swap R and B channels to turn red into blue
                pixels[x, y] = (b, g, r, a)
    img.save(out_path)

in_dir = sys.argv[1]
out_dir = sys.argv[2]
import os
for name in ["manager_bot.png", "manager_side.png", "manager_top.png"]:
    hue_shift_red_to_blue(os.path.join(in_dir, name), os.path.join(out_dir, "wireless_" + name))
