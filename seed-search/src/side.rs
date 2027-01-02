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
/// Exact preassigned Vault sources; enemy-dependent rooms are deliberately
/// excluded. The seed determines room roles, equipment and unconditional aids.
pub struct VaultBasePlan{pub depth:u32,pub items:Vec<ItemRecord>}
const EQUIP:u64=0x5641554c54455135;
const CONSUM:u64=0x5641554c54434f35;
const ROOMS:u64=0x5641554c54524f35;
const FOOD_STREAM:u64=0x5641554c54464f35;
struct VaultDeck{rows:[[Option<Item>;6];4],lower:usize,higher:usize}
impl VaultDeck{
    fn new(seed:u64,floor:u64,depth:u32)->Self{
        let mut state=RunState::new(seed);
        let mut used=Vec::<ItemId>::with_capacity(24);
        let mut rows=[[None;6];4];
        for tier in 0usize..4{
            let mut rng=Rng::game(floor^EQUIP^STEP.wrapping_mul(tier as u64+1));
            let cats=[WEP_T2+tier.saturating_sub(1),WEP_T2+tier,MIS_T2+tier,ARMOR,WAND,RING];
            for (slot,cat) in cats.into_iter().enumerate(){
                let mut item=if slot==3{plain(ItemId{category:ARMOR,slot:tier+1})}
                else{loop{
                    let i=state.defaults(cat,&mut rng,depth);
                    let unique=!(slot==0&&tier<=1 || slot==1&&tier==0);
                    if unique&&used.contains(&i.id){continue}
                    if matches!(i.name(),"WandOfRegrowth"|"WandOfTransfusion"|"WandOfCorruption"|"RingOfWealth"|"RingOfMight"|"RingOfForce"){continue}
                    break i
                }};
                used.push(item.id);
                item.level=if tier>0&&slot==0{tier as u8+1}else{tier as u8};
                if slot<=3{
                    item.effect=if rng.bounded(3)>=tier as u32{"-"}else{super::remaining::good_except(&mut rng,slot==3,item.effect)};
                }
                item.cursed=false;
                rows[tier][slot]=Some(item);
            }
        }
        Self{rows,lower:0,higher:0}
    }
    fn take(&mut self,tier:usize)->ItemRecord{
        let cursor=if tier>=2{&mut self.higher}else{&mut self.lower};
        let mut i=*cursor;
        if i>=6{i=0;*cursor=0}else{*cursor+=1}
        for _ in 0..6{
            if let Some(item)=self.rows[tier][i].take(){return fields(item)}
            i=(i+1)%6;
        }
        unreachable!("guaranteed Vault requests cannot exhaust a tier")
    }
}
fn shuffle<T>(items:&mut[T],rng:&mut Rng){
    for i in (1..items.len()).rev(){items.swap(i,rng.bounded(i as u32+1) as usize);}
}
/// Port of VaultRoom's weighted selection and the three treasure shuffles.
/// Constructors consume one size-category roll and long rooms one orientation.
fn room_roles(floor:u64)->(bool,[[usize;3];3]){
    let mut rng=Rng::game(floor^ROOMS);
    rng.float(); // entrance constructor
    let mut weights=[2.,2.,2.,2.,2.,1.,1.,1.,1.,1.];
    let(mut sizes,mut alternating)=(0,false);
    while sizes<9{
        let r=weighted(&weights,&mut rng);weights[r]-=1.;
        rng.float(); // StandardRoom size
        if matches!(r,5|6){rng.bounded(2);sizes+=2}else{sizes+=1}
        if r==8{alternating=true}
    }
    rng.float();rng.bounded(2); // long token room
    rng.float(); // simple enemy room
    let mut roles=[[0,1,2];3];
    for row in &mut roles{shuffle(row,&mut rng);}
    (alternating,roles)
}
pub fn vault_base_at(seed:u64,depth:u32)->Vec<ItemRecord>{
    let floor=floor_seed(seed,depth,1);let mut state=RunState::new(seed);
    let mut deck=VaultDeck::new(seed,floor,depth);
    let mut items=Vec::with_capacity(32);
    for _ in 0..4{items.push(deck.take(0));}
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
    let (alternating,roles)=room_roles(floor);
    // Draw fixed sources in room-list order, not map paint order.
    if alternating{items.push(deck.take(0));}
    let mut rng=Rng::game(floor^CONSUM^STEP.wrapping_mul(4));
    let mut t3=[
        ["PotionOfExperience","PotionOfInvisibility"][rng.bounded(2) as usize],
        ["Earthroot$Seed","Starflower$Seed"][rng.bounded(2) as usize],
        ["ScrollOfRetribution","ScrollOfTransmutation"][rng.bounded(2) as usize],
        ["StoneOfEnchantment","StoneOfAugmentation"][rng.bounded(2) as usize],
        "PotionOfHealing"];
    shuffle(&mut t3,&mut rng);
    let mut c3=0;
    items.push(deck.take(3));items.push(fixed(t3[c3],1));c3+=1; // tokens
    for j in 0..7{
        let tier=j%3+1;let role=roles[tier-1][j/3];
        items.push(deck.take(tier));
        match tier{
            2=>match role{
                0=>items.push(fixed("PotionOfHealing",1)), // unconditional T2 prize
                1=>items.push(fixed("PotionOfLiquidFlame",1)),
                2=>items.push(fixed("PotionOfPurity",1)),
                _=>unreachable!()
            },
            3=>{
                items.push(fixed(t3[c3],1));c3+=1;
                match role{
                    0=>items.push(fixed("PotionOfInvisibility",1)),
                    2=>items.push(fixed("StoneOfBlink",1)),
                    _=>{}
                }
            },
            _=>{}
        }
    }
    items.push(fixed("PotionOfHealing",1)); // entrance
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
            assert_eq!(join_records(m.items),f[2],"vault guaranteed {seed}");
            seeds+=1;
        }
        assert_eq!(seeds,10000);
        println!("VAULT_GUARANTEED_PARITY seeds={seeds} mismatched=0");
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
