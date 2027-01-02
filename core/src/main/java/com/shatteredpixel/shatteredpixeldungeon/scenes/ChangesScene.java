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

import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.ui.changelist.WndChanges;
import com.shatteredpixel.shatteredpixeldungeon.ui.changelist.WndChangesTabbed;
import com.watabou.noosa.Image;

/** Changelog for Renewed itself; upstream history remains in the source tree. */
public class ChangesScene extends RenewedInfoScene {
    public static int changesSelected = 0; // existing callers keep source compatibility
    @Override String pageTitle() { return t("革新改动", "Renewed changes"); }
    @Override Icons pageIcon() { return Icons.CHANGES; }
    @Override String[][] entries() {
        return new String[][]{
            {t("开发测试基础", "Development testing"),
                t("选择挑战中的测试模式进入独立测试存档，使用测试工具准备角色、物品和楼层。主界面与项目资讯已重整。",
                  "Opt into test mode in the challenges menu to prepare heroes, items and floors. The title and project information screens have been reorganized.")},
            {t("经典美术", "Classic item art"),
                t("恢复卷轴、符石、药剂、种子及相关炼金物品的经典风格，保留 4.0.4 的玩法和物品编号。",
                  "Restored classic scroll, stone, potion, seed and alchemy art while preserving 4.0.4 mechanics and item IDs.")},
            {t("革新寻种 R5（实验）", "Renewed seed search R5 (experimental)"),
                t("独立 Rust 离线寻种与游戏内容预生成。R5 是显式实验规则；普通旧存档不迁移。",
                  "Independent offline Rust search and content-first generation. R5 is explicit and experimental; normal older saves are not migrated.")},
            {t("时光洪流怀表", "Chronoflow Pocket Watch"),
                t("记录与逆转世界、时光残片升级、祝福替命、诅咒逆流及原生状态栏。",
                  "World recording and rewind, Temporal Fragments, lethal-damage blessing, cursed rewind and native status UI.")}
        };
    }
    public static void showChangeInfo(Image icon, String title, String... messages) {
        if (messages.length == 1) ShatteredPixelDungeon.scene().addToFront(new WndChanges(icon,title,messages[0]));
        else ShatteredPixelDungeon.scene().addToFront(new WndChangesTabbed(icon,title,messages));
    }
}
