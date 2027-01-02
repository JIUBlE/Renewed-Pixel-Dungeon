//! Fixed initial boss drops and the isolated v5 mining food stream.
//! Branch entrance is the actual seed-selected Blacksmith quest floor.
use super::*;
const MINE_DEPTH:u64=0x4252414e43484d35;
const MINE_TYPE:u64=0x4252414e43485435;
const VAULT_DEPTH:u64=0x4252414e43485635;
#[inline] pub fn mining_depth(seed:u64)->u32{12+Rng::game(seed^MINE_DEPTH).bounded(3)}
#[inline] pub fn mining_type(seed:u64)->u32{1+Rng::game(seed^MINE_TYPE).bounded(2)}
#[inline] pub fn vault_depth(seed:u64)->u32{17+Rng::game(seed^VAULT_DEPTH).bounded(3)}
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
    let depth=mining_depth(seed);let quest_type=mining_type(seed);
    Ok(MinePlan{depth,quest_type,food:mining_food(seed,depth,quest_type)})
}
/// Exact preassigned Vault sources; every initial heap, including rewards.
pub struct VaultBasePlan{pub depth:u32,pub items:Vec<ItemRecord>}
const EQUIP:u64=0x5641554c54455135;
const CONSUM:u64=0x5641554c54434f35;
const ROOMS:u64=0x5641554c54524f35;
const FOOD_STREAM:u64=0x5641554c54464f35;
const ENCOUNTER:u64=0x5641554c54454e35;
const PUZZLE:u64=0x5641554c54505535;
struct VaultDeck{
    rows:[[Option<Item>;6];4],lower:usize,higher:usize,
    used:[u32;N],cycles:[u64;4],floor:u64,depth:u32,
}
impl VaultDeck{
    fn new(floor:u64,depth:u32)->Self{
        Self{rows:[[None;6];4],lower:0,higher:0,used:[0;N],cycles:[0;4],floor,depth}
    }
    fn fill(&mut self,tier:usize){
        let cycle=self.cycles[tier];self.cycles[tier]+=1;
        let mut rng=Rng::game(self.floor^EQUIP^STEP.wrapping_mul(tier as u64+1+4*cycle));
        let cats=[WEP_T2+tier.saturating_sub(1),WEP_T2+tier,MIS_T2+tier,ARMOR,WAND,RING];
        for (slot,cat) in cats.into_iter().enumerate(){
            let mut item=if slot==3{plain(ItemId{category:ARMOR,slot:tier+1})}
            else{loop{
                let i=local_default(cat,&mut rng,self.depth);
                let unique=!(slot==0&&tier<=1 || slot==1&&tier==0);
                if unique&&self.used[i.id.category]&(1u32<<i.id.slot)!=0{continue}
                if matches!(i.name(),"WandOfRegrowth"|"WandOfTransfusion"|"WandOfCorruption"|"RingOfWealth"|"RingOfMight"|"RingOfForce"){continue}
                break i
            }};
            self.used[item.id.category]|=1u32<<item.id.slot;
            item.level=if tier>0&&slot==0{tier as u8+1}else{tier as u8};
            if slot<=3{
                item.effect=if rng.bounded(3)>=tier as u32{"-"}else{super::remaining::good_except(&mut rng,slot==3,item.effect)};
            }
            item.cursed=false;self.rows[tier][slot]=Some(item);
        }
    }
    fn take(&mut self,tier:usize)->ItemRecord{
        // Java refills ALL empty tiers before each draw, not just the requested one.
        for t in 0..4{if self.rows[t].iter().all(Option::is_none){self.fill(t)}}
        let cursor=if tier>=2{&mut self.higher}else{&mut self.lower};
        let mut i=*cursor;
        if i>=6{i=0;*cursor=0}else{*cursor+=1}
        for _ in 0..6{
            if let Some(item)=self.rows[tier][i].take(){return fields(item)}
            i=(i+1)%6;
        }
        unreachable!("Vault equipment refill failed")
    }
}
#[inline]
fn local_default(cat:usize,rng:&mut Rng,depth:u32)->Item{
    let table=TABLES[cat];debug_assert!(table.secondary.is_none()&&!table.primary.is_empty());
    properties_at_depth(ItemId{category:cat,slot:weighted(table.primary,rng)},rng,depth)
}
fn shuffle<T>(items:&mut[T],rng:&mut Rng){
    for i in (1..items.len()).rev(){items.swap(i,rng.bounded(i as u32+1) as usize);}
}
/// Port of VaultRoom's weighted selection and the three treasure shuffles.
/// Constructors consume one size-category roll and long rooms one orientation.
fn room_roles(floor:u64)->([usize;9],[[usize;3];3]){
    let mut rng=Rng::game(floor^ROOMS);
    rng.float(); // entrance constructor
    let mut weights=[2.,2.,2.,2.,2.,1.,1.,1.,1.,1.];
    let mut sizes=0;let mut normal=[usize::MAX;9];let mut n=0;
    while sizes<9{
        let r=weighted(&weights,&mut rng);weights[r]-=1.;
        rng.float(); // StandardRoom size
        if matches!(r,5|6){rng.bounded(2);sizes+=2}else{sizes+=1}
        normal[n]=r;n+=1;
    }
    rng.float();rng.bounded(2); // long token room
    rng.float(); // simple enemy room
    let mut roles=[[0,1,2];3];
    for row in &mut roles{shuffle(row,&mut rng);}
    (normal,roles)
}
fn consumables(floor:u64,tier:usize)->[&'static str;5]{
    let mut rng=Rng::game(floor^CONSUM^STEP.wrapping_mul(tier as u64+1));
    let mut row=match tier{
        1=>[
            ["PotionOfToxicGas","PotionOfParalyticGas"][rng.bounded(2) as usize],
            ["Firebloom$Seed","Sorrowmoss$Seed","Blindweed$Seed"][rng.bounded(3) as usize],
            ["ScrollOfRecharging","ScrollOfTerror"][rng.bounded(2) as usize],
            ["StoneOfDeepSleep","StoneOfClairvoyance","StoneOfAggression"][rng.bounded(3) as usize],"PotionOfHealing"],
        2=>[
            ["PotionOfMindVision","PotionOfLiquidFlame"][rng.bounded(2) as usize],
            ["Swiftthistle$Seed","Sungrass$Seed"][rng.bounded(2) as usize],
            ["ScrollOfLullaby","ScrollOfMagicMapping"][rng.bounded(2) as usize],
            ["StoneOfBlast","StoneOfBlink"][rng.bounded(2) as usize],"PotionOfHealing"],
        3=>[
            ["PotionOfExperience","PotionOfInvisibility"][rng.bounded(2) as usize],
            ["Earthroot$Seed","Starflower$Seed"][rng.bounded(2) as usize],
            ["ScrollOfRetribution","ScrollOfTransmutation"][rng.bounded(2) as usize],
            ["StoneOfEnchantment","StoneOfAugmentation"][rng.bounded(2) as usize],"PotionOfHealing"],
        _=>unreachable!(),
    };
    if tier<3{shuffle(&mut row[..4],&mut rng);row.rotate_right(1);}
    else{shuffle(&mut row,&mut rng);}
    row
}
pub fn vault_base_at(seed:u64,depth:u32)->Vec<ItemRecord>{
    let floor=floor_seed(seed,depth,1);let mut state=RunState::new(seed);
    let mut deck=VaultDeck::new(floor,depth);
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
    let (normal,roles)=room_roles(floor);
    let mut encounter=Rng::game(floor^ENCOUNTER);
    // Same canonical order as the actual game's room-object plan.
    for role in normal{
        if role==8{items.push(deck.take(0));}
        else if matches!(role,2|4){
            let roll=encounter.bounded(4) as usize;
            if role==2{encounter.bounded(4);}// reserved safe corner
            items.push(deck.take(if roll<2{1}else{roll}));
        }
    }
    items.push(deck.take(3)); // tokens
    items.push(deck.take(2+encounter.bounded(2) as usize)); // simple enemy treasure
    let mut prizes=Vec::with_capacity(8);
    prizes.push((3,3)); // token room sentinel
    let mut token_count=0;
    for j in 0..7{
        let tier=j%3+1;let role=roles[tier-1][j/3];
        items.push(deck.take(tier));prizes.push((tier,role));
        if !(tier==2&&role==0 || tier==3&&role==1){token_count+=1;}
    }
    let mut puzzle=Rng::game(floor^PUZZLE);shuffle(&mut prizes,&mut puzzle);
    let pools=[["";5],consumables(floor,1),consumables(floor,2),consumables(floor,3)];
    let mut cursor=[0usize;4];let mut aids:Vec<&'static str>=Vec::with_capacity(2);
    for (tier,role) in prizes{
        let use_aid=tier==1 || tier==2&&role!=0;
        if use_aid&&!aids.is_empty(){let i=puzzle.bounded(aids.len() as u32) as usize;aids.remove(i);}
        else{
            items.push(fixed(pools[tier][cursor[tier]],1));cursor[tier]+=1;
        }
        if tier==3&&matches!(role,0|2){
            let aid=if role==0{"PotionOfInvisibility"}else{"StoneOfBlink"};
            aids.push(aid);items.push(fixed(aid,1));
        }
        if tier==2&&matches!(role,1|2){
            items.push(fixed(if role==1{"PotionOfLiquidFlame"}else{"PotionOfPurity"},1));
        }
    }
    items.push(fixed("PotionOfHealing",1));
    items.push(fixed("VaultBeacon",2));
    for _ in 0..token_count{items.push(fixed("DwarfToken",1));}
    items.push(fixed("ImpStatue",1));
    items
}
/// Exact target-local branch filters. No map generation or unrelated reward
/// streams. All skipped sources are independently seeded; no card is skipped
/// within the equipment deck when equipment is requested.
pub(super) fn mining_matches(seed:u64,target:ItemId,min_level:u8,first:u32,last:u32)->bool{
    let depth=mining_depth(seed);
    if target.category!=FOOD||min_level!=0||depth<first||depth>last{return false}
    let floor=floor_seed(seed,depth,1);let n=if mining_type(seed)==2{2}else{1};
    (1..=n).any(|i|{
        let mut rng=Rng::game(floor^MINE_FOOD^STEP.wrapping_mul(i));
        local_default(FOOD,&mut rng,depth).id==target
    })
}
pub(super) fn vault_local_matches(seed:u64,target:ItemId,min_level:u8,uncursed:bool,first:u32,last:u32)->bool{
    let depth=vault_depth(seed);
    if depth<first||depth>last{return false}
    let floor=floor_seed(seed,depth,1);
    let name=target.name();
    match target.category{
        FOOD=>{
            if min_level!=0{return false}
            (1..=3).any(|i|{
                let mut rng=Rng::game(floor^FOOD_STREAM^STEP.wrapping_mul(i));
                local_default(FOOD,&mut rng,depth).id==target
            })
        }
        POTION|SCROLL|SEED|STONE=>{
            if min_level!=0{return false}
            if name=="PotionOfHealing"{return true}
            let mut rng=Rng::game(floor^CONSUM^STEP);
            let names=[["PotionOfFrost","PotionOfLevitation"][rng.bounded(2) as usize],
                ["Mageroyal$Seed","Icecap$Seed","Stormvine$Seed"][rng.bounded(3) as usize],
                ["ScrollOfMirrorImage","ScrollOfTeleportation"][rng.bounded(2) as usize],
                ["StoneOfFlock","StoneOfShock","StoneOfFear"][rng.bounded(3) as usize]];
            if names.contains(&name){return true}
            let (_,roles)=room_roles(floor);
            let mut prizes=[(3,3);8]; // token room sentinel at index 0
            for j in 0..7{let tier=j%3+1;prizes[j+1]=(tier,roles[tier-1][j/3]);}
            let mut puzzle=Rng::game(floor^PUZZLE);shuffle(&mut prizes,&mut puzzle);
            let pools=[["";5],consumables(floor,1),consumables(floor,2),consumables(floor,3)];
            let mut cursor=[0usize;4];let mut aids=0u32;
            for (tier,role) in prizes{
                if (tier==1||tier==2&&role!=0)&&aids>0{
                    puzzle.bounded(aids);aids-=1;
                }else{
                    if pools[tier][cursor[tier]]==name{return true}
                    cursor[tier]+=1;
                }
                if tier==3&&matches!(role,0|2){
                    aids+=1;
                    if name==(if role==0{"PotionOfInvisibility"}else{"StoneOfBlink"}){return true}
                }
                if tier==2&&matches!(role,1|2)&&name==(if role==1{"PotionOfLiquidFlame"}else{"PotionOfPurity"}){return true}
            }
            false
        }
        MIS_T1=>name=="Dart"&&min_level==0,
        WEP_T2..=WEP_T5|MIS_T2..=MIS_T5|ARMOR|WAND|RING=>{
            let matches=|i:ItemRecord|i.name==name&&i.level>=min_level&&(!uncursed||!i.cursed);
            let mut deck=VaultDeck::new(floor,depth);
            for _ in 0..4{if matches(deck.take(0)){return true}}
            let (normal,_)=room_roles(floor);let mut encounter=Rng::game(floor^ENCOUNTER);
            for role in normal{
                let tier=if role==8{0}else if matches!(role,2|4){
                    let roll=encounter.bounded(4) as usize;
                    if role==2{encounter.bounded(4);}
                    if roll<2{1}else{roll}
                }else{continue};
                if matches(deck.take(tier)){return true}
            }
            if matches(deck.take(3))||matches(deck.take(2+encounter.bounded(2) as usize)){return true}
            (0..7).any(|j|matches(deck.take(j%3+1)))
        }
        _=>false
    }
}
pub fn vault_local(seed:u64)->Result<VaultBasePlan,String>{
    let depth=vault_depth(seed);
    Ok(VaultBasePlan{depth,items:vault_base_at(seed,depth)})
}
/// Complete initial Vault heap multiset, including the run-deck Imp rewards.
pub fn vault_base(seed:u64)->Result<VaultBasePlan,String>{
    let (depth,imp)=super::world::imp_rewards(seed)?;
    let mut items=vault_base_at(seed,depth);
    items.extend(imp);
    Ok(VaultBasePlan{depth,items})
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
    #[ignore="release-mode exhaustive branch projection audit"]
    fn branch_projection_exact_10000(){
        let conditions=[("StoneOfBlink",0),("PotionOfHealing",0),("PotionOfLiquidFlame",0),
            ("PotionOfInvisibility",0),("ScrollOfTransmutation",0),("Starflower$Seed",0),("Food",0),
            ("WandOfFireblast",2),("Shortsword",1),("RingOfHaste",2),("PlateArmor",3),
            ("Dart",0),("PotionOfExperience",1),("WornShortsword",0)];
        let mut queries=0u64;
        for seed in 0..10000{
            let plan=vault_local(seed).unwrap();let mine=mining(seed).unwrap();
            for (name,min) in conditions{
                let Some(target)=ItemId::parse(name)else{continue};
                for uncursed in [false,true]{
                    let expected=plan.items.iter().any(|i|i.name==name&&i.level>=min&&(!uncursed||!i.cursed));
                    assert_eq!(vault_local_matches(seed,target,min,uncursed,1,24),expected,"vault {seed}/{name}");
                    assert!(!vault_local_matches(seed,target,min,uncursed,1,4));
                    let expected=mine.food.iter().any(|i|i.name==name&&i.level>=min&&(!uncursed||!i.cursed));
                    assert_eq!(mining_matches(seed,target,min,1,24),expected,"mine {seed}/{name}");
                    queries+=3;
                }
            }
            // All actual classes/levels are directly queried in addition to
            // the selected positive and negative conditions above.
            if seed<1000{
                for item in plan.items{
                    if let Some(target)=ItemId::parse(item.name){
                        assert!(vault_local_matches(seed,target,item.level,!item.cursed,plan.depth,plan.depth),"actual {seed}/{item:?}");
                        queries+=1;
                    }
                }
            }
        }
        println!("BRANCH_PROJECTION seeds=10000 queries={queries} mismatched=0");
    }
    #[test]
    #[ignore="requires independent Java vault manifest"]
    fn java_vault_base_10000(){
        use std::io::BufRead;
        let input=std::fs::File::open(std::env::var("RENEWED_VAULT_VECTORS").unwrap()).unwrap();
        let mut lines=std::io::BufReader::new(input).lines();
        assert_eq!(lines.next().unwrap().unwrap(),"seed\tdepth\titems");
        let start=std::env::var("RENEWED_VAULT_START").ok().map(|s|s.parse::<u64>().unwrap()).unwrap_or(0);
        let expected=std::env::var("RENEWED_VAULT_COUNT").ok().map(|s|s.parse::<u64>().unwrap()).unwrap_or(10000);
        let mut seeds=0;
        for line in lines{
            let ln=line.unwrap();let f:Vec<_>=ln.split('\t').collect();
            let seed=f[0].parse::<u64>().unwrap();assert_eq!(seed,start+seeds,"discontinuous fixture");
            let m=vault_base(seed).unwrap();
            assert_eq!(m.depth.to_string(),f[1],"depth {seed}");
            assert_eq!(join_records(m.items),f[2],"vault full {seed}");
            seeds+=1;
        }
        assert_eq!(seeds,expected);
        println!("VAULT_FULL_PARITY start={start} seeds={seeds} mismatched=0");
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
