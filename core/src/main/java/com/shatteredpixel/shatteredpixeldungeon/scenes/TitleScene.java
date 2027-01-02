/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2026 Evan Debenham
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 */

package com.shatteredpixel.shatteredpixeldungeon.scenes;

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Challenges;
import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.ui.ExitButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenewedTitleBanner;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.TitleBackground;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedSeedSearch;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedTestMode;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndRenewedTestCenter;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndMessage;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndRenewedSeedSearch;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndSettings;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndVictoryCongrats;
import com.watabou.noosa.BitmapText;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Game;
import com.watabou.noosa.audio.Music;
import com.watabou.utils.DeviceCompat;
import com.watabou.utils.RectF;

public class TitleScene extends PixelScene {

    private StyledButton button(String label, Icons icon, Runnable action) {
        StyledButton b = new StyledButton(Chrome.Type.GREY_BUTTON_TR, label) {
            @Override protected void onClick() { action.run(); }
        };
        b.icon(Icons.get(icon));
        add(b);
        return b;
    }

    @Override public void create() {
        super.create();
        RenewedTestMode.clearLaunch();
        if ((SPDSettings.challenges() & Challenges.TEST_MODE) != 0)
            SPDSettings.challenges(SPDSettings.challenges() & Challenges.MAX_VALUE);
        Music.INSTANCE.playTracks(new String[]{Assets.Music.THEME_1, Assets.Music.THEME_2},
                new float[]{1, 1}, false);
        uiCamera.visible = false;

        int screenW = Camera.main.width, screenH = Camera.main.height;
        RectF insets = getCommonInsets();
        add(new TitleBackground(screenW, screenH));
        float w = screenW - insets.left - insets.right;
        float h = screenH - insets.top - insets.bottom;

        RenewedTitleBanner title = new RenewedTitleBanner(landscape(), (int)w);
        add(title);
        float topRegion = Math.max(title.height()+8, h * (landscape() ? .33f : .36f));
        title.setPos(insets.left + (w-title.width())/2, insets.top + Math.max(3, Math.min(13, (topRegion-title.height())/2)));
        align(title);

        StyledButton play = new StyledButton(Chrome.Type.GREY_BUTTON_TR, Messages.get(this, "enter")) {
            @Override protected void onClick() {
                if (GamesInProgress.checkAll().size() == 0) {
                    GamesInProgress.selectedClass = null;
                    GamesInProgress.curSlot = 1;
                    ShatteredPixelDungeon.switchScene(HeroSelectScene.class);
                } else ShatteredPixelDungeon.switchNoFade(StartScene.class);
            }
            @Override protected boolean onLongClick() {
                if (DeviceCompat.isDebug() && GamesInProgress.firstEmpty() > 0) {
                    GamesInProgress.selectedClass = null;
                    GamesInProgress.curSlot = GamesInProgress.firstEmpty();
                    ShatteredPixelDungeon.switchScene(HeroSelectScene.class);
                    return true;
                }
                return super.onLongClick();
            }
        };
        play.icon(Icons.get(Icons.ENTER));
        play.textColor(Window.TITLE_COLOR);
        add(play);

        StyledButton search = button(WndRenewedSeedSearch.local("革新寻种", "Seed search"), Icons.SEED, () -> {
            if (!RenewedSeedSearch.available()) {
                ShatteredPixelDungeon.scene().addToFront(new WndMessage(WndRenewedSeedSearch.local(
                        "此构建未包含兼容的 Rust 查种引擎。", "This build has no compatible Rust search engine.")));
            } else if (!Game.platform.openRenewedSeedSearch()) {
                ShatteredPixelDungeon.scene().addToFront(new WndRenewedSeedSearch());
            }
        });
        StyledButton ranks = button(Messages.get(this,"rankings"), Icons.RANKINGS,
                () -> ShatteredPixelDungeon.switchNoFade(RankingsScene.class));
        StyledButton journal = button(Messages.get(this,"journal"), Icons.JOURNAL,
                () -> ShatteredPixelDungeon.switchNoFade(JournalScene.class));
        Dungeon.daily = Dungeon.dailyReplay = false;
        StyledButton changes = button(Messages.get(this,"changes"), Icons.CHANGES, () -> {
            ChangesScene.changesSelected = 0;
            ShatteredPixelDungeon.switchNoFade(ChangesScene.class);
        });
        StyledButton news = button(Messages.get(this,"news"), Icons.NEWS,
                () -> ShatteredPixelDungeon.switchNoFade(NewsScene.class));
        StyledButton settings = button(Messages.get(this,"settings"), Icons.PREFS,
                () -> ShatteredPixelDungeon.scene().add(new WndSettings()));
        StyledButton about = button(Messages.get(this,"about"), Icons.INFO,
                () -> ShatteredPixelDungeon.switchScene(AboutScene.class));

        // INDEV separates the two entry points. Ordinary builds have no test button.
        StyledButton test = null;
        if (DeviceCompat.isDebug()) {
            test = button(RenewedTestMode.local("测试中心", "Test lab"), Icons.CHALLENGE_COLOR, WndRenewedTestCenter::open);
            test.textColor(0x7EDFC1);
        }
        StyledButton[] secondary = test == null
                ? new StyledButton[]{play, search, ranks, journal, changes, news, settings, about}
                : new StyledButton[]{search, ranks, journal, changes, news, settings, about};
        int cols = landscape() ? 4 : 2;
        int rows = (secondary.length + cols - 1)/cols + (test != null ? 1 : 0);
        float areaW = Math.min(w-8, landscape() ? 340 : 190);
        float left = insets.left + (w-areaW)/2;
        float region = Math.max(1, h-topRegion-14);
        float bh = Math.min(24, Math.max(16, (region-(rows+1)*2)/rows));
        float gap = Math.max(2, Math.min(7, (region-rows*bh)/(rows+1)));
        float startY = insets.top+topRegion+Math.max(2, Math.min(8,(region-rows*bh-(rows-1)*gap)/2));
        if (test != null) {
            float primaryW = (areaW-3)/2;
            play.setRect(left,startY,primaryW,bh);
            test.setRect(left+primaryW+3,startY,primaryW,bh);
            align(play);
            align(test);
            startY += bh+gap;
        }
        float bw = (areaW-(cols-1)*3)/cols;
        for (int i=0; i<secondary.length; i++) {
            int rowCount=Math.min(cols,secondary.length-(i/cols)*cols);
            float rowLeft=left+(areaW-(rowCount*bw+(rowCount-1)*3))/2;
            secondary[i].setRect(rowLeft+(i%cols)*(bw+3),startY+(i/cols)*(bh+gap),bw,bh);
            align(secondary[i]);
        }

        BitmapText version = new BitmapText("v" + Game.version, pixelFont);
        version.measure();
        version.hardlight(0xA0A0A0);
        version.x = insets.left+w-version.width()-4;
        version.y = insets.top+h-version.height()-3;
        align(version);
        add(version);
        if (DeviceCompat.isDesktop()) {
            ExitButton exit = new ExitButton();
            exit.setPos(insets.left+w-exit.width(), insets.top);
            add(exit);
        }
        Badges.loadGlobal();
        if (Badges.isUnlocked(Badges.Badge.VICTORY) && !SPDSettings.victoryNagged()) {
            SPDSettings.victoryNagged(true);
            add(new WndVictoryCongrats());
        }
        fadeIn();
    }
}
