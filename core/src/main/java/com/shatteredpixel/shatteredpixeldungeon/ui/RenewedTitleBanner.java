/*
 * Independent Renewed title composition. GPL-3.0-or-later.
 * Uses the approved original Renewed wordmark and existing fire animation assets.
 */
package com.shatteredpixel.shatteredpixeldungeon.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.shatteredpixel.shatteredpixeldungeon.effects.Fireball;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.watabou.gltextures.SmartTexture;
import com.watabou.gltextures.TextureCache;
import com.watabou.glwrap.Texture;
import com.watabou.noosa.Image;
import com.watabou.noosa.ui.Component;

public final class RenewedTitleBanner extends Component {
    private final Fireball leftFlame, rightFlame;
    private final Image logo;

    public RenewedTitleBanner(boolean landscape, int availableWidth) {
        int w = Math.max(1, Math.min(availableWidth - 6, landscape ? 416 : 236));
        SmartTexture fire = warmFire(landscape);
        leftFlame = new Fireball(false, fire);
        rightFlame = new Fireball(true, fire);
        // The game ships the original 24-frame short and tall fireball atlases.
        // Preserve their geometry, native scale, mirroring and animation.
        add(leftFlame);
        add(rightFlame);
        // The approved serif wordmark has a two-line landscape and a three-line
        // portrait arrangement. Both are native low-resolution transparent artwork.
        logo = new Image(landscape ? "interfaces/renewed-title-landscape.png"
                : "interfaces/renewed-title-portrait.png");
        float clearWidth = Math.max(48, w - 2 * (leftFlame.width()-15));
        logo.scale.set(Math.min(2f, clearWidth/logo.width()));
        add(logo);
        setSize(w, Math.max(leftFlame.height()+2, logo.height()+8));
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
        if (logo == null) return;
        logo.x = x+(width-logo.width())/2;
        logo.y = y+(height-logo.height())/2;
        leftFlame.x = x;
        leftFlame.y = y+height-leftFlame.height();
        rightFlame.x = x+width-rightFlame.width();
        rightFlame.y = y+height-rightFlame.height();
        PixelScene.align(logo);
        PixelScene.align(leftFlame);
        PixelScene.align(rightFlame);
    }
}
