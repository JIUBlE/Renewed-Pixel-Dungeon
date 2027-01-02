/*
 * Renewed Pixel Dungeon, GPL-3.0-or-later.
 * Local project information page; no upstream news or update endpoint.
 */
package com.shatteredpixel.shatteredpixeldungeon.scenes;

import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.ui.ExitButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.TitleBackground;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndRenewedSeedSearch;
import com.shatteredpixel.shatteredpixeldungeon.windows.IconTitle;
import com.watabou.noosa.Camera;
import com.watabou.noosa.NinePatch;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.RectF;

abstract class RenewedInfoScene extends PixelScene {
    static String t(String zh, String en) { return WndRenewedSeedSearch.local(zh, en); }
    abstract String pageTitle();
    abstract Icons pageIcon();
    abstract String[][] entries();

    @Override public void create() {
        super.create();
        int screenW = Camera.main.width, screenH = Camera.main.height;
        RectF insets = getCommonInsets();
        add(new TitleBackground(screenW, screenH));
        float w = screenW-insets.left-insets.right;
        float h = screenH-insets.top-insets.bottom;
        IconTitle title = new IconTitle(pageIcon().get(), pageTitle());
        title.setSize(Math.min(180, w-22), 0);
        title.setPos(insets.left+(w-title.reqWidth())/2, insets.top+(20-title.height())/2);
        align(title);
        add(title);
        ExitButton exit = new ExitButton();
        exit.setPos(insets.left+w-exit.width(), insets.top);
        add(exit);

        float panelW = Math.min(w-8, landscape() ? 225 : 155);
        float panelX = insets.left+(w-panelW)/2;
        float panelY = insets.top+23;
        float panelH = Math.max(32, h-50);
        NinePatch panel = Chrome.get(Chrome.Type.TOAST);
        panel.size(panelW, panelH);
        panel.x = panelX;
        panel.y = panelY;
        add(panel);
        ScrollPane scroll = new ScrollPane(new Component());
        add(scroll);
        Component content = scroll.content();
        float innerW = panel.innerWidth();
        float y = 1;
        for (String[] entry : entries()) {
            RenderedTextBlock heading = renderTextBlock(entry[0], 8);
            heading.maxWidth((int)innerW);
            heading.hardlight(0xF1CB80);
            heading.setPos(0, y);
            content.add(heading);
            RenderedTextBlock body = renderTextBlock(entry[1], 6);
            body.maxWidth((int)innerW);
            body.setPos(0, heading.bottom()+3);
            content.add(body);
            y = body.bottom()+8;
        }
        content.setSize(innerW,y);
        scroll.setRect(panel.x+panel.marginLeft(),panel.y+panel.marginTop(),innerW,panel.innerHeight());
        scroll.scrollTo(0,0);

        StyledButton project = new StyledButton(Chrome.Type.GREY_BUTTON_TR,
                t("革新项目 · GitHub", "Renewed project · GitHub")) {
            @Override protected void onClick() {
                ShatteredPixelDungeon.platform.openURI("https://github.com/JIUBlE/Renewed-Pixel-Dungeon");
            }
        };
        add(project);
        project.setRect(panelX,panelY+panelH+4,panelW,19);
        fadeIn();
    }

    @Override protected void onBackPressed() {
        ShatteredPixelDungeon.switchNoFade(TitleScene.class);
    }
}
