//! Seed-only planned-content iterator, standard Warrior/no challenges/no trinkets
//! and no inventory changes. Covers regular floors 1..24 (not bosses/branches).
//! The Java oracle is test data only, never a runtime input.
use super::*;
use super::layout::{LayoutRun,Feeling,Supply};
use std::borrow::Cow;
#[derive(Debug)]
pub struct SourceRecord{pub name:&'static str,pub ordinal:i32,pub items:Option<Vec<ItemRecord>>,pub extra:Cow<'static,str>}
pub struct FloorPlan{pub depth:u32,pub sources:Vec<SourceRecord>}
struct SourceView<'a>{name:&'static str,ordinal:i32,items:Option<&'a [ItemRecord]>,extra:Cow<'static,str>}
pub struct WorldPlan{seed:u64,depth:u32,state:RunState,layout:LayoutRun,ghost:bool,floor_rng:Rng,room_items:Vec<ItemRecord>,carrier_items:Vec<ItemRecord>,supplies:Vec<Supply>,projection:Option<usize>}
impl WorldPlan{
    pub fn new(seed:u64)->Self{let mut floor_rng=Rng::game(seed);floor_rng.advance(2);Self{seed,depth:1,state:RunState::new(seed),layout:LayoutRun::new(seed),ghost:false,floor_rng,room_items:Vec::with_capacity(24),carrier_items:Vec::with_capacity(4),supplies:Vec::with_capacity(10),projection:None}}
    // Keep canonical materialization as the independent reference. Projected
    // plans are private to boolean queries; never expose placeholder items.
    fn projected(seed:u64,target:usize)->Self{
        let mut plan=Self::new(seed);plan.state.decks.project(target);
        plan.state.general.fast=true;plan.state.general.lanes=general_lanes(&plan.state.general.weights);
        plan.projection=Some(target);plan
    }
    pub fn next_floor(&mut self)->Result<Option<FloorPlan>,String>{
        let depth=self.depth;
        let mut sources=Vec::with_capacity(32);
        if self.visit_floor(true,|r|{sources.push(SourceRecord{name:r.name,ordinal:r.ordinal,
            items:r.items.map(|i|i.to_vec()),extra:r.extra});false})?.is_none(){return Ok(None)}
        Ok(Some(FloorPlan{depth,sources}))
    }
    // Audit materializes owned rows; search receives borrowed stack/reused-buffer
    // views instead of allocating a new item vector for every source.
    fn visit_floor(&mut self,audit:bool,mut visit:impl for<'a> FnMut(SourceView<'a>)->bool)->Result<Option<bool>,String>{
        if self.depth>24{return Ok(None)}
        let depth=self.depth;self.depth+=if depth%5==4{2}else{1};
        macro_rules! emit{($name:expr,$ord:expr,$items:expr,$extra:expr)=>{
            if visit(SourceView{name:$name,ordinal:$ord,items:$items,extra:$extra}){return Ok(Some(true))}
        }}
        let floor=self.floor_rng.long();if depth%5==4{self.floor_rng.advance(2);}
        let feeling=self.layout.supplies_into(floor,&mut self.state,depth,&mut self.supplies);
        let supplies=&mut self.supplies;
        if audit{let row:Vec<_>=supplies.iter().map(|s|s.fields()).collect();emit!("Supply",-1,Some(&row),feeling.name().into());}
        let (natural,n)=self.state.natural_at(floor,depth,feeling==Feeling::Large);
        if audit{let row:Vec<_>=natural.iter().flatten().copied().map(fields).collect();emit!("Natural",-1,Some(&row),"-".into());}
        for (i,primary) in natural.into_iter().flatten().enumerate().take(n){
            let (kind,items)=self.state.container_at(floor,depth,i,primary);
            let mut row=[fixed("",0);2];let mut len=0;
            for item in items.into_iter().flatten(){row[len]=fields(item);len+=1;}
            emit!("NaturalContainer",i as i32,Some(&row[..len]),kind.into());
        }
        let rooms=self.layout.rooms_at(floor,depth,feeling);
        if let Some((quest,rng))=self.layout.take_regional_quest(){
            // Wandmaker's unique rerolls must use the real Wand deck. It has
            // no other rewards or global/general card effects.
            if self.projection.is_none()||quest!="Wandmaker"||self.projection==Some(WAND){
                let (items,extra)=self.state.regional_quest(quest,rng,depth);
                emit!(quest,-1,Some(&items),extra.into());
            }
        }
        if depth<=4{
            match self.state.ghost_at(floor,depth,&mut self.ghost){
                Some((items,a,b))=>{
                    let row=items.map(fields);
                    let extra=if audit{Cow::Owned(format!("{a},{b}"))}else{Cow::Borrowed("-")};
                    emit!("Ghost",-1,Some(&row),extra);
                }
                None=>{if audit{emit!("Ghost",-1,Some(&[]),"-,-".into());}}
            }
        }
        for (ordinal,&kind) in rooms.as_slice().iter().enumerate(){
            let room=kind.name();
            // CrystalPath only consumes potion/scroll decks and no supplies;
            // those two are projected jointly. Omit the entire uniqueness loop
            // when neither is requested. The auxiliary keys remain separate.
            let skip_crystal=room=="CrystalPathRoom"&&self.projection.is_some_and(|c|!matches!(c,POTION|SCROLL));
            if audit||(!kind.no_query_effects()&&!skip_crystal){
                let planned=self.state.room_with_supply_into(floor,depth,ordinal,room,supplies,&mut self.room_items,&mut self.carrier_items)?;
                if audit||room!="PlantsRoom"{
                    emit!(room,ordinal as i32,planned.then_some(self.room_items.as_slice()),"-".into());
                }
                if !self.carrier_items.is_empty(){
                    emit!("RoomCarrier",-1,Some(&self.carrier_items),if audit{ordinal.to_string().into()}else{"-".into()});
                }
            }
            let aux=super::remaining::auxiliary(room);
            if !aux.is_empty(){
                let mut row=[fixed("",0);4];assert!(aux.len()<=row.len());
                for (i,&name) in aux.iter().enumerate(){row[i]=fixed(name,1);}
                emit!("RoomAux",ordinal as i32,Some(&row[..aux.len()]),"-".into());
            }
        }
        let mut row=[fixed("",0);16];assert!(supplies.len()<=row.len());
        for (i,&s) in supplies.iter().enumerate(){row[i]=s.fields();}
        emit!("SupplyLeft",-1,Some(&row[..supplies.len()]),"-".into());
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
/// The final Vault room uses six rewards drawn from the run-global decks.
pub(super) fn imp_rewards(seed:u64)->Result<(u32,Vec<ItemRecord>),String>{
    let mut plan=WorldPlan::new(seed);
    while plan.depth<=19{
        let depth=plan.depth;let mut imp=None;
        plan.visit_floor(false,|source|{
            if source.name=="Imp"{imp=Some(source.items.unwrap_or(&[]).to_vec());true}else{false}
        })?;
        if let Some(items)=imp{return Ok((depth,items))}
    }
    Err("no Imp rewards".into())
}
/// Transparent reference implementation: scan all 20 floors, excluding duplicated
/// pre-container/initial-supply views. No JNI, no Java, no seed database.
/// Typed item records avoid per-item serialization; do not confuse with the
/// specialized first-floor filter's performance.
pub fn matches(seed:u64,target:ItemId,min_level:u8,uncursed:bool)->Result<bool,String>{
    matches_in(seed,target,min_level,uncursed,1,24)
}
/// Restrict the matched source floors, while still consuming every earlier
/// deck draw. An artifact drawn before the window cannot appear again.
pub fn matches_in(seed:u64,target:ItemId,min_level:u8,uncursed:bool,first:u32,last:u32)->Result<bool,String>{
    if first<1||last>24||first>last{return Err("invalid floor range".into())}
    if target.category>=N||target.slot>=TABLES[target.category].names.len(){return Err("invalid target".into())}
    if target.category==ARTIFACT{return super::artifact::matches_in(seed,target,min_level,uncursed,first,last)}
    let mut plan=WorldPlan::projected(seed,target.category);
    let target=target.name();
    let predicate=|s:SourceView<'_>|s.items.is_some_and(|items|items.iter().any(|item|
        item.name==target&&item.level>=min_level&&(!uncursed||!item.cursed)));
    while plan.depth<=last{
        let in_range=plan.depth>=first;
        if plan.visit_floor(false,|s|in_range&&predicate(s))?.unwrap_or(false){return Ok(true)}
    }
    Ok(false)
}
/// Explicit scope. Branches only include independently verified guaranteed
/// supplies. Geometry-dependent Vault extras never masquerade as exact hits.
#[repr(i32)]
#[derive(Clone,Copy,Debug,PartialEq,Eq)]
pub enum SearchScope{Regular=0,Mining=1,VaultBase=2,AllVerified=3}
impl SearchScope{
    pub fn parse(value:i32)->Option<Self>{match value{0=>Some(Self::Regular),1=>Some(Self::Mining),2=>Some(Self::VaultBase),3=>Some(Self::AllVerified),_=>None}}
}
pub fn matches_scoped(seed:u64,target:ItemId,min_level:u8,uncursed:bool,first:u32,last:u32,scope:SearchScope)->Result<bool,String>{
    if first<1||last>24||first>last||target.category>=N||target.slot>=TABLES[target.category].names.len(){return Err("invalid condition".into())}
    if matches!(scope,SearchScope::Regular|SearchScope::AllVerified){
        if matches_in(seed,target,min_level,uncursed,first,last)?{return Ok(true)}
    }
    if scope==SearchScope::Regular{return Ok(false)}
    if matches!(scope,SearchScope::Mining|SearchScope::AllVerified)
        &&super::side::mining_matches(seed,target,min_level,first,last){return Ok(true)}
    if matches!(scope,SearchScope::VaultBase|SearchScope::AllVerified)
        &&super::side::vault_local_matches(seed,target,min_level,uncursed,first,last){return Ok(true)}
    // Imp rewards are already tested by Main / AllVerified. Only a Vault-only
    // query needs them separately, and only for eligible gear classes.
    let depth=super::side::vault_depth(seed);
    if scope==SearchScope::VaultBase&&first<=depth&&depth<=last&&
        matches!(target.category,ARTIFACT|RING|WAND|WEP_T4|WEP_T5|MIS_T4|MIS_T5|ARMOR){
        let mut plan=WorldPlan::projected(seed,target.category);
        while plan.depth<=depth{
            let mut found=None;
            plan.visit_floor(false,|source|{
                if source.name!="Imp"{return false}
                found=Some(source.items.is_some_and(|items|items.iter().any(|i|
                    i.name==target.name()&&i.level>=min_level&&(!uncursed||!i.cursed))));
                true
            })?;
            if let Some(hit)=found{return Ok(hit)}
        }
        return Err("no Imp rewards".into())
    }
    Ok(false)
}
/// Count all matching seeds and return the first 32 in ascending order.
pub fn scan(target:ItemId,min_level:u8,uncursed:bool,count:u64,workers:usize)->Result<(u64,Vec<u64>),String>{
    scan_range(target,min_level,uncursed,1,24,0,count,workers)
}
pub const TOTAL_SEEDS:u64=5429503678976;
pub fn scan_range(target:ItemId,min_level:u8,uncursed:bool,first:u32,last:u32,start:u64,count:u64,workers:usize)->Result<(u64,Vec<u64>),String>{
    scan_scoped(target,min_level,uncursed,first,last,start,count,workers,SearchScope::Regular)
}
pub fn scan_scoped(target:ItemId,min_level:u8,uncursed:bool,first:u32,last:u32,start:u64,count:u64,workers:usize,scope:SearchScope)->Result<(u64,Vec<u64>),String>{
    if count==0||workers==0||workers>256||start>=TOTAL_SEEDS||count>TOTAL_SEEDS-start{return Err("invalid window".into())}
    if first<1||last>24||first>last||target.category>=N||target.slot>=TABLES[target.category].names.len(){return Err("invalid condition".into())}
    std::thread::scope(|threads|{
        let mut tasks=Vec::new();let w=(workers as u64).min(count);
        for id in 0..w{
            let lo=start+count/w*id+(count%w).min(id);
            let hi=start+count/w*(id+1)+(count%w).min(id+1);
            tasks.push(threads.spawn(move||->Result<(u64,Vec<u64>),String>{
                let mut n=0;let mut examples=Vec::new();
                for seed in lo..hi{let hit=if scope==SearchScope::Regular{matches_in(seed,target,min_level,uncursed,first,last)?}else{matches_scoped(seed,target,min_level,uncursed,first,last,scope)?};if hit{n+=1;if examples.len()<32{examples.push(seed);}}}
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
    // Verify EVERY catalog category on EVERY regular floor. Unlike a handful
    // of boolean queries, ordered records detect hidden level/curse/effect or
    // quantity changes, even if a later item happens to match too.
    #[test]
    #[ignore="release-mode exhaustive projection audit"]
    fn category_projection_exact_10000(){
        let mut records=0u64;let mut floors=0u64;
        for seed in 0..10000{
            let mut exact=WorldPlan::new(seed);
            let mut reference=Vec::with_capacity(20);
            while exact.depth<=24{
                let mut row:Vec<ItemRecord>=Vec::new();
                exact.visit_floor(false,|s|{row.extend_from_slice(s.items.unwrap_or(&[]));false}).unwrap();
                reference.push(row);
            }
            for cat in 0..N{
                let names=TABLES[cat].names;if names.is_empty(){continue}
                let mut projected=WorldPlan::projected(seed,cat);
                for expected in &reference{
                    let depth=projected.depth;
                    let mut actual=Vec::new();
                    projected.visit_floor(false,|s|{
                        actual.extend(s.items.unwrap_or(&[]).iter().copied().filter(|i|names.contains(&i.name)));false
                    }).unwrap();
                    let want:Vec<_>=expected.iter().copied().filter(|i|names.contains(&i.name)).collect();
                    assert_eq!(actual,want,"projection seed={seed} depth={depth} category={cat}");
                    records+=want.len() as u64;floors+=1;
                }
            }
        }
        println!("CATEGORY_PROJECTION seeds=10000 category_floors={floors} records={records} mismatched=0");
    }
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
    fn generic_query_parity_10000(){
        let conditions=[("WandOfFireblast",3,false),("PotionOfLiquidFlame",0,false),
            ("LeatherArmor",2,true),("RingOfHaste",1,false),("ChronoflowPocketWatch",0,true),
            ("ScrollOfUpgrade",0,false),("PotionOfStrength",0,false)];
        let ids=conditions.map(|(name,_,_)|ItemId::parse(name).unwrap());
        for seed in 0..10000{
            let mut plan=WorldPlan::new(seed);let mut expected=[false;7];
            while let Some(floor)=plan.next_floor().unwrap(){
                for r in floor.sources.iter().filter(|r|!matches!(r.name,"Supply"|"Natural"|"PlantsRoom")){
                    for item in r.items.iter().flatten(){
                        for (i,(name,min,uncursed)) in conditions.iter().enumerate(){
                            expected[i]|=item.name==*name&&item.level>=*min&&(!*uncursed||!item.cursed);
                        }
                    }
                }
            }
            for (i,(name,min,uncursed)) in conditions.iter().enumerate(){
                assert_eq!(matches(seed,ids[i],*min,*uncursed).unwrap(),expected[i],"{name}/{seed}");
            }
        }
        println!("GENERIC_QUERY_PARITY seeds=10000 conditions=7 mismatched=0");
    }
    #[test]
    fn range_query_parity_10000(){
        let names=["ChronoflowPocketWatch","WandOfFireblast","LeatherArmor"];
        let ids=names.map(|name|ItemId::parse(name).unwrap());
        let windows=[(1,4),(6,14),(16,24)];
        for seed in 0..10000{
            let mut plan=WorldPlan::new(seed);let mut expected=[[false;3];3];
            while let Some(floor)=plan.next_floor().unwrap(){
                for (w,(first,last)) in windows.iter().enumerate(){
                    if floor.depth<*first||floor.depth>*last{continue}
                    for item in floor.sources.iter().filter(|r|!matches!(r.name,"Supply"|"Natural"|"PlantsRoom")).filter_map(|r|r.items.as_ref()).flatten(){
                        for (i,name) in names.iter().enumerate(){expected[w][i]|=item.name==*name&&!item.cursed;}
                    }
                }
            }
            for (w,(first,last)) in windows.iter().enumerate(){
                for(i,id)in ids.iter().enumerate(){
                    assert_eq!(matches_in(seed,*id,0,true,*first,*last).unwrap(),expected[w][i],"{seed}/{w}/{i}");
                }
            }
        }
        assert_eq!(scan_range(ids[0],0,true,1,4,12345,10000,1).unwrap(),scan_range(ids[0],0,true,1,4,12345,10000,4).unwrap());
        assert!(scan_range(ids[0],0,true,1,4,TOTAL_SEEDS-1,2,1).is_err());
        println!("RANGE_QUERY_PARITY seeds=10000 windows=3 conditions=3 mismatched=0");
    }
    #[test]
    fn scoped_queries_10000(){
        let food=ItemId::parse("Food").unwrap();let weapon=ItemId::parse("Shortsword").unwrap();
        for seed in 0..10000{
            let m=super::super::side::mining(seed).unwrap();
            let v=super::super::side::vault_base(seed).unwrap();
            for (target,scope,depth,items) in [(food,SearchScope::Mining,m.depth,m.food.as_slice()),
                (weapon,SearchScope::VaultBase,v.depth,v.items.as_slice())]{
                let expected=items.iter().any(|i|i.name==target.name());
                assert_eq!(matches_scoped(seed,target,0,true,depth,depth,scope).unwrap(),expected);
                assert!(!matches_scoped(seed,target,0,true,1,4,scope).unwrap());
                let leveled=items.iter().any(|i|i.name==target.name()&&i.level>=1);
                assert_eq!(matches_scoped(seed,target,1,true,1,24,scope).unwrap(),leveled);
                let regular=matches_in(seed,target,0,true,depth,depth).unwrap();
                assert_eq!(matches_scoped(seed,target,0,true,depth,depth,SearchScope::AllVerified).unwrap(),expected||regular);
            }
        }
        println!("SCOPED_QUERY_PARITY seeds=10000 scopes=3 mismatched=0");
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
