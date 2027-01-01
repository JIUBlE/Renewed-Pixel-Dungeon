/*
 * Renewed Pixel Dungeon, derived from Shattered Pixel Dungeon.
 * Licensed under the GNU General Public License, version 3 or later.
 */
package com.shatteredpixel.shatteredpixeldungeon.ui;

import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.watabou.noosa.Image;
import com.watabou.noosa.ui.Component;

/** Shared, localized project branding for the title and welcome scenes. */
public final class RenewedTitleHeader extends Component {
    private final Image emblem;
    private final RenderedTextBlock label;
    private final boolean horizontal;
    private final int iconSize;

    public RenewedTitleHeader(boolean landscape, int availableWidth) {
        horizontal = landscape;
        iconSize = landscape ? 36 : 48;
        emblem = new Image("interfaces/renewed_icon.png");
        emblem.scale.set(iconSize / 64f);
        add(emblem);
        label = PixelScene.renderTextBlock(Messages.get(TitleScene.class, "brand_name"), 12);
        label.maxWidth(Math.max(32, availableWidth - (horizontal ? iconSize + 12 : 12)));
        label.align(RenderedTextBlock.CENTER_ALIGN);
        label.hardlight(0xFFD17A);
        add(label);
        setSize(horizontal ? iconSize + 6 + label.width() : Math.max(iconSize, label.width()),
                horizontal ? Math.max(iconSize, label.height()) : iconSize + 5 + label.height());
    }

    @Override
    protected void layout() {
        if (emblem == null || label == null) return;
        if (horizontal) {
            emblem.x = x;
            emblem.y = y + (height - iconSize) / 2f;
            label.setPos(x + iconSize + 6, y + (height - label.height()) / 2f);
        } else {
            emblem.x = x + (width - iconSize) / 2f;
            emblem.y = y;
            label.setPos(x + (width - label.width()) / 2f, y + iconSize + 5);
        }
        PixelScene.align(emblem);
        PixelScene.align(label);
    }

    public void alpha(float alpha) {
        emblem.am = alpha;
        label.alpha(alpha);
    }
}
