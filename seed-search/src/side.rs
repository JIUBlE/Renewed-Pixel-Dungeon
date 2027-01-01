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
/// The seed-independent guarantee of which source requests exist is checked
/// separately from optional enemy-tier rewards. Initial vault equipment slots
/// are the first four T0 entries (two melee, one missile, one armor).
pub struct VaultBasePlan{pub depth:u32,pub items:Vec<ItemRecord>}
pub fn vault_base_at(seed:u64,depth:u32)->Vec<ItemRecord>{
    const EQUIP:u64=0x5641554c54455135;
    const CONSUM:u64=0x5641554c54434f35;
    const FOOD_STREAM:u64=0x5641554c54464f35;
    let floor=floor_seed(seed,depth,1);let mut state=RunState::new(seed);
    let mut rng=Rng::game(floor^EQUIP^STEP);
    let mut items=Vec::with_capacity(13);
    for cat in [WEP_T2,WEP_T2,MIS_T2]{
        let mut item=state.defaults(cat,&mut rng,depth);
        rng.bounded(3); // T0 always removes enchantment, but retains the roll
        item.level=0;item.cursed=false;item.effect="-";items.push(fields(item));
    }
    items.push(fields(plain(ItemId{category:ARMOR,slot:1})));
    items.push(fixed("Dart",2));
    let mut rng=Rng::game(floor^CONSUM^STEP);
    let mut names=[["PotionOfFrost","PotionOfLevitation"][rng.bounded(2) as usize],
        ["Mageroyal$Seed","Icecap$Seed","Stormvine$Seed"][rng.bounded(3) as usize],
        ["ScrollOfMirrorImage","ScrollOfTeleportation"][rng.bounded(2) as usize],
        ["StoneOfFlock","StoneOfShock","StoneOfFear"][rng.bounded(3) as usize]];
    for i in (1..names.len()).rev(){names.swap(i,rng.bounded(i as u32+1) as usize);}
    items.push(fixed("PotionOfHealing",1));
    items.extend(names.map(|name|fixed(name,1)));
    for i in 1..=3{
        let mut rng=Rng::game(floor^FOOD_STREAM^STEP.wrapping_mul(i));
        items.push(fields(state.defaults(FOOD,&mut rng,depth)));
    }
    items
}
pub fn vault_base(seed:u64)->Result<VaultBasePlan,String>{
    let mut run=LayoutRun::new(seed);let mut floors=Rng::game(seed);floors.advance(2);
    for depth in 1..=19{
        let floor=floors.long();if depth%5==0{continue}
        let feeling=run.feeling_at(floor,depth);run.rooms_at(floor,depth,feeling);
        if let Some(d)=run.imp_depth(){return Ok(VaultBasePlan{depth:d,items:vault_base_at(seed,d)})}
    }
    Err("no Imp quest floor".into())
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
    #[ignore="requires independent Java vault manifest"]
    fn java_vault_base_10000(){
        use std::io::BufRead;
        let input=std::fs::File::open(std::env::var("RENEWED_VAULT_VECTORS").unwrap()).unwrap();
        let mut lines=std::io::BufReader::new(input).lines();
        assert_eq!(lines.next().unwrap().unwrap(),"seed\tdepth\titems");
        let mut seeds=0;
        for line in lines{
            let ln=line.unwrap();let f:Vec<_>=ln.split('\t').collect();
            let seed=f[0].parse::<u64>().unwrap();let m=vault_base(seed).unwrap();
            assert_eq!(m.depth.to_string(),f[1],"depth {seed}");
            assert_eq!(join_records(m.items),f[2],"vault initial {seed}");
            seeds+=1;
        }
        assert_eq!(seeds,10000);
        println!("VAULT_BASE_PARITY seeds={seeds} mismatched=0");
    }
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
