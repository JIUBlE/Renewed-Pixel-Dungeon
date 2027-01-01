//! Fixed initial boss drops and the isolated v5 mining food stream.
//! Branch entrance is the actual seed-selected Blacksmith quest floor.
use super::*;
use super::layout::LayoutRun;
const MINE_FOOD:u64=0x4d494e45464f4f35;
pub struct MinePlan{pub depth:u32,pub quest_type:u32,pub food:Vec<ItemRecord>}
pub fn mining_food(seed:u64,depth:u32,quest_type:u32)->Vec<ItemRecord>{
    let floor=floor_seed(seed,depth,1);
    let mut state=RunState::new(seed);
    let count=if quest_type==2{2}else{1};
    (0..count).map(|i|{
        let mut rng=Rng::game(floor^MINE_FOOD^STEP.wrapping_mul(i+1));
        fields(state.defaults(FOOD,&mut rng,depth))
    }).collect()
}
pub fn mining(seed:u64)->Result<MinePlan,String>{
    let mut run=LayoutRun::new(seed);let mut floors=Rng::game(seed);floors.advance(2);
    for depth in 1..=14{
        let floor=floors.long();if depth%5==0{continue}
        let feeling=run.feeling_at(floor,depth);
        run.rooms_at(floor,depth,feeling);
        if let Some((d,quest_type))=run.smith_quest(){
            return Ok(MinePlan{depth:d,quest_type,food:mining_food(seed,d,quest_type)})
        }
    }
    Err("no Blacksmith quest floor".into())
}
/// Fixed items at initial build, excluding Bones and rewards of boss combat.
pub fn boss_initial(depth:u32)->Option<Vec<ItemRecord>>{
    match depth{5|15|20|25=>Some(Vec::new()),10=>Some(vec![fixed("IronKey",1)]),
        26=>Some(vec![fixed("Amulet",1)]),_=>None}
}
#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    #[ignore="requires independent Java branch manifest"]
    fn java_mining_10000(){
        use std::io::BufRead;
        let input=std::fs::File::open(std::env::var("RENEWED_SIDE_VECTORS").unwrap()).unwrap();
        let mut lines=std::io::BufReader::new(input).lines();
        assert_eq!(lines.next().unwrap().unwrap(),"seed\tdepth\ttype\titems");
        let mut seeds=0;
        for line in lines{
            let ln=line.unwrap();let f:Vec<_>=ln.split('\t').collect();
            let seed=f[0].parse::<u64>().unwrap();let m=mining(seed).unwrap();
            assert_eq!(m.depth.to_string(),f[1],"depth {seed}");
            assert_eq!(m.quest_type.to_string(),f[2],"type {seed}");
            assert_eq!(join_records(m.food),f[3],"food {seed}");
            seeds+=1;
        }
        assert_eq!(seeds,10000);
        println!("MINING_BRANCH_PARITY seeds={seeds} mismatched=0");
    }
}
