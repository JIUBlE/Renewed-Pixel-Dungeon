//! Seed-only planned-content iterator, standard Warrior/no challenges/no trinkets
//! and no inventory changes. Covers regular floors 1..24 (not bosses/branches).
//! The Java oracle is test data only, never a runtime input.
use super::*;
use super::layout::{LayoutRun,Feeling};
use std::borrow::Cow;
#[derive(Debug)]
pub struct SourceRecord{pub name:&'static str,pub ordinal:i32,pub items:Option<Vec<ItemRecord>>,pub extra:Cow<'static,str>}
pub struct FloorPlan{pub depth:u32,pub sources:Vec<SourceRecord>}
pub struct WorldPlan{seed:u64,depth:u32,state:RunState,layout:LayoutRun,ghost:bool,floor_rng:Rng}
impl WorldPlan{
    pub fn new(seed:u64)->Self{let mut floor_rng=Rng::game(seed);floor_rng.advance(2);Self{seed,depth:1,state:RunState::new(seed),layout:LayoutRun::new(seed),ghost:false,floor_rng}}
    pub fn next_floor(&mut self)->Result<Option<FloorPlan>,String>{
        let depth=self.depth;
        let mut sources=Vec::with_capacity(32);
        if self.visit_floor(true,|r|{sources.push(r);false})?.is_none(){return Ok(None)}
        Ok(Some(FloorPlan{depth,sources}))
    }
    // Return None at end of run, true when a visitor has found its target.
    // The audit and query share precisely the same generation order and state.
    fn visit_floor(&mut self,audit:bool,mut visit:impl FnMut(SourceRecord)->bool)->Result<Option<bool>,String>{
        if self.depth>24{return Ok(None)}
        let depth=self.depth;self.depth+=if depth%5==4{2}else{1};
        macro_rules! emit{($name:expr,$ord:expr,$items:expr,$extra:expr)=>{
            if visit(SourceRecord{name:$name,ordinal:$ord,items:$items,extra:$extra}){return Ok(Some(true))}
        }}
        let floor=self.floor_rng.long();if depth%5==4{self.floor_rng.advance(2);}
        let (feeling,mut supplies)=self.layout.supplies_at(floor,&mut self.state,depth);
        if audit{emit!("Supply",-1,Some(supplies.iter().map(|s|s.fields()).collect()),feeling.name().into());}
        let (natural,n)=self.state.natural_at(floor,depth,feeling==Feeling::Large);
        if audit{emit!("Natural",-1,Some(natural.iter().flatten().copied().map(fields).collect()),"-".into());}
        for (i,primary) in natural.into_iter().flatten().enumerate().take(n){
            let (kind,items)=self.state.container_at(floor,depth,i,primary);
            emit!("NaturalContainer",i as i32,Some(items.into_iter().flatten().map(fields).collect()),kind.into());
        }
        let rooms=self.layout.rooms_at(floor,depth,feeling);
        if let Some((quest,rng))=self.layout.take_regional_quest(){
            let (items,extra)=self.state.regional_quest(quest,rng,depth);
            emit!(quest,-1,Some(items),extra.into());
        }
        if depth<=4{
            let (items,extra)=match self.state.ghost_at(floor,depth,&mut self.ghost){
                Some((items,a,b))=>(items.into_iter().map(fields).collect(),if audit{Cow::Owned(format!("{a},{b}"))}else{Cow::Borrowed("-")}),
                None=>(Vec::new(),Cow::Borrowed("-,-"))
            };
            emit!("Ghost",-1,Some(items),extra);
        }
        for (ordinal,room) in rooms.iter().enumerate(){
            let loot=self.state.room_with_supply_at(floor,depth,ordinal,room,&mut supplies)?;
            if audit||room!="PlantsRoom"{emit!(room,ordinal as i32,loot.items,"-".into());}
            if !loot.carrier_extras.is_empty(){emit!("RoomCarrier",-1,Some(loot.carrier_extras),if audit{ordinal.to_string().into()}else{"-".into()});}
            let aux=super::remaining::auxiliary(room);
            if !aux.is_empty(){emit!("RoomAux",ordinal as i32,Some(aux.iter().map(|&name|fixed(name,1)).collect()),"-".into());}
        }
        emit!("SupplyLeft",-1,Some(supplies.iter().map(|s|s.fields()).collect()),"-".into());
        Ok(Some(false))
    }
    #[cfg(test)]
    fn deck_checkpoint(&mut self)->String{
        // Only the oracle serializer materializes untouched decks. Runtime search
        // never serializes or imports any deck checkpoint.
        for cat in 0..N{
            let t=TABLES[cat];if t.primary.is_empty()||self.state.decks.cards[cat].is_some(){continue}
            let s=category_seed(self.seed,cat);let alt=t.secondary.is_some()&&Rng::game(s^ALT).bounded(2)==0;
            self.state.decks.cards[cat]=Some(Cards::new(t.primary,t.secondary,alt,s));
        }
        self.state.fixture()
    }
}
/// Transparent reference implementation: scan all 20 floors, excluding duplicated
/// pre-container/initial-supply views. No JNI, no Java, no seed database.
/// Typed item records avoid per-item serialization; do not confuse with the
/// specialized first-floor filter's performance.
pub fn matches(seed:u64,target:ItemId,min_level:u8,uncursed:bool)->Result<bool,String>{
    if target.category==ARTIFACT{return super::artifact::matches(seed,target,min_level,uncursed)}
    let mut plan=WorldPlan::new(seed);
    let target=target.name();
    let predicate=|s:SourceRecord|s.items.is_some_and(|items|items.iter().any(|item|
        item.name==target&&item.level>=min_level&&(!uncursed||!item.cursed)));
    while let Some(hit)=plan.visit_floor(false,predicate)?{if hit{return Ok(true)}}
    Ok(false)
}
/// Count all matching seeds and return the first 32 in ascending order.
pub fn scan(target:ItemId,min_level:u8,uncursed:bool,count:u64,workers:usize)->Result<(u64,Vec<u64>),String>{
    if count==0||workers==0||workers>256{return Err("invalid window".into())}
    std::thread::scope(|scope|{
        let mut tasks=Vec::new();let w=(workers as u64).min(count);
        for id in 0..w{
            let start=count/w*id+(count%w).min(id);
            let end=count/w*(id+1)+(count%w).min(id+1);
            tasks.push(scope.spawn(move||->Result<(u64,Vec<u64>),String>{
                let mut n=0;let mut examples=Vec::new();
                for seed in start..end{if matches(seed,target,min_level,uncursed)?{n+=1;if examples.len()<32{examples.push(seed);}}}
                Ok((n,examples))
            }));
        }
        let mut count=0;let mut examples=Vec::new();
        for t in tasks{
            let (n,found)=t.join().map_err(|_|"worker panicked")??;count+=n;
            examples.extend(found.into_iter().take(32-examples.len()));
        }
        Ok((count,examples))
    })
}
#[cfg(test)]
mod tests{
    use super::*;
    use std::io::BufRead;
    #[test]
    fn streaming_query_matches_audited_iterator(){
        for name in ["ChronoflowPocketWatch","WandOfFireblast","LeatherArmor","PotionOfStrength"]{
            let target=ItemId::parse(name).unwrap();
            for seed in 0..128{
                let mut plan=WorldPlan::new(seed);
                let mut hit=false;
                while let Some(floor)=plan.next_floor().unwrap(){
                    hit|=floor.sources.into_iter().filter(|r|!matches!(r.name,"Supply"|"Natural"|"PlantsRoom")).any(|r|
                        r.items.is_some_and(|v|v.iter().any(|i|i.name==name&&!i.cursed)));
                }
                assert_eq!(matches(seed,target,0,true).unwrap(),hit,"{name}/{seed}");
            }
            assert_eq!(scan(target,0,true,128,1).unwrap(),scan(target,0,true,128,4).unwrap());
        }
    }
    #[test]
    #[ignore="requires a Java actual all-region source manifest"]
    fn java_seed_only_world(){
        let file=std::fs::File::open(std::env::var("RENEWED_WORLD_VECTORS").unwrap()).unwrap();
        let mut rows=std::io::BufReader::new(file).lines();
        assert_eq!(rows.next().unwrap().unwrap(),"seed\tdepth\tsource\tordinal\titems\textra");
        let mut prev=None;let mut plan=WorldPlan::new(0);let mut floor:Option<FloorPlan>=None;
        let mut failures=0;let mut passed_seeds=0;let mut seeds=0;let mut matched=0;let mut floors=0;
        let mut failed=false;let mut cursor=0;
        for row in rows{
            let row=row.unwrap();let f:Vec<_>=row.split('\t').collect();
            let seed=f[0].parse::<u64>().unwrap();let depth=f[1].parse::<u32>().unwrap();
            if prev!=Some(seed){
                if prev.is_some()&&!failed{passed_seeds+=1;}
                prev=Some(seed);seeds+=1;failed=false;plan=WorldPlan::new(seed);floor=None;
            }
            if failed{continue}
            if floor.as_ref().map(|f|f.depth)!=Some(depth){
                match plan.next_floor(){
                    Ok(Some(next))=>{floor=Some(next);cursor=0;floors+=1;}
                    other=>{if failures<12{eprintln!("unsupported or missing floor {seed}/{depth}: {}",other.err().unwrap_or("end".into()));}failures+=1;failed=true;continue}
                }
            }
            let src=f[2];
            if src=="Deck"{
                let check=plan.deck_checkpoint();
                if cursor!=floor.as_ref().unwrap().sources.len()||check!=f[4]{
                    if failures<12{eprintln!("DECK/ROW MISMATCH seed={seed} depth={depth} rows={cursor} expected={}",floor.as_ref().unwrap().sources.len());}
                    failures+=1;failed=true;
                }else{matched+=1}
                continue
            }
            let expected=floor.as_ref().unwrap().sources.get(cursor);
            let good=if let Some(r)=expected{
                let items=r.items.as_ref().map_or("?".to_string(),|v|join_records(v.iter().copied()));
                let matches=r.name==src&&r.ordinal.to_string()==f[3]&&items==f[4]&&r.extra==f[5];
                if !matches&&failures<12{eprintln!("WORLD MISMATCH seed={seed} depth={depth} source={src} ord={} rust={:?} java={}/{}",f[3],r,f[4],f[5]);}
                matches
            }else{false};
            if good{matched+=1;cursor+=1;}else{failures+=1;failed=true;}
        }
        if prev.is_some()&&!failed{passed_seeds+=1;}
        println!("WORLD_PREPAINT seeds={seeds} passed={passed_seeds} floor_starts={floors} matched_records={matched} mismatched_seeds={failures}");
        assert_eq!(seeds,10000);assert_eq!(failures,0);assert_eq!(floors,200000);assert_eq!(passed_seeds,10000);
    }
}
