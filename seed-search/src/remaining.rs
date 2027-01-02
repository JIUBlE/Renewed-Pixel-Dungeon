//! Remaining prepaint room rewards. Supplies are carried from the same seed's
//! floor schedule, not loaded from a Java fixture by the engine.
use super::*;
use super::layout::Supply;

/// Fixed support items are distinct from room prizes and do not consume a deck.
pub(super) fn auxiliary(room:&str)->&'static [&'static str]{
    match room{
        "SecretRunestoneRoom"|"MassGraveRoom"|"StorageRoom"=>&["PotionOfLiquidFlame"],
        "SecretChestChasmRoom"|"TrapsRoom"=>&["PotionOfLevitation"],
        "ToxicGasRoom"=>&["PotionOfPurity"],
        "SentryRoom"=>&["PotionOfHaste"],
        "MagicalFireRoom"=>&["PotionOfFrost"],
        "PoolRoom"=>&["PotionOfInvisibility"],
        "RotGardenRoom"|"GardenRoom"|"LaboratoryRoom"|"ArmoryRoom"|"LibraryRoom"|"MagicWellRoom"|"CryptRoom"|"StatueRoom"|"TreasuryRoom"|"RunestoneRoom"=>&["IronKey"],
        "CrystalVaultRoom"|"CrystalChoiceRoom"=>&["CrystalKey","IronKey"],
        "CrystalPathRoom"=>&["CrystalKey","CrystalKey","CrystalKey"],
        "RitualSiteRoom"=>&["CeremonialCandle","CeremonialCandle","CeremonialCandle","CeremonialCandle"],
        _=>&[]
    }
}
fn take(supplies:&mut Vec<Supply>,rng:&mut Rng,kind:&str)->Option<ItemRecord>{
    let matches=|s:&Supply| match kind{
        "any"|"catalyst"=>matches!(s,Supply::Catalyst),
        "strength"=>matches!(s,Supply::Strength),
        "scroll"=>matches!(s,Supply::Upgrade),
        "stone"=>matches!(s,Supply::Enchantment|Supply::Intuition),
        _=>false
    };
    if let Some(i)=supplies.iter().position(matches){return Some(supplies.remove(i).fields())}
    if kind=="any"&&!supplies.is_empty(){
        let i=rng.bounded(supplies.len() as u32) as usize;
        return Some(supplies.remove(i).fields())
    }
    None
}
fn normal(rng:&mut Rng,min:u32,max:u32)->u32{min+((rng.float()+rng.float())*(max-min+1) as f32/2.) as u32}
fn bomb(rng:&mut Rng)->ItemRecord{fixed(if rng.bounded(4)==0{"Bomb$DoubleBomb"}else{"Bomb"},1)}
fn main_mimic_reward(state:&mut RunState,rng:&mut Rng,depth:u32)->Item{
    let cat=[GOLD,MISSILE,ARMOR,WEAPON,RING][rng.bounded(5) as usize];
    if cat==GOLD{gold(rng,depth)}else{state.category(cat,rng,depth)}
}
fn fixed_item(cat:usize,slot:usize)->Item {plain(ItemId{category:cat,slot})}

