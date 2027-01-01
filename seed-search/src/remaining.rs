//! Remaining prepaint room rewards. Supplies are carried from the same seed's
//! floor schedule, not loaded from a Java fixture by the engine.
use super::*;
use super::layout::Supply;

fn take(supplies:&mut Vec<Supply>,rng:&mut Rng,kind:&str)->Option<String>{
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
fn bomb(rng:&mut Rng)->String{fixed(if rng.bounded(4)==0{"Bomb$DoubleBomb"}else{"Bomb"},1)}
fn main_mimic_reward(state:&mut RunState,rng:&mut Rng,depth:u32)->Item{
    let cat=[GOLD,MISSILE,ARMOR,WEAPON,RING][rng.bounded(5) as usize];
    if cat==GOLD{gold(rng,depth)}else{state.category(cat,rng,depth)}
}
fn fixed_item(cat:usize,slot:usize)->Item {plain(ItemId{category:cat,slot})}

#[derive(Default)]
pub struct RoomLoot {pub items:Option<Vec<String>>,pub carrier_extras:Vec<String>}
fn clean(mut item:Item)->Item{if item.cursed{item.effect="-";}item.cursed=false;item}
fn higher(state:&mut RunState,cat:usize,rng:&mut Rng,depth:u32)->Item{
    let id=resolve_at(cat,&mut state.decks,rng,((depth/5+1).min(4)) as usize);
    let mut item=clean(properties_at_depth(id,rng,depth));
    if rng.bounded(3)==0{item.level+=1;}
    item
}
impl RunState{
    pub fn room_with_supply(&mut self,seed:u64,depth:u32,ordinal:usize,name:&str,supplies:&mut Vec<Supply>)->Result<RoomLoot,String>{
        if let Some(items)=self.room(seed,depth,ordinal,name){return Ok(RoomLoot{items:Some(items),carrier_extras:Vec::new()})}
        let mut rng=Rng::game(floor_seed(seed,depth,0)^ROOM^STEP.wrapping_mul(ordinal as u64+1));
        let mut items=Vec::new();let mut carrier_extras=Vec::new();
        match name{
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
                items.push(fixed("CorpseDust",1));items.push(fixed("Gold",1));items.push(fixed("Gold",1));
                if rng.float()<=0.3{items.push(fixed("Gold",1));}
                if rng.float()<=0.3{items.push(fixed("Gold",1));}
                if rng.float()<=0.6{items.push(fields(self.random_general(&mut rng,depth)));}
                if rng.float()<=0.3{items.push(fields(self.category(ARMOR,&mut rng,depth)));}
            }
            "BlacksmithRoom"=>{
                for _ in 0..2{let cat=[ARMOR,WEAPON,MISSILE][rng.bounded(3) as usize];items.push(fields(self.category(cat,&mut rng,depth)));}
            }
            // Explicitly denote classes without a prepaint item plan.
            // Garden/plant/key/guide/paint-time sources must be audited separately;
            // this result does not assert that the final room is empty.
            "AquariumRoom"|"BurnedRoom"|"CircleBasinRoom"|"FissureRoom"|"GardenRoom"|"MagicWellRoom"|"MinefieldRoom"|"PlantsRoom"|"PlatformRoom"|"RegionDecoPatchRoom"|"RingRoom"|"SecretGardenRoom"|"SecretWellRoom"|"SewerPipeRoom"|"StripedRoom"|"WaterBridgeRoom"|"WeakFloorRoom"|"RegionDecoLineRoom"|"SegmentedRoom"|"PillarsRoom"|"CellBlockRoom"|"ChasmBridgeRoom"|"CaveRoom"|"RegionDecoBridgeRoom"|"CavesFissureRoom"|"CirclePitRoom"|"CircleWallRoom"|"HallwayRoom"|"LibraryHallRoom"|"LibraryRingRoom"|"StatuesRoom"|"SegmentedLibraryRoom"|"RuinsRoom"|"ChasmRoom"|"SkullsRoom"|"RitualSiteRoom"|"RotGardenRoom"|"AmbitiousImpRoom"|"DemonSpawnerRoom"=>{
                return Ok(RoomLoot::default());
            }
            n if n.ends_with("EntranceRoom")||n.ends_with("ExitRoom")=>return Ok(RoomLoot::default()),
            _=>return Err(format!("unsupported room source {name}")),
        }
        Ok(RoomLoot{items:Some(items),carrier_extras})
    }
}
