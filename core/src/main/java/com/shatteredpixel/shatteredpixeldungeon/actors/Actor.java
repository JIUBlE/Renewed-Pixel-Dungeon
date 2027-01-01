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

package com.shatteredpixel.shatteredpixeldungeon.actors;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowManual;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowBlessing;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowCurse;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.effects.TargetedCell;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundlable;
import com.watabou.utils.Bundle;
import com.watabou.utils.SparseArray;

import java.util.HashSet;

public abstract class Actor implements Bundlable {
	
	public static final float TICK	= 1f;

	private float time;

	private int id = 0;

	//default priority values for general actor categories
	//note that some specific actors pick more specific values
	//e.g. a buff acting before all normal buffs might have priority BUFF_PRIO + 1
	protected static final int VFX_PRIO    = 100;   //visual effects take priority
	protected static final int HERO_PRIO   = 0;     //positive is before hero, negative after
	protected static final int BLOB_PRIO   = -10;   //blobs act after hero, before mobs
	protected static final int MOB_PRIO    = -20;   //mobs act between buffs and blobs
	protected static final int BUFF_PRIO   = -30;   //buffs act last in a turn
	private static final int   DEFAULT     = -100;  //if no priority is given, act after all else

	//used to determine what order actors act in if their time is equal. Higher values act earlier.
	protected int actPriority = DEFAULT;

	public int actPriority(){
		return actPriority;
	}

	protected abstract boolean act();

	//Always spends exactly the specified amount of time, regardless of time-influencing factors
	protected void spendConstant( float time ){
		this.time += time;
		//if time is very close to a whole number, round to a whole number to fix errors
		float ex = Math.abs(this.time % 1f);
		if (ex < .001f){
			this.time = Math.round(this.time);
		}
	}

	//sends time, but the amount can be influenced
	protected void spend( float time ) {
		spendConstant( time );
	}

	public void spendToWhole(){
		time = (float)Math.ceil(time);
	}
	
	protected void postpone( float time ) {
		if (this.time < now + time) {
			this.time = now + time;
			//if time is very close to a whole number, round to a whole number to fix errors
			float ex = Math.abs(this.time % 1f);
			if (ex < .001f){
				this.time = Math.round(this.time);
			}
		}
	}
	
	public float cooldown() {
		return time - now;
	}

	public void clearTime() {
		spendConstant(-Actor.now());
		if (this instanceof Char){
			for (Buff b : ((Char) this).buffs()){
				b.spendConstant(-Actor.now());
			}
		}
	}

	public void timeToNow() {
		time = now;
	}

	//used when now is being cleared as a part of static fixTime()
	public void fixTime(float decrement){
		time -= decrement;
	}
	
	protected void diactivate() {
		time = Float.MAX_VALUE;
	}
	
	protected void onAdd() {}
	
	protected void onRemove() {}

	private static final String TIME    = "time";
	private static final String ID      = "id";

	@Override
	public void storeInBundle( Bundle bundle ) {
		bundle.put( TIME, time );
		bundle.put( ID, id );
	}

	@Override
	public void restoreFromBundle( Bundle bundle ) {
		time = bundle.getFloat( TIME );
		int incomingID = bundle.getInt( ID );
		if (Actor.findById(incomingID) == null){
			id = incomingID;
		} else {
			id = nextID++;
		}
	}

	public int id() {
		if (id > 0) {
			return id;
		} else {
			return (id = nextID++);
		}
	}

	// **********************
	// *** Static members ***
	// **********************
	
	private static HashSet<Actor> all = new HashSet<>();
	private static HashSet<Char> chars = new HashSet<>();
	private static volatile Actor current;

	private static SparseArray<Actor> ids = new SparseArray<>();
	private static int nextID = 1;

	private static float now = 0;
	
	public static float now(){
		return now;
	}
	
	public static synchronized void clear() {
		
		now = 0;

		all.clear();
		chars.clear();

		ids.clear();
	}

