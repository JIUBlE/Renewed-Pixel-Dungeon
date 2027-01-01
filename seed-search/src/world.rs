//! Seed-only planned-content iterator, standard Warrior/no challenges/no trinkets
//! and no inventory changes. Covers regular floors 1..24 (not bosses/branches).
//! The Java oracle is test data only, never a runtime input.
use super::*;
use super::layout::{LayoutRun,Feeling};
#[derive(Debug)]
pub struct SourceRecord{pub name:&'static str,pub ordinal:i32,pub items:Option<Vec<String>>,pub extra:String}
pub struct FloorPlan{pub depth:u32,pub sources:Vec<SourceRecord>}
pub struct WorldPlan{seed:u64,depth:u32,state:RunState,layout:LayoutRun,ghost:bool}
impl WorldPlan{
    pub fn new(seed:u64)->Self{Self{seed,depth:1,state:RunState::new(seed),layout:LayoutRun::new(seed),ghost:false}}
    pub fn next_floor(&mut self)->Result<Option<FloorPlan>,String>{
        if self.depth>24{return Ok(None)}
        let depth=self.depth;self.depth+=if depth%5==4{2}else{1};
        let mut list=Vec::with_capacity(32);
        let mut add=|name,ordinal,items,extra|list.push(SourceRecord{name,ordinal,items,extra});
        let (feeling,mut supplies)=self.layout.supplies(&mut self.state,depth);
        add("Supply",-1,Some(supplies.iter().map(|s|s.fields()).collect()),feeling.name().to_string());
        let (natural,n)=self.state.natural(self.seed,depth,feeling==Feeling::Large);
        add("Natural",-1,Some(natural.iter().flatten().copied().map(fields).collect()),"-".into());
        for i in 0..n{
            let (kind,items)=self.state.container(self.seed,depth,i,natural[i].unwrap());
            add("NaturalContainer",i as i32,Some(items.into_iter().flatten().map(fields).collect()),kind.into());
        }
        let rooms=self.layout.rooms(depth,feeling);
        if let Some((quest,rng))=self.layout.take_regional_quest(){
            let (items,extra)=self.state.regional_quest(quest,rng,depth);
            add(quest,-1,Some(items),extra);
        }
        if depth<=4{
            let (items,extra)=match self.state.ghost(self.seed,depth,&mut self.ghost){
                Some((items,a,b))=>(items.into_iter().map(fields).collect(),format!("{a},{b}")),
                None=>(Vec::new(),"-,-".into())
            };
            add("Ghost",-1,Some(items),extra);
        }
        for (ordinal,&room) in rooms.iter().enumerate(){
            let loot=self.state.room_with_supply(self.seed,depth,ordinal,room,&mut supplies)?;
            add(room,ordinal as i32,loot.items,"-".into());
            if !loot.carrier_extras.is_empty(){add("RoomCarrier",-1,Some(loot.carrier_extras),ordinal.to_string());}
        }
        add("SupplyLeft",-1,Some(supplies.iter().map(|s|s.fields()).collect()),"-".into());
        Ok(Some(FloorPlan{depth,sources:list}))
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
/// Stack/typed-output optimizations can follow parity; do not confuse with the
/// specialized first-floor filter's performance.
pub fn matches(seed:u64,target:ItemId,min_level:u8,uncursed:bool)->Result<bool,String>{
    let mut plan=WorldPlan::new(seed);
    while let Some(floor)=plan.next_floor()?{
        for s in floor.sources{
            // PlantsRoom contains candidate plants, not actual item drops.
            if matches!(s.name,"Supply"|"Natural"|"PlantsRoom"){continue}
            if let Some(items)=s.items{
                for item in items{
                    let mut f=item.split(',');
                    let name=f.next().unwrap();
                    let level=f.next().unwrap().parse::<u8>().unwrap();
                    let cursed=f.next().unwrap()=="1";
                    if name==target.name()&&level>=min_level&&(!uncursed||!cursed){return Ok(true)}
                }
            }
        }
    }
    Ok(false)
}
pub fn scan(target:ItemId,min_level:u8,uncursed:bool,count:u64,workers:usize)->Result<u64,String>{
    if count==0||workers==0||workers>256{return Err("invalid window".into())}
    std::thread::scope(|scope|{
        let mut tasks=Vec::new();let w=workers.min(count as usize) as u64;
        for id in 0..w{
            let start=count/w*id+(count%w).min(id);
            let end=count/w*(id+1)+(count%w).min(id+1);
            tasks.push(scope.spawn(move||->Result<u64,String>{
                let mut n=0;for seed in start..end{if matches(seed,target,min_level,uncursed)?{n+=1;}}Ok(n)
            }));
        }
        let mut count=0;for t in tasks{count+=t.join().map_err(|_|"worker panicked")??;}Ok(count)
    })
}
#[cfg(test)]
mod tests{
    use super::*;
    use std::io::BufRead;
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
                let items=r.items.as_ref().map_or("?".to_string(),|v|v.join(";"));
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
