/* Renewed Pixel Dungeon, GPL-3.0-or-later. Original native test menu. */
package com.shatteredpixel.shatteredpixeldungeon.windows;

import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.Image;

abstract class WndRenewedTestPanel extends Window {
    private final int panelWidth = Math.min(168, PixelScene.uiCamera.width - 16);
    private float pos = 2;
    protected static final int TEST_COLOR = 0x7EDFC1;

    protected WndRenewedTestPanel(String title, String note) {
        RenderedTextBlock header = PixelScene.renderTextBlock(title, 10);
        header.hardlight(TEST_COLOR);
        header.maxWidth(panelWidth);
        header.setPos((panelWidth-header.width())/2, pos);
        add(header);
        pos = header.bottom()+4;
        if (!note.isEmpty()) {
            RenderedTextBlock body = PixelScene.renderTextBlock(note, 6);
            body.maxWidth(panelWidth-4);
            body.setPos(2,pos);
            add(body);
            pos=body.bottom()+5;
        }
    }

    private StyledButton addButton(String label, Image icon, Runnable action, float x, float width) {
        StyledButton button = new StyledButton(Chrome.Type.GREY_BUTTON_TR,label,8) {
            @Override protected void onClick() {
                hide();
                action.run();
            }
        };
        button.multiline = true;
        button.icon(icon);
        button.setRect(x,pos,width,24);
        add(button);
        return button;
    }

    protected StyledButton full(String label, Image icon, Runnable action) {
        StyledButton button = addButton(label,icon,action,0,panelWidth);
        pos+=27;
        return button;
    }

    protected void pair(String left, Image leftIcon, Runnable leftAction,
                        String right, Image rightIcon, Runnable rightAction) {
        float width=(panelWidth-3)/2f;
        addButton(left,leftIcon,leftAction,0,width);
        addButton(right,rightIcon,rightAction,width+3,width);
        pos+=27;
    }

    protected void finish() { resize(panelWidth,(int)Math.ceil(pos-2)); }
}
