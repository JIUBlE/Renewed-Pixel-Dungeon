package com.shatteredpixel.shatteredpixeldungeon.items.artifacts;

import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.effects.CellEmitter;
import com.shatteredpixel.shatteredpixeldungeon.effects.Speck;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSprite;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.noosa.audio.Sample;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowBlessing;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowCurse;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Regeneration;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Waterskin;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowManual;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowRules;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.watabou.utils.Bundle;

import java.util.ArrayList;

/**
 * Original artifact. Manual actions are available only in an opt-in debug run;
 * normal spawning remains disabled.
 */
public class ChronoflowPocketWatch extends Artifact {
    private static final String BLESSED = "chronoflow_blessed";
    private static final String FRAGMENTS_GENERATED = "chronoflow_fragments_generated";
    // Same first-pass external recharge strength as the rose: 4 points per
    // unit from ArtifactRecharge, which owns the duration/call timing.
    private static final float EXTERNAL_CHARGE_POINTS = 4f;

    private boolean blessed;
    private int fragmentsGenerated;
    public static final String AC_BLESS = "BLESS";
    public static final String AC_RECORD = "RECORD";
    public static final String AC_REWIND = "REWIND";
    public static final String AC_CANCEL_RECORD = "CANCEL_RECORD";
    public static final String AC_TEST_TOOLS = "TEST_TOOLS";

    {
        image = ItemSpriteSheet.ARTIFACT_CHRONOFLOW_WATCH;
        levelCap = ChronoflowRules.MAX_LEVEL;
        chargeCap = ChronoflowRules.FULL_CHARGE;
        charge = ChronoflowRules.FULL_CHARGE;
    }

    @Override
    public String name() {
        return blessed ? Messages.get(this, "name_blessed") : super.name();
    }

    @Override
    public String desc() {
        String description = blessed ? Messages.get(this, "desc_blessed") : super.desc();
        if (cursed && cursedKnown) description += "\n\n" + Messages.get(this, "desc_cursed");
        return description;
    }

    public boolean isBlessed() {
        return blessed;
    }

    public int chargePercent() {
        return charge;
    }

    @Override
    public ArrayList<String> actions(Hero hero) {
        ArrayList<String> result = super.actions(hero);
        if (ChronoflowManual.enabled() && isEquipped(hero) && !cursed
                && hero.buff(MagicImmune.class) == null && !ChronoflowManual.timeConflict(hero)) {
            if (ChronoflowManual.isRecording(this)) {
                result.add(AC_REWIND);
                result.add(AC_CANCEL_RECORD);
            } else if (charge == chargeCap && !ChronoflowManual.blocksOtherTimeAbility()) {
                result.add(AC_RECORD);
            }
        }
        if (ChronoflowManual.enabled() && canBless(hero)) result.add(AC_BLESS);
        if (testToolsAvailable(hero)) result.add(AC_TEST_TOOLS);
        return result;
    }

    private boolean canBless(Hero hero) {
        if (hero == null || !hero.isAlive() || !hero.belongings.contains(this)
                || ChronoflowManual.isRecording(this) || ChronoflowManual.rewinding()) return false;
        Waterskin skin = hero.belongings.getItem(Waterskin.class);
        return ChronoflowRules.canBless(cursed, blessed, skin != null && skin.isFull());
    }

    @Override
    public String info() {
        String info = super.info();
        if (blessed) {
            info += "\n\n" + Messages.get(this, "blessing_mechanics");
            if (ChronoflowManual.enabled() && Boolean.getBoolean("chronoflow.testtools"))
                info += "\n\n" + Messages.get(this, "test_history", ChronoflowBlessing.debugHistory());
        }
        return info;
    }

    private static final ItemSprite.Glowing BLESSED_GLOW = new ItemSprite.Glowing(0xFFE4A1);
    @Override public ItemSprite.Glowing glowing() { return blessed ? BLESSED_GLOW : super.glowing(); }

    @Override
    public String defaultAction() {
        if (!ChronoflowManual.enabled() || cursed) return null;
        return ChronoflowManual.isRecording(this) ? AC_REWIND : AC_RECORD;
    }

    @Override
    public void execute(Hero hero, String action) {
        // These operations do not call spend, next, Talent.onArtifactUsed, or
        // any default item action; they must cost no game time.
        if (AC_TEST_TOOLS.equals(action)) {
            openTestTools(hero);
        } else if (AC_BLESS.equals(action)) {
            if (!ChronoflowManual.enabled() || !GameScene.chronoflowCanInteract() || !tryBless(hero)) return;
            GLog.p(Messages.get(this, "bless"));
            // Reference vanilla Ankh: blessing is an ordinary one-turn action.
            hero.spend(1f);
            hero.busy();
            Sample.INSTANCE.play(Assets.Sounds.DRINK);
            CellEmitter.get(hero.pos).start(Speck.factory(Speck.LIGHT), 0.2f, 3);
            hero.sprite.operate(hero.pos);
        } else if (AC_RECORD.equals(action)) ChronoflowManual.start(hero, this);
        else if (AC_REWIND.equals(action)) ChronoflowManual.rewind(hero, this);
        else if (AC_CANCEL_RECORD.equals(action)) ChronoflowManual.cancel(hero, this);
        else super.execute(hero, action);
    }

