package com.shatteredpixel.shatteredpixeldungeon.ui;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChronoflowPocketWatch;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowManual;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;

/**
 * Native Buff presentation for the watch's session-only recording.
 * This is deliberately never attached, scheduled, serialized, dispelled or
 * counted as an actual gameplay buff. The watch remains the time authority.
 */
public final class ChronoflowRecordStatus extends Buff {
    private ChronoflowManual.RecordDisplay display;

    public ChronoflowRecordStatus(ChronoflowManual.RecordDisplay display) {
        this.display = display;
        type = buffType.POSITIVE;
    }

    public boolean updateDisplay(ChronoflowManual.RecordDisplay value) {
        boolean changed = display.turns != value.turns || display.fade != value.fade;
        display = value;
        return changed;
    }

    public int turns() { return display.turns; }

    public static ChronoflowRecordStatus current(Char hero) {
        ChronoflowManual.RecordDisplay value = ChronoflowManual.recordDisplay(hero);
        return value.turns < 0 ? null : new ChronoflowRecordStatus(value);
    }

    @Override public boolean attachTo(Char target) { return false; }
    @Override public int icon() { return turns() < 0 ? BuffIndicator.NONE : BuffIndicator.CHRONOFLOW_RECORD; }
    @Override public float iconFadePercent() { return display.fade; }

    // Leave iconTextDisplay empty: both layouts use the ordinary grey fade.
    @Override public String name() {
        return Messages.get(ChronoflowPocketWatch.class, "status_name");
    }

    @Override public String desc() {
        String description = Messages.get(ChronoflowPocketWatch.class, "status_desc") + "\n\n"
                + Messages.get(ChronoflowPocketWatch.class, "status_remaining", Math.max(0, turns()));
        if (turns() == 0) description += "\n\n"
                + Messages.get(ChronoflowPocketWatch.class, "status_last");
        return description;
    }
}