	public static synchronized void fixTime() {
		
		if (all.isEmpty()) return;
		
		float min = Float.MAX_VALUE;
		for (Actor a : all) {
			if (a.time < min) {
				min = a.time;
			}
		}

		//Only pull everything back by whole numbers
		//So that turns always align with a whole number
		min = (int)min;
		for (Actor a : all) {
			a.fixTime(min);
		}
		TargetedCell.fixTime(min);

		if (Dungeon.hero != null && all.contains( Dungeon.hero )) {
			Statistics.duration += min;
		}
		now -= min;
	}
	
	public static void init() {
		
		add( Dungeon.hero );
		
		for (Mob mob : Dungeon.level.mobs) {
			add( mob );
		}

		//mobs need to remember their targets after every actor is added
		for (Mob mob : Dungeon.level.mobs) {
			mob.restoreEnemy();
		}
		
		for (Blob blob : Dungeon.level.blobs.values()) {
			add( blob );
		}
		
		current = null;
	}

	/** A checkpoint may be taken while the hero is waiting for input, not mid-act. */
	public static synchronized boolean chronoflowCheckpointSafe() {
		return current == null || (current == Dungeon.hero && Dungeon.hero.ready);
	}

	/** A live scene may accept a new action only at the already-processed hero gate. */
	public static boolean chronoflowHeroTurn() { return current != null && current == Dungeon.hero; }

	public static synchronized boolean chronoflowAtInputGate() {
		return current == Dungeon.hero && Dungeon.hero != null && Dungeon.hero.ready;
	}

	/** Called after a detached actor thread has stopped. */
	public static synchronized void releaseChronoflowInput() {
		if (current == Dungeon.hero && Dungeon.hero != null && Dungeon.hero.ready) current = null;
		if (current != null) throw new IllegalStateException("Actor is not waiting for hero input");
	}

	/** Restore the already-processed player-input gate, without running Hero.act again. */
	public static synchronized void holdChronoflowInput() {
		if (current != null || Dungeon.hero == null || !Dungeon.hero.ready)
			throw new IllegalStateException("Cannot restore player input gate");
		current = Dungeon.hero;
	}

	private static boolean innerBuff(Actor actor) {
		Class<?> type = actor.getClass();
		return actor instanceof Buff && type.isMemberClass()
				&& !java.lang.reflect.Modifier.isStatic(type.getModifiers());
	}

	/** Record absolute scheduler times, IDs and dynamic priorities at a stable checkpoint. */
	public static synchronized Bundle chronoflowSchedule() {
		if (!all.equals(chronoflowGraph(Dungeon.level.chronoflowRespawner()))) {
			throw new IllegalStateException("World contains actors not covered by the checkpoint serializer");
		}
		Bundle result = new Bundle();
		int[] actorIds = new int[all.size()];
		float[] times = new float[all.size()];
		int[] priorities = new int[all.size()];
		int i = 0;
		for (Actor actor : all) {
			actorIds[i] = actor.id();
			times[i] = actor.time;
			priorities[i++] = actor.actPriority;
			if (innerBuff(actor)) {
				Buff buff = (Buff) actor;
				if (buff.target == null) throw new IllegalStateException("Detached equipment buff");
				int matches = 0;
				for (Buff b : buff.target.buffs()) if (b.getClass() == buff.getClass()) matches++;
				// Multiple identical item-owned buff instances require source-item identity.
				// Refuse ambiguous records until that association can be serialized.
				if (matches != 1) throw new IllegalStateException("Ambiguous equipment buff: " + buff.getClass());
				Bundle state = new Bundle();
				buff.storeInBundle(state);
				state.put("owner", buff.target.id());
				state.put("type", buff.getClass().getName());
				result.put("inner_" + actor.id(), state);
			}
		}
		result.put("ids", actorIds);
		result.put("times", times);
		result.put("priorities", priorities);
		result.put("now", now);
		result.put("next_id", nextID);
		return result;
	}

