//! Independent v5 planned room source primitives for the base no-trinket profile.
//! See world.rs for the seed-only room, supply and deck state machine.
use super::*;
use std::fmt::Write;
const ROOM:u64=0x524f4f4d4c4f4f32;
const QUEST:u64=0x51554553544c4f33;
const CONTAINER:u64=0x434f4e5441494e33;

pub struct RunState { general:General, decks:Decks }
impl RunState {
    pub fn new(seed:u64)->Self { Self{general:General::new(seed),decks:Decks::new(seed)} }
    /// Exactly match the general draw, including the source-local RNG consumption
    /// of scroll/potion exotic checks (always false for this profile).
    fn random_general(&mut self,rng:&mut Rng,depth:u32)->Item {
        let cat=self.general.draw(rng);
        let id=resolve_at(cat,&mut self.decks,rng,(depth/5) as usize);
        if id.category==POTION||id.category==SCROLL {rng.float();}
        properties_at_depth(id,rng,depth)
    }
    fn category(&mut self,cat:usize,rng:&mut Rng,depth:u32)->Item {
        let id=resolve_at(cat,&mut self.decks,rng,(depth/5) as usize);
        if id.category==POTION||id.category==SCROLL {rng.float();}
        properties_at_depth(id,rng,depth)
    }
    fn defaults(&mut self,cat:usize,rng:&mut Rng,depth:u32)->Item {
        if cat==ARTIFACT||cat==ARMOR||cat==GOLD{return self.category(cat,rng,depth)}
        let tier=|r:&mut Rng|weighted(&TIER_WEIGHTS[(depth/5).min(4) as usize],r);
        let cat=match cat {WEAPON=>WEP_T1+tier(rng),MISSILE=>MIS_T1+tier(rng),c=>c};
        let table=TABLES[cat];
        let slot=if let Some(b)=table.secondary {
            let mut weights=[0.0;32];
            for(i,(&a,&b))in table.primary.iter().zip(b).enumerate(){weights[i]=a+b;}
            weighted(&weights[..table.primary.len()],rng)
        }else{weighted(table.primary,rng)};
        properties_at_depth(ItemId{category:cat,slot},rng,depth)
    }
    pub fn natural(&mut self,seed:u64,depth:u32,large:bool)->([Option<Item>;7],usize){
        self.natural_at(floor_seed(seed,depth,0),depth,large)
    }
    fn natural_at(&mut self,floor:u64,depth:u32,large:bool)->([Option<Item>;7],usize){
        assert!((1..=24).contains(&depth)&&depth%5!=0);
        let n=count(floor)+if large{2}else{0};
        let mut result=[None;7];
        for (i,slot) in result[..n].iter_mut().enumerate(){
            let mut rng=item_rng(floor,i);
            *slot=Some(if let Some(target)=self.decks.query{
                let cat=self.general.draw(&mut rng);
                let id=resolve_at(cat,&mut self.decks,&mut rng,(depth/5) as usize);
                if id.category==target{
                    if matches!(id.category,POTION|SCROLL){rng.float();}
                    properties_at_depth(id,&mut rng,depth)
                }else{
                    // The primary stream is independent of the carrier stream.
                    // Only the actual category and equipment level control
                    // carrier selection or its later RNG consumption.
                    let mut item=plain(id);
                    item.level=match id.category{
                        WEP_T1..=WEP_T5|MIS_T1..=MIS_T5|ARMOR=>level(&mut rng,4),
                        WAND|RING=>level(&mut rng,3),
                        _=>0
                    };
                    item
                }
            }else{self.random_general(&mut rng,depth)});
        }
        (result,n)
    }
    /// Carrier selection precedes all geometry. Returns the primary (possibly
    /// enhanced) and an optional additional item, never rolls unrelated draws.
    pub fn container(&mut self,seed:u64,depth:u32,ordinal:usize,primary:Item)->(&'static str,[Option<Item>;2]){
        self.container_at(floor_seed(seed,depth,0),depth,ordinal,primary)
    }
    fn container_at(&mut self,floor:u64,depth:u32,ordinal:usize,primary:Item)->(&'static str,[Option<Item>;2]){
        let mut rng=Rng::game(floor^CONTAINER^STEP.wrapping_mul(ordinal as u64+1));
        let mut kind=match rng.bounded(20){
            0=>"SKELETON",
            1..=4=>{rng.float();"CHEST"},
            5=>if depth>1{"Mimic"}else{"CHEST"},
            _=>"HEAP"
        };
        if kind!="Mimic" {
            let upgradable=equipment(primary.id.category)&&primary.id.category!=ARTIFACT;
            if (primary.id.category==ARTIFACT && rng.bounded(2)==0)
             || (upgradable && rng.bounded(4-u32::from(primary.level))==0) {
                kind=if depth>1 && rng.float()<0.1 {"GoldenMimic"}else{"LOCKED_CHEST"};
            }
        }
        let mut out=[Some(primary),None];
        if kind=="Mimic"||kind=="GoldenMimic" {
            let cat=[GOLD,MISSILE,ARMOR,WEAPON,RING][rng.bounded(5) as usize];
            out[1]=Some(if cat==GOLD{gold(&mut rng,depth)}else{self.category(cat,&mut rng,depth)});
            if kind=="GoldenMimic" {
                for item in out.iter_mut().flatten() {
                    if equipment(item.id.category){
                        if item.cursed {item.effect="-";}
                        item.cursed=false;
                        if item.id.category!=ARTIFACT && item.level==0 && rng.bounded(2)==0 {
                            item.level=1;
                            if matches!(item.id.category,WAND|RING) {rng.bounded(3);}
                        }
                    }
                }
            }
        }
        (kind,out)
    }
    /// Quest state is a carried boolean, independent of Java's oracle output.
    pub fn ghost(&mut self,seed:u64,depth:u32,spawned:&mut bool)->Option<([Item;2],&'static str,&'static str)> {
        self.ghost_at(floor_seed(seed,depth,0),depth,spawned)
    }
    fn ghost_at(&mut self,floor:u64,depth:u32,spawned:&mut bool)->Option<([Item;2],&'static str,&'static str)> {
        let mut rng=Rng::game(floor^QUEST);
        if *spawned||depth==1||rng.bounded(5-depth)!=0{return None}
        *spawned=true;
        let weights=[0.0,10.0,6.0,3.0,1.0];
        let armor=ItemId{category:ARMOR,slot:weighted(&weights,&mut rng)};
        let tier=weighted(&weights,&mut rng);
        let mut weapon=self.category(WEP_T1+tier,&mut rng,depth);
        let roll=rng.float();
        let lvl=if roll<0.5{0}else if roll<0.8{1}else if roll<0.95{2}else{3};
        weapon.level=lvl;weapon.cursed=false;weapon.effect="-";
        let mut armor=plain(armor);armor.level=lvl;
        let enchant=good_effect(&mut rng,false);
        let glyph=good_effect(&mut rng,true);
        let (enchant,glyph)=if rng.float()>0.2{("-","-")}else{(enchant,glyph)};
        Some(([weapon,armor],enchant,glyph))
    }
    /// Independent source rules where the room type is already known. Unknown
    /// sources return None; a whole-floor search must not treat these as empty.
    pub fn room(&mut self,seed:u64,depth:u32,ordinal:usize,name:&str)->Option<Vec<ItemRecord>> {
        self.room_at(floor_seed(seed,depth,0),depth,ordinal,name)
    }
    fn room_at(&mut self,floor:u64,depth:u32,ordinal:usize,name:&str)->Option<Vec<ItemRecord>> {
        let mut items=Vec::new();
        if self.room_at_into(floor,depth,ordinal,name,&mut items){Some(items)}else{None}
    }
    pub(super) fn room_at_into(&mut self,floor:u64,depth:u32,ordinal:usize,name:&str,items:&mut Vec<ItemRecord>)->bool {
        let mut rng=Rng::game(floor^ROOM^STEP.wrapping_mul(ordinal as u64+1));
        match name {
            "GrassyGraveRoom"|"SecretSummoningRoom"=>items.push(fields(self.random_general(&mut rng,depth))),
            "SecretHoardRoom"=>{
                let total=(0..8).map(|_|gold(&mut rng,depth).quantity).sum();
                items.push(fixed("Gold",total));
            }
            "SecretRunestoneRoom"=>{
                for _ in 0..2 {items.push(fields(self.defaults(STONE,&mut rng,depth)));}
                items.push(fixed("StoneOfEnchantment",1));
            }
            "SecretArtilleryRoom"=>{
                items.push(fixed("Bomb$DoubleBomb",1));
                for _ in 0..2 {items.push(fields(self.defaults(MISSILE,&mut rng,depth)));}
            }
            "SecretLarderRoom"=>{
                let mut extra=150*(1+depth/5);
                while extra>0 {if extra>=450{items.push(fixed("Pasty",1));extra-=450;}else{items.push(fixed("ChargrilledMeat",1));extra-=150;}}
            },
            "SecretHoneypotRoom"=>{
                items.push(fixed("Honeypot$ShatteredPot",1));
                items.push(fixed("Honeypot",1));
                items.push(fixed(if rng.bounded(4)==0{"Bomb$DoubleBomb"}else{"Bomb"},1));
            }
            "SecretChestChasmRoom"=>{
                // defaultCatProbs is the sum of both general card tables.
                let mut weights=[0.0;N];
                for cat in 0..N{weights[cat]=f32::from(GENERAL_FIRST[cat]+GENERAL_SECOND[cat]);}
                for _ in 0..4{
                    let cat=weighted(&weights,&mut rng);
                    items.push(fields(self.defaults(cat,&mut rng,depth)));
                }
            }
            "SecretMazeRoom"=>{
                let weapon=rng.bounded(2)==0;
                let tier=weighted(&TIER_WEIGHTS[((depth/5+1).min(4)) as usize],&mut rng);
                let mut item=if weapon{self.defaults(WEP_T1+tier,&mut rng,depth)}
                    else{properties_at_depth(ItemId{category:ARMOR,slot:tier},&mut rng,depth)};
                if item.cursed{item.effect="-";} item.cursed=false;
                if rng.bounded(3)==0{item.level+=1;}
                items.push(fields(item));
            }
            "CryptRoom"|"SacrificeRoom"=>{
                let armor=name=="CryptRoom";
                let tier=weighted(&TIER_WEIGHTS[((depth/5+1).min(4)) as usize],&mut rng);
                let mut item=if armor{properties_at_depth(ItemId{category:ARMOR,slot:tier},&mut rng,depth)}
                    else{self.category(WEP_T1+tier,&mut rng,depth)};
                let curses=if armor{ARMOR_CURSES}else{WEAPON_CURSES};
                let curse=curses[rng.bounded(curses.len() as u32) as usize];
                if !item.cursed{
                    item.level+=1;
                    if item.effect=="-"{item.effect=curse;}
                }
                item.cursed=true;
                items.push(fields(item));
            }
            "StatueRoom"=>{
                let armored=rng.float()<0.1;
                let mut rng=Rng::game(rng.long());
                let mut weapon=self.category(WEAPON,&mut rng,depth);
                weapon.cursed=false;weapon.effect=good_effect(&mut rng,false);
                items.push(fields(weapon));
                if armored{
                    let mut armor=self.category(ARMOR,&mut rng,depth);
                    armor.cursed=false;armor.effect=good_effect(&mut rng,true);
                    items.push(fields(armor));
                }
            }
            "CrystalChoiceRoom"=>{
                let count=3+((rng.float()+rng.float())*2./2.) as usize;
                for _ in 0..count{
                    let cat=[POTION,SCROLL][rng.bounded(2) as usize];
                    items.push(fields(self.category(cat,&mut rng,depth)));
                }
                let cat=[WAND,RING,ARTIFACT][rng.bounded(3) as usize];
                items.push(fields(self.category(cat,&mut rng,depth)));
            }
            "CrystalVaultRoom"=>{
                let mut cats=[WAND,RING,ARTIFACT];
                // Collections.shuffle (the Java list overload) iterates backwards.
                for i in (1..cats.len()).rev(){cats.swap(i,rng.bounded(i as u32+1) as usize);}
                let a=self.category(cats[0],&mut rng,depth);
                let mut b=self.category(cats[1],&mut rng,depth);
                if rng.float()<0.1{b.cursed=false;}
                items.push(fields(a));items.push(fields(b));
            }

            "SecretLibraryRoom"|"SecretLaboratoryRoom"=>{
                let potion=name=="SecretLaboratoryRoom";
                // Same class-name sort and removal-without-replacement as Java.
                let (cat,weights)=if potion {
                    for _ in 0..2{items.push(fixed("EnergyCrystal",3+rng.bounded(3) as u16));}
                    (POTION,vec![0.,1.,2.,3.,3.,3.,4.,4.,4.,4.,4.,6.])
                }else{(SCROLL,vec![0.,1.,2.,3.,3.,3.,4.,4.,4.,4.,4.,6.])};
                let n=2+rng.bounded(2);
                let mut order:Vec<usize>=(0..weights.len()).filter(|&i|weights[i]>0.).collect();
                order.sort_unstable_by_key(|&i|TABLES[cat].names[i]);
                let mut sorted:Vec<f32>=order.iter().map(|&i|weights[i]).collect();
                for _ in 0..n{
                    let k=weighted(&sorted,&mut rng);
                    sorted[k]=0.;
                    let slot=order[k];
                    rng.float(); // experimental profile has no Exotic Crystals
                    items.push(fields(plain(ItemId{category:cat,slot})));
                }

            }
            _=>return false
        }
        true
    }
    // This parser is only a bridge for the source-component fixture.
    fn from_fixture(seed:u64,s:&str)->Self {
        let mut parts=s.split(';');
        let (first,values)=parts.next().unwrap().split_once(':').unwrap();
        let weights:Vec<u8>=values.split(',').map(|w|w.parse().unwrap()).collect();
        let weights:[u8;N]=weights.try_into().unwrap();
        let mut result=Self{general:General{first:first=="1",total:weights.iter().map(|&w|u16::from(w)).sum(),weights,fast:false,lanes:0},decks:Decks::new(seed)};
        for part in parts {
            let f:Vec<_>=part.split(':').collect();
            let cat:usize=f[0].parse().unwrap();
            let weights:Vec<f32>=f[3].split(',').map(|w|w.parse().unwrap()).collect();
            result.decks.cards[cat]=Some(Cards::from_snapshot(&weights,f[1]=="1",category_seed(seed,cat),f[2].parse().unwrap()));
        }
        result
    }
    fn fixture(&self)->String {
        fn write_weights(s:&mut String,w:&[u8]){for (i,x) in w.iter().enumerate(){if i>0{s.push(',')}write!(s,"{x}").unwrap();}}
        let mut s=format!("{}:",self.general.first as u8);
        write_weights(&mut s,&self.general.weights);
        for cat in 0..N {
            if let Some(state)=&self.decks.cards[cat]{
                let (alternate,drawn,weights)=state.snapshot();
                write!(s,";{cat}:{}:{drawn}:",alternate as u8).unwrap();write_weights(&mut s,weights);
            }
        }
        s
    }
}
fn equipment(cat:usize)->bool{matches!(cat,WEP_T1..=WEP_T5|ARMOR|MIS_T1..=MIS_T5|WAND|RING|ARTIFACT)}
fn plain(id:ItemId)->Item{Item{id,level:0,cursed:false,effect:"-",gold:0,quantity:1}}
fn gold(rng:&mut Rng,depth:u32)->Item{properties_at_depth(ItemId{category:GOLD,slot:0},rng,depth)}
fn good_effect(rng:&mut Rng,armor:bool)->&'static str{
    let kind=weighted(&[50.,40.,10.],rng);
    let list=if armor{[ARMOR_COMMON,ARMOR_UNCOMMON,ARMOR_RARE][kind]}else{[WEAPON_COMMON,WEAPON_UNCOMMON,WEAPON_RARE][kind]};
    list[rng.bounded(list.len() as u32) as usize]
}
/// Value-only result; serialization belongs to the audit boundary, not scanning.
#[derive(Clone,Copy,Debug,PartialEq,Eq)]
pub struct ItemRecord{
    pub name:&'static str,pub level:u8,pub cursed:bool,pub effect:&'static str,pub gold:u16,pub quantity:u16,
}
impl std::fmt::Display for ItemRecord{
    fn fmt(&self,f:&mut std::fmt::Formatter<'_>)->std::fmt::Result{
        write!(f,"{},{},{},{},{},{}",self.name,self.level,self.cursed as u8,self.effect,self.gold,self.quantity)
    }
}
fn fields(i:Item)->ItemRecord {
    ItemRecord{name:i.name(),level:i.level,cursed:i.cursed,effect:i.effect,gold:i.gold,quantity:i.quantity}
}
fn fixed(name:&'static str,quantity:u16)->ItemRecord{
    ItemRecord{name,level:0,cursed:false,effect:"-",gold:if name=="Gold"{quantity}else{0},quantity}
}
#[cfg(test)]
fn join_records(items:impl IntoIterator<Item=ItemRecord>)->String {
    let mut out=String::new();
    for (i,item) in items.into_iter().enumerate(){if i>0{out.push(';');}write!(out,"{item}").unwrap();}
    out
}

