//! v5 exact first-floor natural-primary prediction; no map or game objects.
//! Assumes the base no-trinket starting profile. Room/quest rewards are not
//! searched by this module, and later floors require their preceding draws.
use crate::{catalog::*, deck::Cards, prefilter::floor_seed, rng::Rng};

const GENERAL: u64=0x47454e4552414c35;
const DECK: u64=0x4445434b53454535;
const ALT: u64=0x414c5445524e4135;
const ITEM: u64=0x4e41544954454d35;
const NATURAL: u64=0x4e41545552414c31;
const STEP: u64=0x9e3779b97f4a7c15;
const CATEGORIES: [usize;10]=[WEAPON,ARMOR,MISSILE,WAND,RING,ARTIFACT,POTION,SEED,SCROLL,STONE];
// GOLD is the last positive general category.
#[inline]
fn category_seed(seed:u64,cat:usize)->u64 { seed^DECK^STEP.wrapping_mul(cat as u64+1) }
#[inline]
fn item_rng(floor:u64,i:usize)->Rng { Rng::game(floor^ITEM^STEP.wrapping_mul(i as u64+1)) }
#[inline]
fn count(floor:u64)->usize {
    let n=Rng::game(floor^NATURAL).float()*10.0;
    if n<6.0 {3} else if n<9.0 {4} else {5}
}
#[inline]
fn weighted(weights:&[f32],rng:&mut Rng)->usize {
    let total: f32=weights.iter().sum();
    let target=rng.float()*total;
    let mut sum=0.0;
    for (i,&w) in weights.iter().enumerate(){ sum+=w; if target<sum{return i} }
    unreachable!("positive weight table")
}
// Parallel cumulative thresholds, identical to the integer card table. The
// sixth bit of every lane is a borrow guard. Gold comes after the ten lanes.
const fn general_lane_ones()->u64{let mut i=0;let mut mask=0;while i<10{mask|=1u64<<(6*i);i+=1;}mask}
const GENERAL_LANE_ONES:u64=general_lane_ones();
const GENERAL_LANE_HIGH:u64=GENERAL_LANE_ONES<<5;
fn general_lanes(weights:&[u8;N])->u64{
    let mut acc=0u64;let mut total=0u8;
    for(i,cat)in CATEGORIES.into_iter().enumerate(){total+=weights[cat];assert!(total<32);acc|=(total as u64)<<(6*i);}
    acc
}
struct General { weights:[u8;N], first:bool,total:u16, fast:bool, lanes:u64 }
impl General {
    #[inline] fn new(seed:u64)->Self {
        let first=Rng::game(seed^GENERAL).bounded(2)==0;
        let weights=if first { GENERAL_FIRST } else { GENERAL_SECOND };
        let total=weights.iter().map(|&x|u16::from(x)).sum();
        Self{weights,first,total,fast:false,lanes:0}
    }
    #[inline] fn draw(&mut self,rng:&mut Rng)->usize {
        if self.total==0 {
            self.first=!self.first;
            self.weights=if self.first{GENERAL_FIRST}else{GENERAL_SECOND};
            self.total=self.weights.iter().map(|&x|u16::from(x)).sum();
            if self.fast{self.lanes=general_lanes(&self.weights);}
        }
        let sample=rng.float()*f32::from(self.total);
        if self.fast{
            let target=sample as u64;
            let cat=if target>=self.lanes>>54{GOLD}else{
                let bits=((self.lanes|GENERAL_LANE_HIGH)-(target+1)*GENERAL_LANE_ONES)&GENERAL_LANE_HIGH;
                let slot=(bits.trailing_zeros()/6) as usize;
                self.lanes-=GENERAL_LANE_ONES&(!0u64<<(6*slot));CATEGORIES[slot]
            };
            self.weights[cat]-=1;self.total-=1;return cat
        }
        let target=sample;
        let mut sum=0u16;
        for cat in CATEGORIES.into_iter().chain(std::iter::once(GOLD)) {
            sum+=u16::from(self.weights[cat]);
            if target<f32::from(sum) {
                self.weights[cat]-=1; self.total-=1; return cat
            }
        }
        unreachable!("general weight table")
    }
}
#[derive(Clone,Copy,Debug,PartialEq,Eq)]
pub struct ItemId { pub category:usize,pub slot:usize }
impl ItemId {
    pub fn name(self)->&'static str { TABLES[self.category].names[self.slot] }
    pub fn parse(name:&str)->Option<Self> {
        for (category,table) in TABLES.iter().enumerate() {
            if let Some(slot)=table.names.iter().position(|&x|x==name) {return Some(Self{category,slot})}
        }
        None
    }
    fn general(self)->usize {
        match self.category { WEP_T1..=WEP_T5=>WEAPON,MIS_T1..=MIS_T5=>MISSILE,cat=>cat }
    }
}
#[derive(Clone,Copy,Debug,PartialEq,Eq)]
pub struct Item { pub id:ItemId,pub level:u8,pub cursed:bool,pub effect:&'static str,pub gold:u16,pub quantity:u16 }
impl Item {
    pub fn name(self)->&'static str { self.id.name() }
}
struct Decks { run_seed:u64,cards:[Option<Cards>;N],active:u32,query:Option<usize> }
impl Decks {
    fn new(run_seed:u64)->Self {Self{run_seed,cards:std::array::from_fn(|_|None),active:u32::MAX,query:None}}
    // Only for a query projection, never for the manifest/audit. Preserve the
    // artifact inventory (exhaustion changes the carrier type) and the ring
    // deck (Imp may compare ring classes before generating a later reward).
    // CrystalPath interleaves unique potion/scroll draws, so preserve both.
    fn project(&mut self,target:usize){
        self.query=Some(target);
        self.active=(1u32<<target)|(1u32<<ARTIFACT)|(1u32<<RING);
        if matches!(target,POTION|SCROLL){self.active|=(1u32<<POTION)|(1u32<<SCROLL);}
    }
    #[inline]
    fn draw(&mut self,cat:usize)->Option<usize> {
        let table=TABLES[cat];
        // Unrelated classes have the same source-local property RNG transcript.
        // The placeholder cannot match the target category. Callers must not
        // run identity-dependent loops on omitted decks (see WorldPlan).
        if self.active&(1u32<<cat)==0{
            return Some(0);
        }
        let seed=category_seed(self.run_seed,cat);
        let card=self.cards[cat].get_or_insert_with(||{
            let alt=table.secondary.is_some() && Rng::game(seed^ALT).bounded(2)==0;
            Cards::new(table.primary,table.secondary,alt,seed)
        });
        card.draw(table.primary,table.secondary,cat==ARTIFACT)
    }
}
const TIER_WEIGHTS:[[f32;5];5]=[
    [0.,75.,20.,4.,1.],[0.,25.,50.,20.,5.],[0.,0.,40.,50.,10.],[0.,0.,20.,40.,40.],[0.,0.,0.,20.,80.]
];
#[inline]
fn resolve_at(general:usize,deck:&mut Decks,rng:&mut Rng,region:usize)->ItemId {
    let tier=|r:&mut Rng| weighted(&TIER_WEIGHTS[region.min(4)],r);
    let (category,slot)=match general {
        WEAPON=>{let c=WEP_T1+tier(rng);(c,deck.draw(c).unwrap())},
        MISSILE=>{let c=MIS_T1+tier(rng);(c,deck.draw(c).unwrap())},
        ARMOR=>(ARMOR,tier(rng)),
        GOLD=>{rng.float();(GOLD,0)}, // Random.chances([1])
        SEED=>(SEED,weighted(TABLES[SEED].primary,rng)),
        ARTIFACT=>match deck.draw(ARTIFACT){
            Some(i)=>(ARTIFACT,i),None=>(RING,weighted(TABLES[RING].primary,rng))
        },
        c=>(c,deck.draw(c).unwrap()),
    };
    ItemId{category,slot}
}
#[inline]
fn resolve(general:usize,deck:&mut Decks,rng:&mut Rng)->ItemId {resolve_at(general,deck,rng,0)}
fn level(rng:&mut Rng,denom:u32)->u8 {
    if rng.bounded(denom)==0 {1+u8::from(rng.bounded(5)==0)} else {0}
}
fn effect(rng:&mut Rng,armor:bool)->(bool,&'static str) {
    let mut rng=Rng::game(rng.long());
    let roll=rng.float();
    let threshold=if armor {1.0_f32-0.15} else {1.0_f32-0.1};
    let list=if roll<0.3 {
        if armor {ARMOR_CURSES} else {WEAPON_CURSES}
    } else if roll>=threshold {
        let kind=weighted(&[50.0,40.0,10.0],&mut rng);
        if armor {[ARMOR_COMMON,ARMOR_UNCOMMON,ARMOR_RARE][kind]}
        else {[WEAPON_COMMON,WEAPON_UNCOMMON,WEAPON_RARE][kind]}
    } else {return (false,"-")};
    (roll<0.3,list[rng.bounded(list.len() as u32) as usize])
}
fn properties_at_depth(id:ItemId,rng:&mut Rng,depth:u32)->Item {
    let mut item=Item{id,level:0,cursed:false,effect:"-",gold:0,quantity:1};
    match id.category {
        WEP_T1..=WEP_T5|MIS_T1..=MIS_T5|ARMOR=>{
            if (MIS_T1..=MIS_T5).contains(&id.category) {item.quantity=3;} // MissileWeapon.defaultQuantity()
            item.level=level(rng,4);
            (item.cursed,item.effect)=effect(rng,id.category==ARMOR);
        },
        WAND|RING=>{item.level=level(rng,3);item.cursed=rng.float()<0.3;},
        ARTIFACT=>{
            // UnstableSpellbook constructs its scroll order before Artifact.random().
            // Random.chances consumes one float for each positive combined slot,
            // and no float for the final exhausted array.
            if id.name()=="UnstableSpellbook" {
                let table=TABLES[SCROLL];
                let slots=table.primary.iter().zip(table.secondary.unwrap()).filter(|(a,b)| **a+**b>0.0).count();
                rng.advance(slots as u32);
            }
            item.cursed=rng.float()<0.3;
        },
        GOLD=>{let low=30+depth*10;item.gold=(low+rng.bounded(low+1)) as u16;item.quantity=item.gold;},
        _=>{},
    }
    item
}
fn properties(id:ItemId,rng:&mut Rng)->Item { properties_at_depth(id,rng,1) }
/// Fixed stack output, no Vec/alloc. First-floor natural primary drops only.
pub fn predict(seed:u64)->([Option<Item>;5],usize) {
    let floor=floor_seed(seed,1,0);
    let n=count(floor);
    let mut output=[None;5];
    let mut general=General::new(seed);
    let mut decks=Decks::new(seed);
    for i in 0..n {
        let mut rng=item_rng(floor,i);
        let category=general.draw(&mut rng);
        let id=resolve(category,&mut decks,&mut rng);
        output[i]=Some(properties(id,&mut rng));
    }
    (output,n)
}
/// Safe target filter: every natural general draw is consumed, but unrelated
/// class/equipment streams are skipped. For a specific class, skip all draws
/// whose general parent cannot contain it (artifact fallback considered).
pub fn matches(seed:u64,target:ItemId,min_level:u8,uncursed:bool)->bool {
    let floor=floor_seed(seed,1,0);
    let mut general=General::new(seed);
    let mut decks=Decks::new(seed);
    for i in 0..count(floor) {
        let mut rng=item_rng(floor,i);
        let cat=general.draw(&mut rng);
        if cat!=target.general() && !(cat==ARTIFACT && target.category==RING) {continue}
        let id=resolve(cat,&mut decks,&mut rng);
        if id==target {
            let item=properties(id,&mut rng);
            if item.level>=min_level && (!uncursed||!item.cursed) {return true}
        }
    }
    false
}
/// Real item condition, limited to first-floor natural primaries. Output stores
/// only the first 32 matching seeds; all matching seeds are counted.
pub fn scan_first(target:ItemId,min_level:u8,uncursed:bool,count:u64,workers:usize)->(u64,Vec<u64>){
    assert!(count>0 && workers>0 && workers<=256);
    let workers=workers.min(count.min(256) as usize);
    std::thread::scope(|scope|{
        let mut tasks=Vec::with_capacity(workers);
        for i in 0..workers {
            let from=count/workers as u64*i as u64+(count%workers as u64).min(i as u64);
            let to=count/workers as u64*(i+1) as u64+(count%workers as u64).min((i+1) as u64);
            tasks.push(scope.spawn(move||{
                let mut count=0u64;let mut examples=Vec::with_capacity(32);
                for seed in from..to {if matches(seed,target,min_level,uncursed){
                    count+=1;
                    if examples.len()<32 {examples.push(seed);}
                }}
                (count,examples)
            }));
        }
        let mut total=0u64;let mut examples=Vec::with_capacity(32);
        for task in tasks {
            let (n,seeds)=task.join().expect("scanner");
            total+=n;
            examples.extend(seeds.into_iter().take(32-examples.len()));
        }
        (total,examples)
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn fast_filter_matches_full_prefix(){
        let watch=ItemId::parse("ChronoflowPocketWatch").unwrap();
        let wand=ItemId::parse("WandOfFireblast").unwrap();
        let weapon=ItemId::parse("Dirk").unwrap();
        let armor=ItemId::parse("LeatherArmor").unwrap();
        let ring=ItemId::parse("RingOfWealth").unwrap();
        assert_eq!(scan_first(watch,0,true,10000,1),scan_first(watch,0,true,10000,4));
        for seed in 0..10000 {
            let (items,_)=predict(seed);
            for target in [watch,wand,weapon,armor,ring] {
                for min in [0,1,2] {
                    let expected=items.iter().flatten().any(|i|i.id==target&&i.level>=min&&!i.cursed);
                    assert_eq!(matches(seed,target,min,true),expected,"seed {seed}, {}",target.name());
                }
            }
        }
    }
    #[test]
    #[ignore="generated by real Java game at CI time"]
    fn java_natural_first_floor(){
        let filename=std::env::var("RENEWED_NATURAL_VECTORS").unwrap();
        let data=std::fs::read_to_string(filename).unwrap();
        let mut rows=data.lines();
        assert_eq!(rows.next(),Some("seed\tordinal\tcategory\tslot\tname\tlevel\tcursed\teffect\tgold\tquantity"));
        let mut seeds=0u64;let mut compared=0usize;
        let mut expected=( [None;5],0usize);
        let mut ordinal=0usize;
        for row in rows {
            let f:Vec<_>=row.split('\t').collect();
            assert_eq!(f.len(),10);
            let seed=f[0].parse::<u64>().unwrap();
            let i=f[1].parse::<usize>().unwrap();
            if i==0 {
                if seeds>0 {assert_eq!(ordinal,expected.1)}
                assert_eq!(seed,seeds);
                expected=predict(seed);seeds+=1;ordinal=0;
            }
            assert_eq!(i,ordinal);ordinal+=1;
            let item=expected.0[i].unwrap();
            let id=ItemId{category:f[2].parse().unwrap(),slot:f[3].parse().unwrap()};
            assert_eq!(item.id,id,"seed {seed} ordinal {i}");
            assert_eq!(item.name(),f[4],"seed {seed} ordinal {i}");
            assert_eq!(item.level,f[5].parse::<u8>().unwrap(),"seed {seed} ordinal {i}");
            assert_eq!(item.cursed,f[6]=="1","seed {seed} ordinal {i}");
            assert_eq!(item.effect,f[7],"seed {seed} ordinal {i}");
            assert_eq!(item.gold,f[8].parse::<u16>().unwrap(),"seed {seed} ordinal {i}");
            assert_eq!(item.quantity,f[9].parse::<u16>().unwrap(),"seed {seed} ordinal {i} quantity");
            compared+=1;
        }
        assert_eq!(ordinal,expected.1);
        assert_eq!(seeds,10000);
        println!("PASS: {compared} real first-floor natural primary item records across {seeds} seeds");
    }
}

/// Multi-source engine. This shares the first-floor optimized implementation but
/// preserves its existing API. Java fixture states are used only by the test in
/// source_audit, not by the generation routines.
#[path="source.rs"]
pub mod source;