    /** Development conveniences only; never expose in a normal debug/release run
     * or change an active timeline while recording/replaying. */
    private boolean testToolsAvailable(Hero hero) {
        return ChronoflowManual.enabled() && Boolean.getBoolean("chronoflow.testtools")
                && hero != null && hero == Dungeon.hero && hero.isAlive()
                && hero.belongings.contains(this)
                && !ChronoflowManual.blocksOtherTimeAbility();
    }

    private void openTestTools(Hero hero) {
        if (!testToolsAvailable(hero) || !GameScene.chronoflowCanInteract()) return;
        GameScene.show(new WndOptions(Messages.get(this, "test_title"),
                Messages.get(this, "test_desc"), Messages.get(this, "test_refill"),
                Messages.get(this, "test_fragment"), Messages.get(this, "test_dew"),
                Messages.get(this, cursed ? "test_uncurse" : "test_curse"),
                Messages.get(this, "test_maxlevel")) {
            @Override protected void onSelect(int index) {
                if (!testToolsAvailable(hero) || !GameScene.chronoflowCanInteract()) return;
                switch (index) {
                    case 0:
                        charge = chargeCap;
                        partialCharge = 0;
                        break;
                    case 1:
                        if (!dropTestFragment(hero)) {
                            GLog.w(Messages.get(ChronoflowPocketWatch.this, "test_no_cell"));
                            return;
                        }
                        break;
                    case 2:
                        Waterskin skin = hero.belongings.getItem(Waterskin.class);
                        if (skin == null) {
                            GLog.w(Messages.get(ChronoflowPocketWatch.this, "test_no_skin"));
                            return;
                        }
                        skin.fill();
                        break;
                    case 3:
                        cursed = !cursed;
                        cursedKnown = true;
                        ChronoflowBlessing.clearHistory();
                        ChronoflowCurse.clearHistory();
                        break;
                    case 4:
                        // Explicit debug fixture, not the normal upgrade path.
                        ChronoflowPocketWatch.this.level(levelCap);
                        break;
                    default:
                        return;
                }
                updateQuickslot();
                GLog.i(Messages.get(ChronoflowPocketWatch.this, "test_done"));
            }
        });
    }

    private boolean dropTestFragment(Hero hero) {
        Level level = Dungeon.level;
        if (level == null) return false;
        // Prefer underfoot, then an adjacent safe, empty tile. Never put
        // debug fragments in another loot heap, a trap, a pit or a transition.
        int cell = hero.pos;
        if (!testFragmentCell(level, cell)) {
            int selected = -1;
            for (int offset : com.watabou.utils.PathFinder.NEIGHBOURS8) {
                int c = hero.pos + offset;
                if (testFragmentCell(level, c) && level.adjacent(hero.pos, c)) {
                    selected = c;
                    break;
                }
            }
            cell = selected;
        }
        if (cell < 0) return false;
        TemporalFragment fragment = new TemporalFragment();
        fragment.ensureIdentity();
        return level.drop(fragment, cell).items.contains(fragment) && level.heaps.get(cell) != null;
    }

    private boolean testFragmentCell(Level level, int cell) {
        return cell >= 0 && cell < level.length() && level.passable[cell] && !level.avoid[cell]
                && !level.pit[cell] && !level.solid[cell] && level.heaps.get(cell) == null
                && level.traps.get(cell) == null && level.plants.get(cell) == null
                && level.findMob(cell) == null && level.getTransition(cell) == null;
    }

    @Override
    public boolean doUnequip(Hero hero, boolean collect, boolean single) {
        if (!super.doUnequip(hero, collect, single)) return false;
        ChronoflowManual.interruptWatch(this);
        ChronoflowBlessing.clearHistory();
        ChronoflowCurse.clearHistory();
        return true;
    }

    @Override
    protected void onDetach() {
        super.onDetach();
        ChronoflowManual.interruptWatch(this);
        ChronoflowBlessing.clearHistory();
        ChronoflowCurse.clearHistory();
    }

    public void refreshChronoflowDisplay() { updateQuickslot(); }

    /** Used by the manual session/controller, always on the current watch object. */
    public void consumeChronoflowCharge(int points) {
        if (points < 0 || points > chargeCap) throw new IllegalArgumentException("Invalid charge cost");
        double remaining = ChronoflowRules.chargeAfter(charge + (double)partialCharge, -points);
        charge = (int)Math.floor(remaining);
        partialCharge = (float)(remaining - charge);
        updateQuickslot();
    }

    /** Used by the blessing action after selection; no charge or turn here. */
    public boolean tryBless(Hero hero) {
        if (!canBless(hero)) return false;
        Waterskin waterskin = hero.belongings.getItem(Waterskin.class);
        waterskin.empty();
        blessed = true;
        ChronoflowBlessing.clearHistory();
        updateQuickslot();
        return true;
    }