	/**
	 * Install an already-deserialized actor graph without normal onAdd hooks,
	 * which can change health, schedule buffs, or otherwise advance the world.
	 * Unknown/missing actors are rejected rather than silently lost.
	 * Only callable with the previous scene and actor thread detached.
	 */
	public static synchronized void restoreChronoflowSchedule(Bundle schedule, Actor respawner) {
		if (current != null) throw new IllegalStateException("Actor dispatch is still active");
		int[] actorIds = schedule.getIntArray("ids");
		float[] times = schedule.getFloatArray("times");
		int[] priorities = schedule.getIntArray("priorities");
		float restoredNow = schedule.getFloat("now");
		int restoredNextID = schedule.getInt("next_id");
		if (actorIds == null || times == null || priorities == null
				|| actorIds.length != times.length || actorIds.length != priorities.length
				|| !Float.isFinite(restoredNow) || restoredNextID < 1) {
			throw new IllegalArgumentException("Invalid actor schedule");
		}

		HashSet<Actor> restored = chronoflowGraph(respawner);
		// The normal Bundle format deliberately skips non-static inner buffs.
		// Items recreate them on activation. Restore the saved payload onto the
		// actual item-owned instance, before validating IDs or registering actors.
		clear();
		for (int actorId : actorIds) {
			Bundle state = schedule.getBundle("inner_" + actorId);
			if (state.isNull()) continue;
			Buff match = null;
			for (Actor candidate : restored) {
				if (innerBuff(candidate)) {
					Buff buff = (Buff) candidate;
					if (buff.target != null && buff.target.id() == state.getInt("owner")
							&& buff.getClass().getName().equals(state.getString("type"))) {
						if (match != null) throw new IllegalStateException("Ambiguous restored equipment buff");
						match = buff;
					}
				}
			}
			if (match == null) throw new IllegalStateException("Missing restored equipment buff");
			match.restoreFromBundle(state);
			if (match.id() != actorId) throw new IllegalStateException("Equipment buff ID mismatch");
		}
		java.util.HashMap<Integer, Actor> byId = new java.util.HashMap<>();
		for (Actor actor : restored) {
			if (actor == null || actor.id <= 0 || byId.put(actor.id, actor) != null) {
				throw new IllegalStateException("Invalid reconstructed actor IDs");
			}
		}
		if (actorIds.length != byId.size()) {
			throw new IllegalStateException("Unsupported or missing actor in checkpoint");
		}
		HashSet<Integer> seen = new HashSet<>();
		for (int i = 0; i < actorIds.length; i++) {
			if (!seen.add(actorIds[i]) || !byId.containsKey(actorIds[i])
					|| actorIds[i] >= restoredNextID || !Float.isFinite(times[i])) {
				throw new IllegalStateException("Checkpoint actor mismatch");
			}
		}
		clear();
		now = restoredNow;
		for (int i = 0; i < actorIds.length; i++) {
			Actor actor = byId.get(actorIds[i]);
			actor.time = times[i];
			actor.actPriority = priorities[i];
			all.add(actor);
			ids.put(actor.id, actor);
			if (actor instanceof Char) chars.add((Char) actor);
		}
		nextID = restoredNextID;
		for (Mob mob : Dungeon.level.mobs) mob.restoreEnemy();
	}

	private static HashSet<Actor> chronoflowGraph(Actor respawner) {
		HashSet<Actor> restored = new HashSet<>();
		restored.add(Dungeon.hero);
		restored.addAll(Dungeon.level.mobs);
		restored.addAll(Dungeon.level.blobs.values());
		if (respawner != null) restored.add(respawner);
		for (Actor actor : new HashSet<>(restored)) {
			if (actor instanceof Char) restored.addAll(((Char) actor).buffs());
		}
		return restored;
	}

	private static final String NEXTID = "nextid";

	public static void storeNextID( Bundle bundle){
		bundle.put( NEXTID, nextID );
	}

	public static void restoreNextID( Bundle bundle){
		nextID = bundle.getInt( NEXTID );
	}

	public static void resetNextID(){
		nextID = 1;
	}

	/*protected*/public void next() {
		if (current == this) {
			current = null;
		}
	}

	//used to cancel a prior next call to ensure that acting does not progress while something is happening
	//(which we'll then call next() again at the end of)
	//Currently this is only used to solve a weird interaction between fury and time freeze
	//because fury spends time at the start of the hit chain instead of at the end.
	public void cancelNext(){
		if (current == null){
			current = this;
		}
	}

