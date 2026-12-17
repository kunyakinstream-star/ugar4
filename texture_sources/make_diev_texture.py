# Собирает textures/entity/diev.png (64x128): скин сверху, а под ним карточки ножа и розочки.
from PIL import Image
import os
here = os.path.dirname(os.path.abspath(__file__))
out = os.path.join(here, "..", "src", "main", "resources", "assets", "ugar", "textures", "entity", "diev.png")
skin = Image.open(os.path.join(here, "diev_skin.png")).convert("RGBA")
knife = Image.open(os.path.join(here, "knife.png")).convert("RGBA")
rose = Image.open(os.path.join(here, "rose.png")).convert("RGBA")
canvas = Image.new("RGBA", (64, 128), (0, 0, 0, 0))
canvas.paste(skin.crop((0, 0, 64, 64)), (0, 0))
def card(img, v):
    # коробка 16x16x6: front=(6,v+6), back=(28,v+6) (зеркально); грани-края оставляем прозрачными
    canvas.paste(img, (6, v + 6))
    canvas.paste(img.transpose(Image.FLIP_LEFT_RIGHT), (28, v + 6))
card(knife, 64)
card(rose, 88)
os.makedirs(os.path.dirname(out), exist_ok=True)
canvas.save(out)
print("saved", out)
