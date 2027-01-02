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

import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;

/** Local, build-versioned announcements from Renewed, not the upstream feed. */
public class NewsScene extends RenewedInfoScene {
    @Override String pageTitle() { return t("革新新闻", "Renewed news"); }
    @Override Icons pageIcon() { return Icons.NEWS; }
    @Override String[][] entries() {
        return new String[][]{
            {t("开发进展 · 2027-01-02", "Development · 2027-01-02"),
                t("目前优先完善游戏内的开发测试工具和主界面，为后续原创玩法提供稳定的基础。",
                  "Our current priority is improving in-game testing and the title interface as a stable foundation for future original gameplay.")},
            {t("寻种与美术", "Seed search and art"),
                t("R5 独立寻种仍是实验开发版本。经典物品美术已经恢复；普通玩法继续保留。",
                  "The independent R5 search remains experimental. Classic item art has been restored while normal play is preserved.")},
            {t("项目消息", "Project announcements"),
                t("此页随革新版本更新。更多公开开发信息可在革新自己的 GitHub 仓库查看。此处不再显示破碎官方新闻。",
                  "This page ships with Renewed builds. More public development information is available in Renewed's GitHub repository; upstream news is not displayed here.")}
        };
    }
}