#[derive(Default)]
pub struct RoomLoot {pub items:Option<Vec<ItemRecord>>,pub carrier_extras:Vec<ItemRecord>}
fn clean(mut item:Item)->Item{if item.cursed{item.effect="-";}item.cursed=false;item}
fn higher(state:&mut RunState,cat:usize,rng:&mut Rng,depth:u32)->Item{
    let id=resolve_at(cat,&mut state.decks,rng,((depth/5+1).min(4)) as usize);
    let mut item=clean(properties_at_depth(id,rng,depth));
    if rng.bounded(3)==0{item.level+=1;}
    item
}
impl RunState{
    pub fn room_with_supply(&mut self,seed:u64,depth:u32,ordinal:usize,name:&str,supplies:&mut Vec<Supply>)->Result<RoomLoot,String>{
        self.room_with_supply_at(floor_seed(seed,depth,0),depth,ordinal,name,supplies)
    }
    pub(super) fn room_with_supply_at(&mut self,floor:u64,depth:u32,ordinal:usize,name:&str,supplies:&mut Vec<Supply>)->Result<RoomLoot,String>{
        let mut items=Vec::new();let mut carrier_extras=Vec::new();
        let planned=self.room_with_supply_into(floor,depth,ordinal,name,supplies,&mut items,&mut carrier_extras)?;
        Ok(RoomLoot{items:planned.then_some(items),carrier_extras})
    }
    /// Scan path reuses buffers; no heap allocation for the ordinary reward list.
    pub(super) fn room_with_supply_into(&mut self,floor:u64,depth:u32,ordinal:usize,name:&str,supplies:&mut Vec<Supply>,items:&mut Vec<ItemRecord>,carrier_extras:&mut Vec<ItemRecord>)->Result<bool,String>{
        items.clear();carrier_extras.clear();
        if self.room_at_into(floor,depth,ordinal,name,items){return Ok(true)}
        let mut rng=Rng::game(floor^ROOM^STEP.wrapping_mul(ordinal as u64+1));
        match name{
            "PlantsRoom"=>{
                for _ in 0..4{
                    let mut item=self.defaults(SEED,&mut rng,depth);
                    while item.name()=="Firebloom$Seed"{item=self.defaults(SEED,&mut rng,depth);}
                    items.push(fields(item));
                }
            }
            "ArmoryRoom"=>{
                let n=2+rng.bounded(2);let mut cats=[1.;4];
                for _ in 0..n{
                    let k=weighted(&cats,&mut rng);cats[k]=0.;
                    items.push(if k==0{bomb(&mut rng)}else{fields(self.category([GOLD,WEAPON,ARMOR,MISSILE][k],&mut rng,depth))});
                }
                if let Some(c)=take(supplies,&mut rng,"catalyst"){items.push(c);}
            }
            "LaboratoryRoom"=>{
                let n=normal(&mut rng,1,2);
                for _ in 0..n{
                    let prize=take(supplies,&mut rng,"catalyst").or_else(||take(supplies,&mut rng,"strength"));
                    items.push(prize.unwrap_or_else(||{let cat=[POTION,STONE][rng.bounded(2) as usize];fields(self.category(cat,&mut rng,depth))}));
                }
            }
            "LibraryRoom"|"RunestoneRoom"=>{
                let library=name=="LibraryRoom";
                let n=if library{normal(&mut rng,1,3)}else{normal(&mut rng,2,3)};
                let mut start=0;
                if library{items.push(fixed(if rng.bounded(2)==0{"ScrollOfIdentify"}else{"ScrollOfRemoveCurse"},1));start=1;}
                for _ in start..n{
                    let prize=take(supplies,&mut rng,"catalyst").or_else(||take(supplies,&mut rng,if library{"scroll"}else{"stone"}));
                    items.push(prize.unwrap_or_else(||fields(self.category(if library{SCROLL}else{STONE},&mut rng,depth))));
                }
            }
            "RitualEntranceRoom"|"RitualExitRoom"=>{}, // transitions do not place a prize
            "StudyRoom"|"RitualRoom"=>{
                let prize=if rng.bounded(2)==0{take(supplies,&mut rng,"any")}else{None};
                items.push(prize.unwrap_or_else(||{let cat=[POTION,SCROLL][rng.bounded(2) as usize];fields(self.category(cat,&mut rng,depth))}));
            }
            "SuspiciousChestRoom"=>{
                items.push(take(supplies,&mut rng,"any").unwrap_or_else(||fields(gold(&mut rng,depth))));
                if rng.float() < 1./3.{carrier_extras.push(fields(main_mimic_reward(self,&mut rng,depth)));}
            }
            "StorageRoom"|"MagicalFireRoom"=>{
                let pot=rng.bounded(2)==0;let n=3+rng.bounded(2);
                for i in 0..n{
                    if pot&&i==0{items.push(fixed("Honeypot",1));continue}
                    let prize=if rng.bounded(3)!=0{take(supplies,&mut rng,"any")}else{None};
                    items.push(prize.unwrap_or_else(||{let cat=[POTION,SCROLL,FOOD,GOLD][rng.bounded(4) as usize];fields(self.category(cat,&mut rng,depth))}));
                }
            }
            "ToxicGasRoom"=>{
                let amount=gold(&mut rng,depth).quantity*2;items.push(fixed("Gold",amount));
                for _ in 0..2{items.push(take(supplies,&mut rng,"catalyst").unwrap_or_else(||fields(gold(&mut rng,depth))));}
            }
            "TreasuryRoom"=>{
                let chest=rng.bounded(2)==0;let n=2+rng.bounded(2);
                for _ in 0..n{items.push(take(supplies,&mut rng,"catalyst").unwrap_or_else(||fields(gold(&mut rng,depth))));}
                for _ in 0..n{
                    if chest&&depth>1&&rng.float()<1./5.{carrier_extras.push(fields(main_mimic_reward(self,&mut rng,depth)));}
                }
                if !chest{for _ in 0..6{items.push(fixed("Gold",5+rng.bounded(8) as u16));}}
            }
            "PoolRoom"|"SentryRoom"|"TrapsRoom"=>{
                let use_supply=match name{"PoolRoom"=>rng.bounded(3)==0,"SentryRoom"=>rng.bounded(2)==0,_=>rng.bounded(3)!=0};
                let prize=if use_supply{take(supplies,&mut rng,"any")}else{None};
                items.push(prize.unwrap_or_else(||{
                    let cat=if name=="TrapsRoom"{[WEAPON,ARMOR][rng.bounded(2) as usize]}else{[WEAPON,WEAPON,MISSILE,ARMOR,ARMOR][rng.bounded(5) as usize]};
                    fields(higher(self,cat,&mut rng,depth))
                }));
            }
            "PitRoom"=>{
                let cat=match rng.bounded(3){0=>RING,1=>ARTIFACT,_=>[WEAPON,WEAPON,MISSILE,ARMOR,ARMOR][rng.bounded(5) as usize]};
                items.push(fields(self.category(cat,&mut rng,depth)));
                for _ in 0..1+rng.bounded(2){
                    let cat=[POTION,SCROLL,FOOD,GOLD][rng.bounded(4) as usize];items.push(fields(self.category(cat,&mut rng,depth)));
                }
            }
            "CrystalPathRoom"=>{
                let mut potions=Vec::new();let mut scrolls=Vec::new();
                // Generator.undoDrop's existing superclass guard makes these
                // concrete potion/scroll refunds no-ops (v5 compatibility).
                // Do not silently change the Java distribution here.
                fn unique(state:&mut RunState,cat:usize,items:&mut Vec<Item>,rng:&mut Rng,depth:u32){
                    loop{let r=state.category(cat,rng,depth);if !items.iter().any(|i|i.id==r.id){items.push(r);break}}
                }
                if rng.bounded(2)==0{unique(self,POTION,&mut potions,&mut rng,depth);rng.float();scrolls.push(fixed_item(SCROLL,11));}
                else{rng.float();potions.push(fixed_item(POTION,11));unique(self,SCROLL,&mut scrolls,&mut rng,depth);}
                for _ in 0..2{unique(self,POTION,&mut potions,&mut rng,depth);unique(self,SCROLL,&mut scrolls,&mut rng,depth);}
                fn val(i:&Item)->i32{let t=TABLES[i.id.category];(t.primary[i.id.slot]+t.secondary.unwrap()[i.id.slot]) as i32}
                potions.sort_by_key(|i|-val(i));scrolls.sort_by_key(|i|-val(i));
                items.extend(potions.into_iter().chain(scrolls).map(fields));
            }
            "MassGraveRoom"=>{
                items.push(ItemRecord{cursed:true,..fixed("CorpseDust",1)});items.push(fixed("Gold",1));items.push(fixed("Gold",1));
                if rng.float()<=0.3{items.push(fixed("Gold",1));}
                if rng.float()<=0.3{items.push(fixed("Gold",1));}
                if rng.float()<=0.6{items.push(fields(self.random_general(&mut rng,depth)));}
                if rng.float()<=0.3{items.push(fields(self.category(ARMOR,&mut rng,depth)));}
            }
            "ShopRoom"=>{
                self.shop_into(&mut rng,depth,items);return Ok(true);
            }
            "BlacksmithRoom"=>{
                for _ in 0..2{let cat=[ARMOR,WEAPON,MISSILE][rng.bounded(3) as usize];items.push(fields(self.category(cat,&mut rng,depth)));}
            }
            // Explicitly denote classes without a prepaint item plan.
            // Garden/plant/key/guide/paint-time sources must be audited separately;
            // this result does not assert that the final room is empty.
            "AquariumRoom"|"BurnedRoom"|"CircleBasinRoom"|"FissureRoom"|"GardenRoom"|"MagicWellRoom"|"MinefieldRoom"|"PlatformRoom"|"RegionDecoPatchRoom"|"RingRoom"|"SecretGardenRoom"|"SecretWellRoom"|"SewerPipeRoom"|"StripedRoom"|"WaterBridgeRoom"|"WeakFloorRoom"|"RegionDecoLineRoom"|"SegmentedRoom"|"PillarsRoom"|"CellBlockRoom"|"ChasmBridgeRoom"|"CaveRoom"|"RegionDecoBridgeRoom"|"CavesFissureRoom"|"CirclePitRoom"|"CircleWallRoom"|"HallwayRoom"|"LibraryHallRoom"|"LibraryRingRoom"|"StatuesRoom"|"SegmentedLibraryRoom"|"RuinsRoom"|"ChasmRoom"|"SkullsRoom"|"RitualSiteRoom"|"RotGardenRoom"|"AmbitiousImpRoom"|"DemonSpawnerRoom"=>{
                return Ok(false);
            }
            n if n.ends_with("EntranceRoom")||n.ends_with("ExitRoom")=>return Ok(false),
            _=>return Err(format!("unsupported room source {name}")),
        }
        Ok(true)
    }
}