#[cfg(test)]
mod tests{
    use super::*;
    use std::collections::BTreeMap;
    #[test]
    #[ignore="requires real-game source fixture"]
    fn java_sewer_sources(){
        use std::io::BufRead;
        let file=std::fs::File::open(std::env::var("RENEWED_SOURCE_VECTORS").unwrap()).unwrap();
        let mut lines=std::io::BufReader::new(file).lines();
        assert_eq!(lines.next().unwrap().unwrap(),"seed\tdepth\tlarge\tsource\tordinal\tbefore\tafter\titems\textra");
        let mut counts=BTreeMap::new();
        let mut skipped=BTreeMap::new();
        let mut errors=BTreeMap::new();
        let mut seed_count=0;
        let mut previous_seed=None;
        let mut current_natural=[None;7];
        let mut ghost=false;
        let mut floors=0;
        for row in lines{
            let row=row.unwrap();
            let f:Vec<_>=row.split('\t').collect();
            assert_eq!(f.len(),9);
            let seed:u64=f[0].parse().unwrap();
            let depth:u32=f[1].parse().unwrap();
            let source=f[3];
            let ordinal:i32=f[4].parse().unwrap();
            if Some(seed)!=previous_seed {previous_seed=Some(seed);seed_count+=1;ghost=false;}
            let mut state=RunState::from_fixture(seed,f[5]);
            let (pred,extra):(Vec<ItemRecord>,String)=match source {
                "Natural"=>{
                    let (items,_)=state.natural(seed,depth,f[2]=="1");
                    current_natural=items;floors+=1;
                    (items.into_iter().flatten().map(fields).collect::<Vec<_>>(),"-".to_string())
                }
                "NaturalContainer"=>{
                    let (kind,items)=state.container(seed,depth,ordinal as usize,current_natural[ordinal as usize].unwrap());
                    (items.into_iter().flatten().map(fields).collect(),kind.to_string())
                }
                "Ghost"=>match state.ghost(seed,depth,&mut ghost){
                    Some((items,enchant,glyph))=>(items.into_iter().map(fields).collect(),format!("{enchant},{glyph}")),
                    None=>(Vec::new(),"-,-".to_string())
                }
                name=>match state.room(seed,depth,ordinal as usize,name){
                    Some(items)=>(items,"-".to_string()),
                    None=>{*skipped.entry(name.to_string()).or_insert(0usize)+=1;continue}
                }
            };
            let actual_items=join_records(pred);
            let deck_matches=state.fixture()==f[6];
            if actual_items!=f[7]||extra!=f[8]||!deck_matches{
                let n=errors.entry(source.to_string()).or_insert(0usize);
                if *n<3 {eprintln!("MISMATCH seed={seed} depth={depth} source={source} ordinal={ordinal} items rust={actual_items} java={} metadata rust={extra} java={} deck_matches={deck_matches}",f[7],f[8]);}
                *n+=1;
            }else{
                *counts.entry(source.to_string()).or_insert(0usize)+=1;
            }
        }
        assert_eq!(seed_count,10000);
        assert_eq!(floors,40000);
        assert_eq!(counts.get("Ghost").copied().unwrap_or(0)+errors.get("Ghost").copied().unwrap_or(0),40000);
        println!("MATCH: {seed_count} seeds, {floors} source-planned floors; independent item, metadata and post-deck checks: {counts:?}");
        println!("NOT IMPLEMENTED (room identities from Java fixture; no seed-only whole-floor claim): {skipped:?}");
        assert!(errors.is_empty(),"source comparison failures: {errors:?}");
    }
}

