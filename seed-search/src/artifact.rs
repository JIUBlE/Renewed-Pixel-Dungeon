//! Exact artifact-only projection of the v5 planned-content state machine.
//! General and artifact card order, room ordinals, local RNG and the carrier
//! cleansing rule are retained. Unrelated sources cannot consume either of
//! those decks or affect a later artifact roll through a supply.
//! A drawn artifact is unique until the end of the run; it cannot reappear.
use super::*;
use super::layout::{LayoutRun,Feeling,RoomKind::*};

// The artifact table is a unique, non-renewable set. Fail at compilation
// if future catalog changes invalidate this exact bitset representation.
const fn initial_mask()->u32{
    let t=TABLES[ARTIFACT];assert!(t.secondary.is_none()&&t.primary.len()<=32);
    let mut i=0;let mut m=0;
    while i<t.primary.len(){
        assert!(t.primary[i]==0.||t.primary[i]==1.);
        if t.primary[i]==1.{m|=1<<i;}i+=1;
    }
    m
}
const INITIAL_MASK:u32=initial_mask();
// Packed cumulative thresholds: ten 6-bit lanes for the non-gold categories.
// All partial sums are <= 25. The sixth bit is a borrow guard; subtracting
// a replicated (target + 1) yields one parallel comparison per lane.
// A gold draw only decrements total; every other draw decrements its suffix.
const fn lane_ones()->u64{let mut x=0;let mut i=0;while i<10{x|=1u64<<(6*i);i+=1;}x}
const LANE_ONES:u64=lane_ones();
const LANE_HIGH:u64=LANE_ONES<<5;
const fn cumulative(first:bool)->(u64,u8){
    let w=if first{GENERAL_FIRST}else{GENERAL_SECOND};
    let mut i=0;let mut sum=0u8;let mut lanes=0;
    while i<CATEGORIES.len(){sum+=w[CATEGORIES[i]];assert!(sum<32);lanes|=(sum as u64)<<(6*i);i+=1;}
    (lanes,sum+w[GOLD])
}
const GENERAL_CUM:[(u64,u8);2]=[cumulative(false),cumulative(true)];
struct ArtifactGeneral{lanes:u64,total:u8,first:bool}
impl ArtifactGeneral{
    fn new(seed:u64)->Self{
        let first=Rng::game(seed^GENERAL).bounded(2)==0;
        let(lanes,total)=GENERAL_CUM[first as usize];Self{lanes,total,first}
    }
    #[inline]
    fn draw(&mut self,rng:&mut Rng)->bool{
        if self.total==0{self.first=!self.first;(self.lanes,self.total)=GENERAL_CUM[self.first as usize];}
        let target=(rng.float()*f32::from(self.total)) as u64;
        self.total-=1;
        if target>=self.lanes>>54{return false} // gold
        let comparisons=((self.lanes|LANE_HIGH)-(target+1)*LANE_ONES)&LANE_HIGH;
        let slot=(comparisons.trailing_zeros()/6) as usize;
        self.lanes-=LANE_ONES&(!0u64<<(6*slot));
        slot==5 // ARTIFACT position in CATEGORIES
    }
}
struct ArtifactState{general:ArtifactGeneral,mask:u32,deck_rng:Rng}
impl ArtifactState{
    fn new(seed:u64)->Self{Self{general:ArtifactGeneral::new(seed),mask:INITIAL_MASK,deck_rng:Rng::game(category_seed(seed,ARTIFACT))}}
    #[inline]
    fn draw(&mut self,rng:&mut Rng,depth:u32)->Option<Item>{
        if self.mask==0{return None}
        let mut index=(self.deck_rng.float()*self.mask.count_ones() as f32) as u32;
        self.deck_rng.skip_one();
        let mut remaining=self.mask;
        while index>0{remaining&=remaining-1;index-=1;}
        let slot=remaining.trailing_zeros() as usize;
        self.mask&=!(1<<slot);
        Some(properties_at_depth(ItemId{category:ARTIFACT,slot},rng,depth))
    }
    #[inline]
    fn general(&mut self,rng:&mut Rng,depth:u32)->Option<Item>{
        if self.general.draw(rng){self.draw(rng,depth)}else{None}
    }
}
// These skips are exact local RNG transcripts, not probability estimates.
// No class from these categories changes the number of outer RNG draws.
#[inline]
fn equipment_random(rng:&mut Rng){level(rng,4);rng.long();}
#[inline]
fn ring_random(rng:&mut Rng){level(rng,3);rng.float();}
fn discard_default(cat:usize,rng:&mut Rng,depth:u32){
    match cat{
        WEAPON|MISSILE=>{rng.float();rng.float();equipment_random(rng);}
        ARMOR=>{rng.float();equipment_random(rng);}
        WAND|RING=>{rng.float();ring_random(rng);}
        GOLD=>{rng.float();rng.bounded(31+depth*10);}
        POTION|SCROLL|SEED|STONE|FOOD=>{rng.float();}
        _=>unreachable!("unrecognized default general category {cat}"),
    }
}
fn natural_cleansing(floor:u64,depth:u32,ordinal:usize)->bool{
    let mut rng=Rng::game(floor^CONTAINER^STEP.wrapping_mul(ordinal as u64+1));
    let roll=rng.bounded(20);
    if (1..=4).contains(&roll){rng.float();}
    if roll==5&&depth>1{return false}
    rng.bounded(2)==0&&depth>1&&rng.float()<0.1
}
const fn default_weights()->[f32;N]{
    let mut weights=[0.;N];let mut i=0;
    while i<N{weights[i]=(GENERAL_FIRST[i]+GENERAL_SECOND[i]) as f32;i+=1;}weights
}
const DEFAULT_WEIGHTS:[f32;N]=default_weights();