// Equipment classes, leveled formula and all rolls from the experimental v5 game.
pub(super) fn good_except(rng:&mut Rng,armor:bool,old:&str)->&'static str{
    let kind=weighted(&[50.,40.,10.],rng);
    let list=if armor{[ARMOR_COMMON,ARMOR_UNCOMMON,ARMOR_RARE][kind]}else{[WEAPON_COMMON,WEAPON_UNCOMMON,WEAPON_RARE][kind]};
    let count=list.iter().filter(|&&e|e!=old).count();
    let mut keep=rng.bounded(count as u32) as usize;
    for &x in list{if x!=old{if keep==0{return x}keep-=1;}}
    unreachable!()
}
impl RunState{
    fn shop_into(&mut self,rng:&mut Rng,depth:u32,items:&mut Vec<ItemRecord>){
        assert!(matches!(depth,6|11|16));
        let tier=(depth/5) as usize;
        let mut weapon=self.category(WEP_T1+tier,rng,depth);
        let mut missile=self.category(MIS_T1+tier,rng,depth);
        weapon.level=0;weapon.cursed=false;weapon.effect="-";
        missile.level=0;missile.cursed=false;missile.effect="-";
        items.extend([fields(plain(ItemId{category:ARMOR,slot:tier})),fields(weapon),fields(missile)]);
        const DARTS:[&str;12]=["RotDart","HealingDart","DisplacingDart","ChillingDart","IncendiaryDart","PoisonDart","AdrenalineDart","BlindingDart","ShockingDart","ParalyticDart","CleansingDart","HolyDart"];
        let seed=self.defaults(SEED,rng,depth);items.push(fixed(DARTS[seed.id.slot],2));
        items.push(fixed("Alchemize",2+rng.bounded(2) as u16));
        // Starting Warrior, no items collected or discarded en route.
        // Bag selection is profile-dependent; this is the explicit fixture profile.
        items.push(fixed(["PotionBandolier","MagicalHolster","ScrollHolder"][tier-1],1));
        items.push(fixed("PotionOfHealing",1));
        for _ in 0..2{items.push(fields(self.defaults(POTION,rng,depth)));}
        for s in ["ScrollOfIdentify","ScrollOfRemoveCurse","ScrollOfMagicMapping"]{items.push(fixed(s,1));}
        for _ in 0..2{let cat=if rng.bounded(2)==0{POTION}else{SCROLL};items.push(fields(self.defaults(cat,rng,depth)));}
        items.push(fixed("SmallRation",1));items.push(fixed("SmallRation",1));
        items.push(fixed(["Bomb","Bomb$DoubleBomb","Bomb$DoubleBomb","Honeypot"][rng.bounded(4) as usize],1));
        items.push(fixed("Ankh",1));items.push(fixed("StoneOfAugmentation",1));
        let rare=match rng.bounded(10){
            roll@0..=2=>{let mut r=self.category([WAND,RING,ARTIFACT][roll as usize],rng,depth);if roll<2{r.level=0;}r.cursed=false;fields(r)}
            _=>fixed("Stylus",1)
        };
        items.push(rare);
        let mut nested=Rng::game(rng.long());
        for i in (1..items.len()).rev(){items.swap(i,nested.bounded(i as u32+1) as usize);}
    }
    pub fn regional_quest(&mut self,name:&str,mut rng:Rng,depth:u32)->(Vec<ItemRecord>,String){
        match name{
            "Wandmaker"=>{
                let mut a=self.category(WAND,&mut rng,depth);a.cursed=false;a.level+=1;rng.bounded(3);
                let mut b=self.category(WAND,&mut rng,depth);
                while b.id==a.id{b=self.category(WAND,&mut rng,depth);}
                b.cursed=false;b.level+=1;rng.bounded(3);
                (vec![fields(a),fields(b)],"-".into())
            }
            "Blacksmith"=>{
                // Java passes its true useDecks parameter to randomWeapon's
                // useDefaults parameter; preserve the actual v5 source behavior.
                let a=self.defaults(WEAPON,&mut rng,15);
                let mut b=self.defaults(WEAPON,&mut rng,15);
                while b.id==a.id{b=self.defaults(WEAPON,&mut rng,15);}
                let c=self.defaults(MISSILE,&mut rng,15);
                let d=self.category(ARMOR,&mut rng,15);
                let roll=rng.float();
                let lvl=if roll<0.3{0}else if roll<0.75{1}else if roll<0.95{2}else{3};
                let items=[a,b,c,d].map(|mut i|{i.level=lvl;i.effect="-";i.cursed=false;fields(i)});
                let ench=good_effect(&mut rng,false);let glyph=good_effect(&mut rng,true);
                let (ench,glyph)=if rng.float()>0.3{("-","-")}else{(ench,glyph)};
                (items.into_iter().collect(),format!("{ench},{glyph}"))
            }
            "Imp"=>{
                let mut a=if let Some(slot)=self.decks.draw(ARTIFACT){
                    let mut i=properties_at_depth(ItemId{category:ARTIFACT,slot},&mut rng,depth);
                    i.level=match i.name(){"TimekeepersHourglass"|"EtherealChains"=>3,"SandalsOfNature"=>2,_=>5};i
                }else{let mut i=self.category(RING,&mut rng,depth);i.level=2+rng.bounded(3) as u8;i};
                let mut b=self.category(RING,&mut rng,depth);
                while b.id==a.id{b=self.category(RING,&mut rng,depth);}
                b.level=2+rng.bounded(3) as u8;a.cursed=false;b.cursed=false;
                let mut items=vec![fields(a),fields(b)];
                let (c1,c2)=if rng.bounded(2)==0{(WEP_T5,MIS_T4)}else{(MIS_T5,WEP_T4)};
                for (cat,base) in [(c1,2),(c2,3)]{
                    let mut i=self.category(cat,&mut rng,depth);
                    i.effect=good_except(&mut rng,false,i.effect);i.level=base+rng.bounded(3) as u8;i.cursed=false;
                    items.push(fields(i));
                }
                let mut armor=plain(ItemId{category:ARMOR,slot:4});
                armor.effect=good_effect(&mut rng,true);armor.level=2+rng.bounded(3) as u8;items.push(fields(armor));
                let mut wand=self.category(WAND,&mut rng,depth);wand.level=2+rng.bounded(3) as u8;wand.cursed=false;items.push(fields(wand));
                (items,"-".into())
            }
            _=>panic!("unknown quest {name}")
        }
    }
}