	public static boolean processing(){
		return current != null;
	}

	public static int curActorPriority() {
		return current != null ? current.actPriority() : HERO_PRIO;
	}
	
	public static boolean keepActorThreadAlive = true;
	
	public static void process() {
		
		boolean doNext;
		boolean interrupted = false;

		do {
			
			current = null;
			if (!interrupted && !Game.switchingScene() && !ChronoflowBlessing.pending() && !ChronoflowCurse.pending()) {
				float earliest = Float.MAX_VALUE;

				synchronized (Actor.class) {
					for (Actor actor : all) {

						//some actors will always go before others if time is equal.
						if (actor.time < earliest ||
								actor.time == earliest && (current == null || actor.actPriority() > current.actPriority()
										|| (actor.actPriority() == current.actPriority() && actor.id() < current.id()))) {
							earliest = actor.time;
							current = actor;
						}

					}
				}
			}

			if  (current != null) {

				now = current.time;
                ChronoflowCurse.advance(Dungeon.ChronoflowWorld.time());
				ChronoflowManual.tick();
				Actor acting = current;

				if (acting instanceof Char && ((Char) acting).sprite != null) {
					// If it's character's turn to act, but its sprite
					// is moving, wait till the movement is over
					try {
						synchronized (((Char)acting).sprite) {
							if (((Char)acting).sprite.isMoving) {
								((Char) acting).sprite.wait();
							}
						}
					} catch (InterruptedException e) {
						interrupted = true;
					}
				}
				
				interrupted = interrupted || Thread.interrupted();
				
				if (interrupted){
					doNext = false;
					current = null;
				} else {
					doNext = acting.act();
					if (ChronoflowBlessing.pending() || ChronoflowCurse.pending() || (doNext && (Dungeon.hero == null || !Dungeon.hero.isAlive()))) {
						doNext = false;
						current = null;
					}
				}
			} else {
				doNext = false;
			}

			if (!doNext){
				synchronized (Thread.currentThread()) {
					
					interrupted = interrupted || Thread.interrupted();
					
					if (interrupted){
						current = null;
						interrupted = false;
					}

					if (!keepActorThreadAlive) {
						current = null;
						Thread.currentThread().notify();
						return;
					}

					//signals to the gamescene that actor processing is finished for now
					Thread.currentThread().notify();
					
					try {
						Thread.currentThread().wait();
					} catch (InterruptedException e) {
						interrupted = true;
					}
				}
			}

		} while (keepActorThreadAlive);
		current = null;
	}
	
	public static void add( Actor actor ) {
		add( actor, now );
	}
	
	public static void addDelayed( Actor actor, float delay ) {
		add( actor, now + Math.max(delay, 0) );
	}
	
	private static synchronized void add( Actor actor, float time ) {
		
		if (all.contains( actor )) {
			return;
		}

		ids.put( actor.id(),  actor );

		all.add( actor );
		actor.time += time;
		actor.onAdd();
		
		if (actor instanceof Char) {
			Char ch = (Char)actor;
			chars.add( ch );
			for (Buff buff : ch.buffs()) {
				add(buff);
			}
		}
	}
	
	public static synchronized void remove( Actor actor ) {
		
		if (actor != null) {
			all.remove( actor );
			chars.remove( actor );
			actor.onRemove();

			if (actor.id > 0) {
				ids.remove( actor.id );
			}
		}
	}

	//'freezes' a character in time for a specified amount of time
	//USE CAREFULLY! Manipulating time like this is useful for some gameplay effects but is tricky
	public static void delayChar( Char ch, float time ){
		ch.spendConstant(time);
		for (Buff b : ch.buffs()){
			b.spendConstant(time);
		}
	}
	
	public static synchronized Char findChar( int pos ) {
		for (Char ch : chars){
			if (ch.pos == pos)
				return ch;
		}
		return null;
	}

	public static synchronized Actor findById( int id ) {
		return ids.get( id );
	}

	public static synchronized HashSet<Actor> all() {
		return new HashSet<>(all);
	}

	public static synchronized HashSet<Char> chars() { return new HashSet<>(chars); }
}
