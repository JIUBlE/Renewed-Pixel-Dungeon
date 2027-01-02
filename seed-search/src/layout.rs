//! v5 run-level supply and room-selection state machine. No Java runtime, map,
//! room instances, fixtures or external data at runtime.
use super::*;
#[repr(u8)]
#[derive(Clone,Copy,Debug,PartialEq,Eq)]
pub(super) enum RoomKind{Empty,AmbitiousImpRoom,AquariumRoom,ArmoryRoom,BlacksmithRoom,BurnedRoom,CaveEntranceRoom,CaveExitRoom,CaveRoom,CavesFissureEntranceRoom,CavesFissureExitRoom,CavesFissureRoom,CellBlockEntranceRoom,CellBlockExitRoom,CellBlockRoom,ChasmBridgeEntranceRoom,ChasmBridgeExitRoom,ChasmBridgeRoom,ChasmEntranceRoom,ChasmExitRoom,ChasmRoom,CircleBasinEntranceRoom,CircleBasinExitRoom,CircleBasinRoom,CirclePitRoom,CircleWallEntranceRoom,CircleWallExitRoom,CircleWallRoom,CryptRoom,CrystalChoiceRoom,CrystalPathRoom,CrystalVaultRoom,DemonSpawnerRoom,FissureRoom,GardenRoom,GrassyGraveRoom,HallwayEntranceRoom,HallwayExitRoom,HallwayRoom,LaboratoryRoom,LibraryHallEntranceRoom,LibraryHallExitRoom,LibraryHallRoom,LibraryRingEntranceRoom,LibraryRingExitRoom,LibraryRingRoom,LibraryRoom,MagicWellRoom,MagicalFireRoom,MassGraveRoom,MinefieldRoom,PillarsEntranceRoom,PillarsExitRoom,PillarsRoom,PitRoom,PlantsRoom,PlatformRoom,PoolRoom,RegionDecoBridgeEntranceRoom,RegionDecoBridgeExitRoom,RegionDecoBridgeRoom,RegionDecoLineEntranceRoom,RegionDecoLineExitRoom,RegionDecoLineRoom,RegionDecoPatchEntranceRoom,RegionDecoPatchExitRoom,RegionDecoPatchRoom,RingEntranceRoom,RingExitRoom,RingRoom,RitualEntranceRoom,RitualExitRoom,RitualRoom,RitualSiteRoom,RotGardenRoom,RuinsEntranceRoom,RuinsExitRoom,RuinsRoom,RunestoneRoom,SacrificeRoom,SecretArtilleryRoom,SecretChestChasmRoom,SecretGardenRoom,SecretHoardRoom,SecretHoneypotRoom,SecretLaboratoryRoom,SecretLarderRoom,SecretLibraryRoom,SecretMazeRoom,SecretRunestoneRoom,SecretSummoningRoom,SecretWellRoom,SegmentedLibraryRoom,SegmentedRoom,SentryRoom,SewerPipeRoom,ShopRoom,SkullsRoom,StatueRoom,StatuesEntranceRoom,StatuesExitRoom,StatuesRoom,StorageRoom,StripedRoom,StudyRoom,SuspiciousChestRoom,ToxicGasRoom,TrapsRoom,TreasuryRoom,WaterBridgeEntranceRoom,WaterBridgeExitRoom,WaterBridgeRoom,WeakFloorRoom}
use RoomKind::*;
impl RoomKind{
    // Only explicitly known no-op or non-drop sources. Keep auxiliary items
    // separate, and let any new room pass through the full rule dispatcher.
    pub(super) fn no_query_effects(self)->bool{
        matches!(self,AmbitiousImpRoom|AquariumRoom|BurnedRoom|CaveEntranceRoom|CaveExitRoom|CaveRoom|CavesFissureEntranceRoom|CavesFissureExitRoom|CavesFissureRoom|CellBlockEntranceRoom|CellBlockExitRoom|CellBlockRoom|ChasmBridgeEntranceRoom|ChasmBridgeExitRoom|ChasmBridgeRoom|ChasmEntranceRoom|ChasmExitRoom|ChasmRoom|CircleBasinEntranceRoom|CircleBasinExitRoom|CircleBasinRoom|CirclePitRoom|CircleWallEntranceRoom|CircleWallExitRoom|CircleWallRoom|DemonSpawnerRoom|FissureRoom|GardenRoom|HallwayEntranceRoom|HallwayExitRoom|HallwayRoom|LibraryHallEntranceRoom|LibraryHallExitRoom|LibraryHallRoom|LibraryRingEntranceRoom|LibraryRingExitRoom|LibraryRingRoom|MagicWellRoom|MinefieldRoom|PillarsEntranceRoom|PillarsExitRoom|PillarsRoom|PlantsRoom|PlatformRoom|RegionDecoBridgeEntranceRoom|RegionDecoBridgeExitRoom|RegionDecoBridgeRoom|RegionDecoLineEntranceRoom|RegionDecoLineExitRoom|RegionDecoLineRoom|RegionDecoPatchEntranceRoom|RegionDecoPatchExitRoom|RegionDecoPatchRoom|RingEntranceRoom|RingExitRoom|RingRoom|RitualEntranceRoom|RitualExitRoom|RitualSiteRoom|RotGardenRoom|RuinsEntranceRoom|RuinsExitRoom|RuinsRoom|SecretGardenRoom|SecretWellRoom|SegmentedLibraryRoom|SegmentedRoom|SewerPipeRoom|SkullsRoom|StatuesEntranceRoom|StatuesExitRoom|StatuesRoom|StripedRoom|WaterBridgeEntranceRoom|WaterBridgeExitRoom|WaterBridgeRoom|WeakFloorRoom)
    }
    pub(super) fn name(self)->&'static str{
        const NAMES:[&str;113]=["","AmbitiousImpRoom","AquariumRoom","ArmoryRoom","BlacksmithRoom","BurnedRoom","CaveEntranceRoom","CaveExitRoom","CaveRoom","CavesFissureEntranceRoom","CavesFissureExitRoom","CavesFissureRoom","CellBlockEntranceRoom","CellBlockExitRoom","CellBlockRoom","ChasmBridgeEntranceRoom","ChasmBridgeExitRoom","ChasmBridgeRoom","ChasmEntranceRoom","ChasmExitRoom","ChasmRoom","CircleBasinEntranceRoom","CircleBasinExitRoom","CircleBasinRoom","CirclePitRoom","CircleWallEntranceRoom","CircleWallExitRoom","CircleWallRoom","CryptRoom","CrystalChoiceRoom","CrystalPathRoom","CrystalVaultRoom","DemonSpawnerRoom","FissureRoom","GardenRoom","GrassyGraveRoom","HallwayEntranceRoom","HallwayExitRoom","HallwayRoom","LaboratoryRoom","LibraryHallEntranceRoom","LibraryHallExitRoom","LibraryHallRoom","LibraryRingEntranceRoom","LibraryRingExitRoom","LibraryRingRoom","LibraryRoom","MagicWellRoom","MagicalFireRoom","MassGraveRoom","MinefieldRoom","PillarsEntranceRoom","PillarsExitRoom","PillarsRoom","PitRoom","PlantsRoom","PlatformRoom","PoolRoom","RegionDecoBridgeEntranceRoom","RegionDecoBridgeExitRoom","RegionDecoBridgeRoom","RegionDecoLineEntranceRoom","RegionDecoLineExitRoom","RegionDecoLineRoom","RegionDecoPatchEntranceRoom","RegionDecoPatchExitRoom","RegionDecoPatchRoom","RingEntranceRoom","RingExitRoom","RingRoom","RitualEntranceRoom","RitualExitRoom","RitualRoom","RitualSiteRoom","RotGardenRoom","RuinsEntranceRoom","RuinsExitRoom","RuinsRoom","RunestoneRoom","SacrificeRoom","SecretArtilleryRoom","SecretChestChasmRoom","SecretGardenRoom","SecretHoardRoom","SecretHoneypotRoom","SecretLaboratoryRoom","SecretLarderRoom","SecretLibraryRoom","SecretMazeRoom","SecretRunestoneRoom","SecretSummoningRoom","SecretWellRoom","SegmentedLibraryRoom","SegmentedRoom","SentryRoom","SewerPipeRoom","ShopRoom","SkullsRoom","StatueRoom","StatuesEntranceRoom","StatuesExitRoom","StatuesRoom","StorageRoom","StripedRoom","StudyRoom","SuspiciousChestRoom","ToxicGasRoom","TrapsRoom","TreasuryRoom","WaterBridgeEntranceRoom","WaterBridgeExitRoom","WaterBridgeRoom","WeakFloorRoom"];
        NAMES[self as usize]
    }
}
const ROOM_SELECTION:u64=0x524f4f4d53454c32;
const EQUIP:[RoomKind;9]=[WeakFloorRoom,CryptRoom,PoolRoom,ArmoryRoom,SentryRoom,StatueRoom,CrystalVaultRoom,CrystalChoiceRoom,SacrificeRoom];
const CONSUMABLE:[RoomKind;10]=[RunestoneRoom,GardenRoom,LibraryRoom,StorageRoom,TreasuryRoom,MagicWellRoom,ToxicGasRoom,MagicalFireRoom,TrapsRoom,CrystalPathRoom];
const CRYSTAL:[RoomKind;4]=[PitRoom,CrystalVaultRoom,CrystalChoiceRoom,CrystalPathRoom];
const POTION_ROOMS:[RoomKind;6]=[PoolRoom,SentryRoom,StorageRoom,ToxicGasRoom,MagicalFireRoom,TrapsRoom];
const SECRET:[RoomKind;12]=[SecretGardenRoom,SecretLaboratoryRoom,SecretLibraryRoom,SecretLarderRoom,SecretWellRoom,SecretRunestoneRoom,SecretArtilleryRoom,SecretChestChasmRoom,SecretHoneypotRoom,SecretHoardRoom,SecretMazeRoom,SecretSummoningRoom];
const STD:[RoomKind;35]=[
    SewerPipeRoom,RingRoom,WaterBridgeRoom,RegionDecoPatchRoom,CircleBasinRoom,
    RegionDecoLineRoom,SegmentedRoom,PillarsRoom,ChasmBridgeRoom,CellBlockRoom,
    CaveRoom,RegionDecoBridgeRoom,CavesFissureRoom,CirclePitRoom,CircleWallRoom,
    HallwayRoom,LibraryHallRoom,LibraryRingRoom,StatuesRoom,SegmentedLibraryRoom,
    RuinsRoom,RegionDecoPatchRoom,ChasmRoom,SkullsRoom,RitualRoom,
    PlantsRoom,AquariumRoom,PlatformRoom,BurnedRoom,FissureRoom,GrassyGraveRoom,StripedRoom,StudyRoom,SuspiciousChestRoom,MinefieldRoom
];
const SIZE:[[f32;3];35]=[
    [3.,2.,1.],[9.,3.,1.],[1.,0.,0.],[1.,0.,0.],[0.,3.,1.],
    [1.,0.,0.],[9.,3.,1.],[9.,3.,1.],[1.,0.,0.],[0.,3.,1.],
    [4.,2.,1.],[2.,1.,0.],[9.,3.,1.],[4.,2.,1.],[0.,3.,1.],
    [1.,0.,0.],[2.,1.,0.],[4.,2.,1.],[9.,3.,1.],[0.,3.,1.],
    [4.,2.,1.],[1.,0.,0.],[4.,2.,1.],[0.,3.,1.],[6.,3.,1.],
    [3.,1.,0.],[3.,1.,0.],[6.,3.,1.],[4.,1.,0.],[6.,3.,1.],[1.,0.,0.],[2.,1.,0.],[2.,1.,0.],[1.,0.,0.],[4.,1.,0.]
];
const ENTRY:[RoomKind;20]=[
    WaterBridgeEntranceRoom,RegionDecoPatchEntranceRoom,RingEntranceRoom,CircleBasinEntranceRoom,
    RegionDecoLineEntranceRoom,ChasmBridgeEntranceRoom,PillarsEntranceRoom,CellBlockEntranceRoom,
    CaveEntranceRoom,RegionDecoBridgeEntranceRoom,CavesFissureEntranceRoom,CircleWallEntranceRoom,
    HallwayEntranceRoom,StatuesEntranceRoom,LibraryHallEntranceRoom,LibraryRingEntranceRoom,
    RegionDecoPatchEntranceRoom,RuinsEntranceRoom,ChasmEntranceRoom,RitualEntranceRoom
];
const EXIT:[RoomKind;20]=[
    WaterBridgeExitRoom,RegionDecoPatchExitRoom,RingExitRoom,CircleBasinExitRoom,
    RegionDecoLineExitRoom,ChasmBridgeExitRoom,PillarsExitRoom,CellBlockExitRoom,
    CaveExitRoom,RegionDecoBridgeExitRoom,CavesFissureExitRoom,CircleWallExitRoom,
    HallwayExitRoom,StatuesExitRoom,LibraryHallExitRoom,LibraryRingExitRoom,
    RegionDecoPatchExitRoom,RuinsExitRoom,ChasmExitRoom,RitualExitRoom
];
fn shuffle<T>(a:&mut[T],rng:&mut Rng){for i in (1..a.len()).rev(){a.swap(i,rng.bounded(i as u32+1) as usize);}}
fn idx(rng:&mut Rng)->usize{weighted(&[6.,3.,1.],rng)}
#[derive(Clone,Copy,Debug,PartialEq,Eq)]
pub enum Feeling{None,Chasm,Water,Grass,Dark,Large,Traps,Secrets}
impl Feeling{pub fn name(self)->&'static str{match self{Self::None=>"NONE",Self::Chasm=>"CHASM",Self::Water=>"WATER",Self::Grass=>"GRASS",Self::Dark=>"DARK",Self::Large=>"LARGE",Self::Traps=>"TRAPS",Self::Secrets=>"SECRETS"}}}

#[derive(Clone,Copy,Debug,PartialEq,Eq)]
pub enum Supply { Food(Item), Strength, Upgrade, Stylus, Enchantment, Intuition, Catalyst, Torch }
impl Supply{
    pub fn fields(self)->ItemRecord{match self{Self::Food(item)=>super::fields(item),Self::Strength=>fixed("PotionOfStrength",1),Self::Upgrade=>fixed("ScrollOfUpgrade",1),Self::Stylus=>fixed("Stylus",1),Self::Enchantment=>fixed("StoneOfEnchantment",1),Self::Intuition=>fixed("StoneOfIntuition",1),Self::Catalyst=>fixed("TrinketCatalyst",1),Self::Torch=>fixed("Torch",1)}}
    pub fn name(self)->&'static str{match self{Self::Food(item)=>item.name(),Self::Strength=>"PotionOfStrength",Self::Upgrade=>"ScrollOfUpgrade",Self::Stylus=>"Stylus",Self::Enchantment=>"StoneOfEnchantment",Self::Intuition=>"StoneOfIntuition",Self::Catalyst=>"TrinketCatalyst",Self::Torch=>"Torch"}}
}
/// Bounded inline room order: 2 transition + up to 14 standard + 1 shop
/// + up to 5 special + 5 secret + 1 quest/region room < 32.
pub(super) struct RoomList{entries:[RoomKind;32],len:usize}
impl RoomList{
    fn new()->Self{Self{entries:[Empty;32],len:0}}
    fn push(&mut self,item:RoomKind){assert!(self.len<self.entries.len());self.entries[self.len]=item;self.len+=1;}
    fn extend(&mut self,items:&[RoomKind]){for &i in items{self.push(i);}}
    fn prepend(&mut self,item:RoomKind){assert!(self.len<self.entries.len());self.entries.copy_within(0..self.len,1);self.entries[0]=item;self.len+=1;}
    fn retain(&mut self,mut keep:impl FnMut(RoomKind)->bool){
        let mut n=0;for i in 0..self.len{let room=self.entries[i];if keep(room){self.entries[n]=room;n+=1;}}self.len=n;
    }
    pub(super) fn as_slice(&self)->&[RoomKind]{&self.entries[..self.len]}
    pub(super) fn iter(&self)->impl Iterator<Item=&'static str>+'_ {self.as_slice().iter().copied().map(RoomKind::name)}
}
pub struct LayoutRun{
    seed:u64,special:[RoomKind;19],secret:[RoomKind;12],secret_counts:[u32;5],
    pit:u32,lab:u32,pos:u32,sou:u32,stylus:u32,ench:bool,intuition:bool,catalyst:bool,
    wandmaker:bool,smith:bool,smith_quest:Option<(u32,u32)>,imp:bool,imp_depth:Option<u32>,next_depth:u32,
    pending_quest:Option<(&'static str,Rng)>,
}
impl LayoutRun{
    pub fn new(seed:u64)->Self{
        // Dungeon.init offsets by one, then consumes label/color/gem permutations.
        let mut rng=Rng::game(seed.wrapping_add(1));
        // Same rejection limits as Java nextInt(n), but the permutation
        // values are unused here. No division/remainder on the hot path.
        const LIMITS:[u32;12]={
            let mut a=[0;12];let mut n=1u32;
            while n<=12{a[(n-1) as usize]=((1u64<<31)/n as u64*n as u64-1) as u32;n+=1;}a
        };
        for _ in 0..3{for &limit in LIMITS.iter().rev(){rng.discard_bounded_limit(limit);}}
        let mut equip=EQUIP;let mut consum=CONSUMABLE;shuffle(&mut equip,&mut rng);shuffle(&mut consum,&mut rng);
        let mut special=[Empty;19];special[0]=consum[0];
        for i in 0..equip.len(){special[2*i+1]=equip[i];special[2*i+2]=consum[i+1];}
        let mut secret_counts=[0;5];
        for (i,&v) in [2.0_f32,2.25,2.5,2.75,3.0].iter().enumerate(){secret_counts[i]=v as u32+u32::from(rng.float()<v.fract());}
        let mut secret=SECRET;shuffle(&mut secret,&mut rng);
        Self{seed,special,secret,secret_counts,pit:0,lab:0,pos:0,sou:0,stylus:0,ench:false,intuition:false,catalyst:false,wandmaker:false,smith:false,smith_quest:None,imp:false,imp_depth:None,next_depth:1,pending_quest:None}
    }
    /// Assign guaranteed loot and floor feeling using the original floor stream.
    /// A food draw consumes its own category deck and no floor RNG.
    pub fn supplies(&mut self,state:&mut RunState,depth:u32)->(Feeling,Vec<Supply>){
        self.supplies_at(floor_seed(self.seed,depth,0),state,depth)
    }
    pub(super) fn supplies_at(&mut self,floor:u64,state:&mut RunState,depth:u32)->(Feeling,Vec<Supply>){
        let mut items=Vec::with_capacity(10);
        let feeling=self.supplies_into(floor,state,depth,&mut items);(feeling,items)
    }
    pub(super) fn supplies_into(&mut self,floor:u64,state:&mut RunState,depth:u32,items:&mut Vec<Supply>)->Feeling{
        self.supply_state::<true>(floor,Some(state),depth,items)
    }
    pub(super) fn feeling_at(&mut self,floor:u64,depth:u32)->Feeling{
        self.supply_state::<false>(floor,None,depth,&mut Vec::new())
    }
    fn supply_state<const COLLECT:bool>(&mut self,floor:u64,mut state:Option<&mut RunState>,depth:u32,items:&mut Vec<Supply>)->Feeling{
        let region=depth/5;let f=depth%5;assert!(f!=0&&depth<=24&&depth==self.next_depth);
        let mut rng=Rng::game(floor);items.clear();
        if region==4{if COLLECT{items.push(Supply::Torch);}if COLLECT{items.push(Supply::Torch);}}
        if COLLECT{items.push(Supply::Food(state.as_deref_mut().unwrap().category(FOOD,&mut rng,depth)));}
        let left=2+(region*2)-self.pos;
        if left>0{
            let mut target=2-f/2;
            if f%2==1&&rng.bounded(2)==0{target-=1;}
            if target<left{self.pos+=1;if COLLECT{items.push(Supply::Strength);}}
        }
        let left=3+region*3-self.sou;
        if left>0&&rng.bounded(5-f)<left{self.sou+=1;if COLLECT{items.push(Supply::Upgrade);}}
        let left=1+region-self.stylus;
        if left>0&&rng.bounded(5-f)<left{self.stylus+=1;if COLLECT{items.push(Supply::Stylus);}}
        if !self.ench&&region>0{
            let mut visits=depth-5;if visits>4{visits-=1;}
            if visits>=9||rng.bounded(9-visits)==0{self.ench=true;if COLLECT{items.push(Supply::Enchantment);}}
        }
        if depth<5&&!self.intuition&&(depth>=4||rng.bounded(4-depth)==0){self.intuition=true;if COLLECT{items.push(Supply::Intuition);}}
        if depth<5&&!self.catalyst&&(depth>=4||rng.bounded(4-depth)==0){self.catalyst=true;if COLLECT{items.push(Supply::Catalyst);}}
        let feeling=if depth==1{Feeling::None}else{match rng.bounded(14){
            0=>Feeling::Chasm,1=>Feeling::Water,2=>Feeling::Grass,3=>Feeling::Dark,
            4=>{if COLLECT{items.push(Supply::Food(state.as_deref_mut().unwrap().category(FOOD,&mut rng,depth)));}Feeling::Large},
            5=>Feeling::Traps,6=>Feeling::Secrets,_=>Feeling::None,
        }};
        feeling
    }
    /// Full original room-type order, including entrance/exit and quest rooms.
    pub fn rooms(&mut self,depth:u32,feeling:Feeling)->Vec<&'static str>{
        self.rooms_at(floor_seed(self.seed,depth,0),depth,feeling).iter().collect()
    }
    pub(super) fn rooms_at(&mut self,floor_seed_value:u64,depth:u32,feeling:Feeling)->RoomList{
        self.pending_quest=None;
        assert_eq!(depth,self.next_depth);self.next_depth=if depth%5==4{depth+2}else{depth+1};
        let region=(depth/5) as usize;let f=depth%5;let mut rng=Rng::game(floor_seed_value^ROOM_SELECTION);
        let mut out=RoomList::new();
        let e=weighted(if depth<=2{&[4.,3.,0.,0.]}else{&[4.,3.,2.,1.]},&mut rng);out.push(ENTRY[region*4+e]);rng.float();
        let e=weighted(if depth==1{&[4.,3.,0.,0.]}else{&[4.,3.,2.,1.]},&mut rng);out.push(EXIT[region*4+e]);rng.float();
        let large=feeling==Feeling::Large;
        let mut standards=if large{[6,6,7,8,9][region]}else{match region{0=>4+weighted(&[1.,3.,1.],&mut rng),1=>5+weighted(&[1.,1.],&mut rng),2=>6+weighted(&[2.,1.],&mut rng),3=>6+weighted(&[1.,3.,1.],&mut rng),_=>8+weighted(&[2.,1.],&mut rng)}};
        if large{standards=(standards*3+1)/2;}
        while standards>0{
            // The 5 regional weights total 40; the common weights total 5
            // on floor one and 10 otherwise. Exactly one f32 RNG draw.
            let roll=rng.float()*if depth==1{45.0}else{50.0};
            let i=if roll>=40. {
                let k=(roll-40.) as usize;
                25+if depth==1{[0,2,4,6,7][k]}else{k}
            }else{
                let k=if region==0||region==2{
                    if roll<16.{0}else if roll<24.{1}else if roll<32.{2}else if roll<36.{3}else{4}
                }else if roll<10.{0}else if roll<20.{1}else if roll<30.{2}else if roll<35.{3}else{4};
                region*5+k
            };
            rng.float(); // constructor's category sample
            let mut sizes=SIZE[i];for k in standards.min(3)..3{sizes[k]=0.;}
            if sizes.iter().sum::<f32>()==0.{continue}
            let size=1+weighted(&sizes,&mut rng);standards-=size;out.push(STD[i]);
        }
        if matches!(depth,6|11|16){out.push(ShopRoom);}
        let mut specials=if large{if region==0{2}else{3}}else{match region{0=>1+weighted(&[1.,4.],&mut rng),1=>1+weighted(&[1.,3.,1.],&mut rng),2=>2+weighted(&[4.,1.],&mut rng),3=>2+weighted(&[2.,1.],&mut rng),_=>2+weighted(&[1.,1.],&mut rng)}};
        if large{specials+=1;}
        let mut floor=RoomList::new();floor.extend(&self.special);
        if (region as u32+1)>self.lab&&(f==4||(f==3&&rng.bounded(2)==0)){self.lab+=1;floor.prepend(LaboratoryRoom);}
        let mut i=0;
        while i<specials{
            let room=if depth==self.pit{self.pit=0;specials+=1;PitRoom}
                else if floor.as_slice().first()==Some(&LaboratoryRoom){LaboratoryRoom}
                else{
                    if f==4{floor.retain(|r|r!=WeakFloorRoom);}
                    let n=idx(&mut rng).min(floor.len-1);let x=floor.entries[n];if x==WeakFloorRoom{self.pit=depth+1;}x
                };
            let crystal=CRYSTAL.contains(&room);let potion=POTION_ROOMS.contains(&room);
            floor.retain(|r|r!=room&&!(crystal&&CRYSTAL.contains(&r))&&!(potion&&POTION_ROOMS.contains(&r)));
            if let Some(pos)=self.special.iter().position(|&s|s==room){self.special[pos..].rotate_left(1);}
            out.push(room);i+=1;
        }
        let mut secrets=0;
        if depth!=1{
            let chance=self.secret_counts[region] as f32/(5-f) as f32;
            secrets=chance as u32+u32::from(rng.float()<chance.fract());
            self.secret_counts[region]-=secrets;
        }
        if feeling==Feeling::Secrets{secrets+=1;}
        for _ in 0..secrets{let i=idx(&mut rng).min(self.secret.len()-1);let r=self.secret[i];self.secret[i..].rotate_left(1);out.push(r);}
        if region==1&&!self.wandmaker&&depth>6&&rng.bounded(10-depth)==0{
            self.wandmaker=true;out.push([MassGraveRoom,RitualSiteRoom,RotGardenRoom][rng.bounded(3) as usize]);
            self.pending_quest=Some(("Wandmaker",Rng::game(floor_seed_value^QUEST)));
        }
        if region==2&&!self.smith&&depth==super::side::mining_depth(self.seed){
            self.smith=true;out.push(BlacksmithRoom);
            rng.float(); // BlacksmithRoom extends StandardRoom; constructor size draw
            self.smith_quest=Some((depth,super::side::mining_type(self.seed))); // independent quest type
            self.pending_quest=Some(("Blacksmith",rng));
        }
        if region==3&&!self.imp&&depth==super::side::vault_depth(self.seed){
            self.imp=true;self.imp_depth=Some(depth);out.push(AmbitiousImpRoom); // SpecialRoom, no size draw
            self.pending_quest=Some(("Imp",rng));
        }
        if region==4{out.push(DemonSpawnerRoom);}
        out
    }
    pub(super) fn imp_depth(&self)->Option<u32>{self.imp_depth}
    pub(super) fn smith_quest(&self)->Option<(u32,u32)>{self.smith_quest}
    pub fn take_regional_quest(&mut self)->Option<(&'static str,Rng)>{self.pending_quest.take()}
}
#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    #[ignore="requires Java all-region room and supply oracle"]
    fn java_all_region_layout(){
        use std::io::BufRead;
        let file=std::fs::File::open(std::env::var("RENEWED_LAYOUT_VECTORS").unwrap()).unwrap();
        let mut data=std::io::BufReader::new(file).lines();
        assert_eq!(data.next().unwrap().unwrap(),"seed\tdepth\tfeeling\tsupplies\trooms");
        let mut state=RunState::new(0);let mut run=LayoutRun::new(0);
        let mut prev=None;let mut floors=0;let mut seed_count=0;let mut errors=[0;3];
        for row in data{
            let row=row.unwrap();let f:Vec<_>=row.split('\t').collect();assert_eq!(f.len(),5);
            let seed=f[0].parse::<u64>().unwrap();let depth=f[1].parse::<u32>().unwrap();
            if prev!=Some(seed){state=RunState::new(seed);run=LayoutRun::new(seed);prev=Some(seed);seed_count+=1;}
            let (feeling,supplies)=run.supplies(&mut state,depth);
            let actual=join_records(supplies.iter().map(|&s|if matches!(s,Supply::Food(_)){fixed("Food",1)}else{s.fields()}));
            let rooms=run.rooms(depth,feeling).join(",");
            for (k,got,want) in [(0,feeling.name(),f[2]),(1,actual.as_str(),f[3]),(2,rooms.as_str(),f[4])]{
                if got!=want{if errors[k]<8{eprintln!("MISMATCH {k} seed={seed} depth={depth} rust={got} java={want}");}errors[k]+=1;}
            }
            floors+=1;
        }
        println!("LAYOUT: seeds={seed_count}, floors={floors}, feeling/supplies/room-order mismatch={errors:?}");
        assert_eq!(seed_count,10000);assert_eq!(floors,200000);assert_eq!(errors,[0;3]);
    }
}