#[path="layout.rs"]
pub mod layout;
#[path="remaining.rs"]
pub mod remaining;

#[cfg(test)]
mod independent_tests {
    use super::*;
    use super::layout::{LayoutRun,Feeling,Supply};
    #[test]
    #[ignore="requires the Java four-floor source reference"]
    fn java_seed_only_sewer(){
        use std::io::BufRead;
        let file=std::fs::File::open(std::env::var("RENEWED_SOURCE_VECTORS").unwrap()).unwrap();
        let mut rows=std::io::BufReader::new(file).lines();
        assert_eq!(rows.next().unwrap().unwrap(),"seed\tdepth\tlarge\tsource\tordinal\tbefore\tafter\titems\textra");
        let mut current_seed=None;
        let mut state=RunState::new(0);let mut layout=LayoutRun::new(0);
        let mut ghost=false;let mut feeling=Feeling::None;let mut supply:Vec<Supply>=Vec::new();let mut rooms=Vec::new();
        let mut natural=[None;7];let mut seen=0;let mut floors=0;let mut failures=0;let mut failed_seeds=0;let mut seeds=0;
        let mut broken=false;let mut next_room=0;let mut extras:Vec<ItemRecord>=Vec::new();
        for row in rows {
            let row=row.unwrap();let f:Vec<_>=row.split('\t').collect();let seed=f[0].parse::<u64>().unwrap();let depth=f[1].parse::<u32>().unwrap();
            if current_seed!=Some(seed){
                current_seed=Some(seed);state=RunState::new(seed);layout=LayoutRun::new(seed);ghost=false;broken=false;seeds+=1;
                // Fill all 19 seeded decks for exact audit serialization only.
                for cat in 0..N{
                    let t=TABLES[cat];if t.primary.is_empty(){continue}
                    let s=category_seed(seed,cat);let alt=t.secondary.is_some()&&Rng::game(s^ALT).bounded(2)==0;
                    state.decks.cards[cat]=Some(Cards::new(t.primary,t.secondary,alt,s));
                }
            }
            if broken{continue}
            let source=f[3];let ordinal=f[4].parse::<i32>().unwrap();
            let (items,extra)=match source{
                "Supply"=>{
                    let (v,s)=layout.supplies(&mut state,depth);feeling=v;supply=s;next_room=0;
                    rooms=layout.rooms(depth,feeling);
                    floors+=1;
                    (join_records(supply.iter().map(|&i|i.fields())),feeling.name().to_string())
                }
                "Natural"=>{
                    let (items,_)=state.natural(seed,depth,feeling==Feeling::Large);natural=items;
                    (join_records(items.into_iter().flatten().map(fields)),"-".to_string())
                }
                "NaturalContainer"=>{
                    let (kind,items)=state.container(seed,depth,ordinal as usize,natural[ordinal as usize].unwrap());
                    (join_records(items.into_iter().flatten().map(fields)),kind.to_string())
                }
                "Ghost"=>match state.ghost(seed,depth,&mut ghost){
                    Some((items,a,b))=>(join_records(items.into_iter().map(fields)),format!("{a},{b}")),
                    None=>(String::new(),"-,-".to_string())
                },
                "RoomCarrier"=>(join_records(std::mem::take(&mut extras)),(next_room-1).to_string()),
                "RoomAux"=>(join_records(super::remaining::auxiliary(rooms[ordinal as usize]).iter().map(|&name|fixed(name,1))),"-".into()),
                "SupplyLeft"=>(join_records(supply.iter().map(|&s|s.fields())),"-".into()),
                _=>{
                    if rooms.get(next_room).copied()!=Some(source){
                        if failures<10{eprintln!("ROOM ORDER seed={seed} depth={depth} ord={ordinal}: rust={:?} java={source}",rooms.get(next_room));}
                        broken=true;failures+=1;failed_seeds+=1;continue
                    }
                    next_room+=1;
                    let loot=state.room_with_supply(seed,depth,ordinal as usize,rooms[ordinal as usize],&mut supply).unwrap();
                    extras=loot.carrier_extras;
                    (loot.items.map_or("?".to_string(),|x|join_records(x)),"-".to_string())
                }
            };
            let deck_ok=state.fixture()==f[6];
            if items!=f[7]||extra!=f[8]||!deck_ok {
                if failures<10{eprintln!("SEED ONLY MISMATCH seed={seed} depth={depth} source={source} ordinal={ordinal} rust={items} java={} metadata={extra}/{} deck={deck_ok}",f[7],f[8]);}
                broken=true;failures+=1;failed_seeds+=1;
            }else{seen+=1;}
        }
        println!("SEED_ONLY_SEWER seeds={seeds} floor_starts={floors} matched_source_records={seen} mismatched_seeds={failed_seeds}");
        assert_eq!(seeds,10000);assert_eq!(failed_seeds,0);assert_eq!(floors,40000);
    }
}

#[path="world.rs"]
pub mod world;
#[path="artifact.rs"]
mod artifact;

#[path="side.rs"]
pub mod side;