    /** Called only on the reconstructed item by a successful fatal-hit transaction. */
    public void consumeBlessingRewind() {
        if (!blessed || cursed) throw new IllegalStateException("No usable blessing");
        blessed = false;
        consumeChronoflowCharge(ChronoflowRules.SUCCESS_COST);
    }

    public int fragmentsGenerated() {
        return fragmentsGenerated;
    }

    /** Non-rewindable watch attributes, taken from the present before replacing the world.
     * The target item remains the reconstructed instance so its actor buffs stay attached. */
    public static final class TemporalState {
        private final int level, charge, exp, cooldown, fragments;
        private final float partial;
        private final boolean blessed, cursed, levelKnown, cursedKnown;
        private TemporalState(ChronoflowPocketWatch watch) {
            level = watch.level();
            charge = watch.charge;
            partial = watch.partialCharge;
            exp = watch.exp;
            cooldown = watch.cooldown;
            fragments = watch.fragmentsGenerated;
            blessed = watch.blessed;
            cursed = watch.cursed;
            levelKnown = watch.levelKnown;
            cursedKnown = watch.cursedKnown;
        }
    }

    public TemporalState captureTemporalState() { return new TemporalState(this); }

    public void restoreTemporalState(TemporalState state) {
        charge = state.charge;
        partialCharge = state.partial;
        exp = state.exp;
        cooldown = state.cooldown;
        fragmentsGenerated = state.fragments;
        blessed = state.blessed;
        cursed = state.cursed;
        levelKnown = state.levelKnown;
        cursedKnown = state.cursedKnown;
        level(state.level);
    }

    /** Reconcile the item marker with the run-wide permanent budget. */
    public void syncFragmentBudget(int count) {
        fragmentsGenerated = Math.max(fragmentsGenerated, Math.min(ChronoflowRules.MAX_FRAGMENTS, count));
    }

    /** The level adapter calls this only after a fragment is successfully placed. */
    public boolean noteFragmentGenerated() {
        if (level() >= levelCap || fragmentsGenerated >= ChronoflowRules.MAX_FRAGMENTS) return false;
        fragmentsGenerated++;
        return true;
    }

    public boolean absorbFragment() {
        if (level() >= levelCap) return false;
        upgrade();
        return true;
    }

    @Override
    public Item upgrade() {
        if (level() >= levelCap) return this;
        Item upgraded = super.upgrade();
        // A transmutation/transfer upgrade must count against the global cap.
        fragmentsGenerated = Math.max(fragmentsGenerated, level());
        return upgraded;
    }

    @Override
    protected ArtifactBuff passiveBuff() {
        return new WatchRecharge();
    }

    /** Invoked by the game's existing ArtifactRecharge buff, not a new scroll. */
    @Override
    public void charge(Hero target, float amount) {
        if (target == null || cursed || ChronoflowManual.rewinding() || !isEquipped(target)
                || target.buff(MagicImmune.class) != null) return;
        if (!Float.isFinite(amount) || amount <= 0f) return;
        addCharge(EXTERNAL_CHARGE_POINTS * amount);
    }

    private void addCharge(double amount) {
        if (charge >= chargeCap || amount <= 0) return;
        double total = ChronoflowRules.chargeAfter(charge + (double) partialCharge, amount);
        // partialCharge is float in the base Artifact and can accumulate tiny errors.
        int whole = Math.min(chargeCap, (int) Math.floor(total + 1e-5));
        partialCharge = whole == chargeCap ? 0f : (float) Math.max(0, total - whole);
        charge = whole;
        updateQuickslot();
    }

    /** Never charges when unequipped, cursed, immune, recording, or rewinding. */
    public class WatchRecharge extends ArtifactBuff {
        @Override
        public boolean act() {
            if (target instanceof Hero && Regeneration.regenOn()) {
                Hero hero = (Hero) target;
                double gain = ChronoflowRules.naturalChargeGain(1d, isEquipped(hero), cursed,
                        ChronoflowManual.isRecording(ChronoflowPocketWatch.this), ChronoflowManual.rewinding(),
                        hero.buff(MagicImmune.class) != null);
                addCharge(gain * rechargeSpeedMultiplier(hero));
            }
            spend(TICK);
            return true;
        }
    }

    @Override
    public void storeInBundle(Bundle bundle) {
        super.storeInBundle(bundle);
        bundle.put(BLESSED, blessed);
        bundle.put(FRAGMENTS_GENERATED, fragmentsGenerated);
    }

    @Override
    public void restoreFromBundle(Bundle bundle) {
        super.restoreFromBundle(bundle);
        blessed = bundle.getBoolean(BLESSED);
        fragmentsGenerated = Math.max(level(), Math.min(ChronoflowRules.MAX_FRAGMENTS,
                bundle.getInt(FRAGMENTS_GENERATED)));
    }
}
