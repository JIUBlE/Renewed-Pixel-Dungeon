//! Exact artifact-only projection of the v5 planned-content state machine.
//! General and artifact card order, room ordinals, local RNG and the carrier
//! cleansing rule are retained. Unrelated sources cannot consume either of
//! those decks or affect a later artifact roll through a supply.
//! A drawn artifact is unique until the end of the run; it cannot reappear.
use super::*;
use super::layout::{LayoutRun,Feeling};

fn visit(seed:u64,mut emit:impl FnMut(ItemRecord)->bool)->Result<(),String>{
    let mut state=RunState::new(seed);
    let mut layout=LayoutRun::new(seed);
    let is_artifact=|i:&ItemRecord|TABLES[ARTIFACT].names.contains(&i.name);
    for depth in 1..=24{
        if depth%5==0{continue}
        let floor=floor_seed(seed,depth,0);
        let (feeling,mut supplies)=layout.supplies_at(floor,&mut state,depth);
        let n=count(floor)+usize::from(feeling==Feeling::Large)*2;
        // Every natural general card is drawn. The non-artifact object and
        // carrier need not be generated: neither can draw an artifact.
        for ordinal in 0..n{
            let mut rng=item_rng(floor,ordinal);
            if state.general.draw(&mut rng)!=ARTIFACT{continue}
            let primary=state.category(ARTIFACT,&mut rng,depth);
            if primary.id.category!=ARTIFACT{continue}
            let (_,items)=state.container_at(floor,depth,ordinal,primary);
            if emit(fields(items[0].unwrap())){return Ok(())}
        }
        let rooms=layout.rooms_at(floor,depth,feeling);
        if let Some(("Imp",rng))=layout.take_regional_quest(){
            let(items,_)=state.regional_quest("Imp",rng,depth);
            for i in items{if is_artifact(&i)&&emit(i){return Ok(())}}
        }
        for(ordinal,&room)in rooms.iter().enumerate(){
            // Complete list of room sources that draw either the general or
            // unique artifact deck; their artifact rolls do not use supplies.
            if !matches!(room,"GrassyGraveRoom"|"SecretSummoningRoom"|"MassGraveRoom"|"PitRoom"|"CrystalChoiceRoom"|"CrystalVaultRoom"|"SecretChestChasmRoom"|"ShopRoom"){continue}
            let loot=state.room_with_supply_at(floor,depth,ordinal,room,&mut supplies)?;
            for i in loot.items.into_iter().flatten(){
                if is_artifact(&i)&&emit(i){return Ok(())}
            }
        }
    }
    Ok(())
}
pub(super) fn matches(seed:u64,target:ItemId,min_level:u8,uncursed:bool)->Result<bool,String>{
    let mut found=false;
    let name=target.name();
    visit(seed,|i|{
        if i.name!=name{return false}
        found=i.level>=min_level&&(!uncursed||!i.cursed);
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
        if projected{visit(seed,&mut collect).unwrap();}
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