fn visit(seed:u64,last:u32,mut emit:impl FnMut(u32,Item)->bool)->Result<(),String>{
    let mut state=ArtifactState::new(seed);
    let mut layout=LayoutRun::new(seed);
    let mut floor_rng=Rng::game(seed);floor_rng.advance(2);
    for depth in 1..=last{
        macro_rules! output{($i:expr)=>{if let Some(i)=$i{if emit(depth,i){return Ok(())}}}}
        if state.mask==0{return Ok(())}
        let floor=floor_rng.long();
        if depth%5==0{continue}
        let feeling=layout.feeling_at(floor,depth);
        let n=count(floor)+usize::from(feeling==Feeling::Large)*2;
        // Consume every general draw, but only construct an actual artifact.
        for ordinal in 0..n{
            let mut rng=item_rng(floor,ordinal);
            if let Some(mut item)=state.general(&mut rng,depth){
                if natural_cleansing(floor,depth,ordinal){item.cursed=false;}
                if emit(depth,item){return Ok(())}
            }
        }
        let rooms=layout.rooms_at(floor,depth,feeling);
        if let Some(("Imp",mut rng))=layout.take_regional_quest(){
            if let Some(mut i)=state.draw(&mut rng,depth){
                i.level=match i.name(){"TimekeepersHourglass"|"EtherealChains"=>3,"SandalsOfNature"=>2,_=>5};
                i.cursed=false;
                if emit(depth,i){return Ok(())}
            }
        }
        // Match numeric room IDs. Only the following sources can consume an
        // artifact or general card, and none needs the supply queue.
        for(ordinal,&room)in rooms.as_slice().iter().enumerate(){
            if state.mask==0{return Ok(())}
            if !matches!(room,GrassyGraveRoom|SecretSummoningRoom|MassGraveRoom|PitRoom|CrystalChoiceRoom|CrystalVaultRoom|SecretChestChasmRoom|ShopRoom){continue}
            let mut rng=Rng::game(floor^ROOM^STEP.wrapping_mul(ordinal as u64+1));
            match room{
                GrassyGraveRoom|SecretSummoningRoom=>{output!(state.general(&mut rng,depth));}
                MassGraveRoom=>{rng.float();rng.float();if rng.float()<=0.6{output!(state.general(&mut rng,depth));}}
                PitRoom=>{if rng.bounded(3)==1{output!(state.draw(&mut rng,depth));}}
                CrystalChoiceRoom=>{
                    let n=3+((rng.float()+rng.float())*2./2.) as usize;
                    for _ in 0..n{rng.bounded(2);rng.float();}
                    if rng.bounded(3)==2{output!(state.draw(&mut rng,depth));}
                }
                CrystalVaultRoom=>{
                    let mut categories=[WAND,RING,ARTIFACT];
                    for i in (1..categories.len()).rev(){categories.swap(i,rng.bounded(i as u32+1) as usize);}
                    if categories[0]==ARTIFACT{output!(state.draw(&mut rng,depth));}
                    else if categories[1]==ARTIFACT{
                        ring_random(&mut rng);
                        if let Some(mut i)=state.draw(&mut rng,depth){
                            if rng.float()<0.1{i.cursed=false;}
                            if emit(depth,i){return Ok(())}
                        }
                    }
                }
                SecretChestChasmRoom=>{
                    for _ in 0..4{
                        if state.mask==0{return Ok(())}
                        let cat=weighted(&DEFAULT_WEIGHTS,&mut rng);
                        if cat==ARTIFACT{output!(state.draw(&mut rng,depth));}
                        else{discard_default(cat,&mut rng,depth);}
                    }
                }
                ShopRoom=>{
                    equipment_random(&mut rng);equipment_random(&mut rng);
                    rng.float(); // dart seed
                    rng.bounded(2); // alchemize quantity
                    rng.float();rng.float(); // two default potions
                    for _ in 0..2{rng.bounded(2);rng.float();}
                    rng.bounded(4); // bomb selection
                    if rng.bounded(10)==2{
                        if let Some(mut i)=state.draw(&mut rng,depth){
                            i.cursed=false;
                            if emit(depth,i){return Ok(())}
                        }
                    }
                }
                _=>unreachable!()
            }
        }
    }
    Ok(())
}
pub(super) fn matches(seed:u64,target:ItemId,min_level:u8,uncursed:bool)->Result<bool,String>{
    matches_in(seed,target,min_level,uncursed,1,24)
}
pub(super) fn matches_in(seed:u64,target:ItemId,min_level:u8,uncursed:bool,first:u32,last:u32)->Result<bool,String>{
    if INITIAL_MASK&(1<<target.slot)==0{return Ok(false)}
    let mut found=false;
    visit(seed,last,|depth,i|{
        if i.id!=target{return false}
        found=depth>=first&&i.level>=min_level&&(!uncursed||!i.cursed);
        // Even a rejected draw consumes this unique artifact permanently.
        true
    })?;
    Ok(found)
}
#[cfg(test)]
mod tests{
    use super::*;
    fn artifact_slots(seed:u64,projected:bool)->Vec<Option<ItemRecord>>{
        let table=TABLES[ARTIFACT].names;let mut records=vec![None;table.len()];
        let mut collect=|i:ItemRecord|{
            if let Some(slot)=table.iter().position(|&s|s==i.name){
                assert!(records[slot].replace(i).is_none(),"duplicate {} in {}",i.name,seed);
            }
            false
        };
        if projected{visit(seed,24,|_,i|collect(fields(i))).unwrap();}
        else{
            let mut world=super::super::world::WorldPlan::new(seed);
            while let Some(floor)=world.next_floor().unwrap(){
                for s in floor.sources{
                    if matches!(s.name,"Supply"|"Natural"|"PlantsRoom"){continue}
                    for item in s.items.into_iter().flatten(){collect(item);}
                }
            }
        }
        records
    }
    #[test]
    fn packed_general_equals_card_draw(){
        for seed in 0..10000{
            let mut fast=ArtifactGeneral::new(seed);let mut exact=General::new(seed);
            let mut a=Rng::game(seed^0x534541524348);let mut b=a;
            for _ in 0..200{assert_eq!(fast.draw(&mut a),exact.draw(&mut b)==ARTIFACT,"{seed}");}
            assert_eq!(a,b);
        }
    }
    #[test]
    fn all_artifact_projections_10000(){
        let mut total=0;
        for seed in 0..10000{
            let exact=artifact_slots(seed,false);let fast=artifact_slots(seed,true);
            assert_eq!(exact,fast,"artifact projection mismatch seed {seed}");
            total+=exact.iter().flatten().count();
            if seed<64{
                for(slot,expected)in exact.iter().enumerate(){
                    let target=ItemId{category:ARTIFACT,slot};
                    for(level,uncursed)in [(0,false),(0,true),(3,false),(5,true),(99,true)]{
                        assert_eq!(matches(seed,target,level,uncursed).unwrap(),expected.is_some_and(|i|i.level>=level&&(!uncursed||!i.cursed)));
                    }
                }
            }
        }
        println!("ARTIFACT_PROJECTION seeds=10000 artifact_records={total} mismatched=0");
    }
}
