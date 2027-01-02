/*
 * Independent Renewed title composition. GPL-3.0-or-later.
 * Uses the project's existing pixel font and fire animation assets.
 */
package com.shatteredpixel.shatteredpixeldungeon.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.shatteredpixel.shatteredpixeldungeon.effects.Fireball;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.watabou.gltextures.SmartTexture;
import com.watabou.gltextures.TextureCache;
import com.watabou.glwrap.Texture;
import com.watabou.noosa.BitmapText;
import com.watabou.noosa.ui.Component;

public final class RenewedTitleBanner extends Component {
    private final Fireball leftFlame, rightFlame;
    private final BitmapText top, bottom, topShadow, bottomShadow;

    public RenewedTitleBanner(boolean landscape, int availableWidth) {
        int w = Math.min(availableWidth, landscape ? 260 : 174);
        SmartTexture fire = warmFire(landscape);
        leftFlame = new Fireball(false, fire);
        rightFlame = new Fireball(true, fire);
        // The game ships the original 24-frame short and tall fireball atlases.
        // Preserve their geometry, native scale, mirroring and animation.
        add(leftFlame);
        add(rightFlame);
        topShadow = text("RENEWED", 0x48202A);
        bottomShadow = text("PIXEL DUNGEON", 0x48202A);
        top = text("RENEWED", 0xF4D69A);
        bottom = text("PIXEL DUNGEON", 0xE2BD83);
        float center = Math.max(48, w - 2 * (int)leftFlame.width() + 12);
        float topScale = Math.max(1, Math.min(3, (float)Math.floor(center / top.width())));
        float bottomScale = Math.max(1, Math.min(2, (float)Math.floor(center / bottom.width())));
        top.scale.set(topScale);
        topShadow.scale.set(topScale);
        bottom.scale.set(bottomScale);
        bottomShadow.scale.set(bottomScale);
        add(topShadow);
        add(bottomShadow);
        add(top);
        add(bottom);
        setSize(w, Math.max(leftFlame.height()+2, top.height()+bottom.height()+10));
    }

    private static BitmapText text(String label, int color) {
        BitmapText text = new BitmapText(label, PixelScene.pixelFont);
        text.measure();
        text.hardlight(color);
        return text;
    }

    // Recolour only the source RGB pixels. Alpha, atlas dimensions and UVs remain identical.
    private static SmartTexture warmFire(boolean landscape) {
        String key = "renewed-title-red-fire-" + (landscape ? "tall" : "short");
        if (TextureCache.contains(key)) return TextureCache.get(key);
        Pixmap original = TextureCache.get(landscape ?
                "effects/fireball-tall.png" : "effects/fireball-short.png").bitmap;
        SmartTexture out = TextureCache.create(key, original.getWidth(), original.getHeight());
        out.filter(Texture.NEAREST, Texture.NEAREST);
        Pixmap target = out.bitmap;
        target.setBlending(Pixmap.Blending.None);
        for (int y=0; y<original.getHeight(); y++) {
            for (int x=0; x<original.getWidth(); x++) {
                int rgba = original.getPixel(x,y);
                int alpha = rgba & 255;
                if (alpha == 0) continue;
                int intensity = rgba >>> 24;
                int rgb = intensity < 160
                        ? interpolate(0x8F1029, 0xFA4A20, intensity / 160f)
                        : interpolate(0xFA4A20, 0xFFE8BA, (intensity-160)/95f);
                target.drawPixel(x,y,(rgb << 8) | alpha);
            }
        }
        return out;
    }

    private static int interpolate(int a, int b, float t) {
        int r = Math.round(((a >>> 16)&255)*(1-t)+((b >>> 16)&255)*t);
        int g = Math.round(((a >>> 8)&255)*(1-t)+((b >>> 8)&255)*t);
        int b2 = Math.round((a&255)*(1-t)+(b&255)*t);
        return (r<<16)|(g<<8)|b2;
    }

    @Override protected void layout() {
        if (top == null) return;
        float topY = y+(height-top.height()-bottom.height()-3)/2;
        top.x = x+(width-top.width())/2;
        top.y = topY;
        bottom.x = x+(width-bottom.width())/2;
        bottom.y = topY+top.height()+3;
        leftFlame.x = x;
        leftFlame.y = y+height-leftFlame.height();
        rightFlame.x = x+width-rightFlame.width();
        rightFlame.y = y+height-rightFlame.height();
        PixelScene.align(top);
        PixelScene.align(bottom);
        PixelScene.align(leftFlame);
        PixelScene.align(rightFlame);
        topShadow.x = top.x+1;
        topShadow.y = top.y+1;
        bottomShadow.x = bottom.x+1;
        bottomShadow.y = bottom.y+1;
    }
}
