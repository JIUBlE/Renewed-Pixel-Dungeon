// Generated from Generator.java by tools/generate-catalog.py; do not edit.
#![allow(dead_code)]
#[derive(Clone, Copy)]
pub struct Table { pub names: &'static [&'static str], pub primary: &'static [f32], pub secondary: Option<&'static [f32]> }
pub const N: usize = 23;
pub const TRINKET: usize = 0;
pub const WEAPON: usize = 1;
pub const WEP_T1: usize = 2;
pub const WEP_T2: usize = 3;
pub const WEP_T3: usize = 4;
pub const WEP_T4: usize = 5;
pub const WEP_T5: usize = 6;
pub const ARMOR: usize = 7;
pub const MISSILE: usize = 8;
pub const MIS_T1: usize = 9;
pub const MIS_T2: usize = 10;
pub const MIS_T3: usize = 11;
pub const MIS_T4: usize = 12;
pub const MIS_T5: usize = 13;
pub const WAND: usize = 14;
pub const RING: usize = 15;
pub const ARTIFACT: usize = 16;
pub const FOOD: usize = 17;
pub const POTION: usize = 18;
pub const SEED: usize = 19;
pub const SCROLL: usize = 20;
pub const STONE: usize = 21;
pub const GOLD: usize = 22;
pub const CATEGORY_NAMES: [&str; N] = ["TRINKET", "WEAPON", "WEP_T1", "WEP_T2", "WEP_T3", "WEP_T4", "WEP_T5", "ARMOR", "MISSILE", "MIS_T1", "MIS_T2", "MIS_T3", "MIS_T4", "MIS_T5", "WAND", "RING", "ARTIFACT", "FOOD", "POTION", "SEED", "SCROLL", "STONE", "GOLD"];
pub const GENERAL_FIRST: [u8; N] = [0, 2, 0, 0, 0, 0, 0, 2, 1, 0, 0, 0, 0, 0, 1, 1, 0, 0, 8, 1, 8, 1, 10];
pub const GENERAL_SECOND: [u8; N] = [0, 2, 0, 0, 0, 0, 0, 1, 2, 0, 0, 0, 0, 0, 1, 0, 1, 0, 8, 1, 8, 1, 10];
pub const TABLES: [Table; N] = [
    Table { names: &["RatSkull", "ParchmentScrap", "PetrifiedSeed", "ExoticCrystals", "MossyClump", "DimensionalSundial", "ThirteenLeafClover", "TrapMechanism", "MimicTooth", "WondrousResin", "EyeOfNewt", "SaltCube", "VialOfBlood", "ShardOfOblivion", "ChaoticCenser", "FerretTuft", "CrackedSpyglass"], primary: &[1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0], secondary: None },
    Table { names: &[], primary: &[], secondary: None },
    Table { names: &["WornShortsword", "MagesStaff", "Dagger", "Gloves", "Rapier", "Cudgel"], primary: &[2.0, 0.0, 2.0, 2.0, 2.0, 2.0], secondary: None },
    Table { names: &["Shortsword", "HandAxe", "Spear", "Quarterstaff", "Dirk", "Sickle", "Pickaxe"], primary: &[2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 0.0], secondary: None },
    Table { names: &["Sword", "Mace", "Scimitar", "RoundShield", "Sai", "Whip"], primary: &[2.0, 2.0, 2.0, 2.0, 2.0, 2.0], secondary: None },
    Table { names: &["Longsword", "BattleAxe", "Flail", "RunicBlade", "AssassinsBlade", "Crossbow", "Katana"], primary: &[2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0], secondary: None },
    Table { names: &["Greatsword", "WarHammer", "Glaive", "Greataxe", "Greatshield", "Gauntlet", "WarScythe"], primary: &[2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0], secondary: None },
    Table { names: &["ClothArmor", "LeatherArmor", "MailArmor", "ScaleArmor", "PlateArmor", "WarriorArmor", "MageArmor", "RogueArmor", "HuntressArmor", "DuelistArmor", "ClericArmor"], primary: &[], secondary: None },
    Table { names: &[], primary: &[], secondary: None },
    Table { names: &["ThrowingStone", "ThrowingKnife", "ThrowingSpike", "Dart"], primary: &[3.0, 3.0, 3.0, 0.0], secondary: None },
    Table { names: &["FishingSpear", "ThrowingClub", "Shuriken"], primary: &[3.0, 3.0, 3.0], secondary: None },
    Table { names: &["ThrowingSpear", "Kunai", "Bolas"], primary: &[3.0, 3.0, 3.0], secondary: None },
    Table { names: &["Javelin", "Tomahawk", "HeavyBoomerang"], primary: &[3.0, 3.0, 3.0], secondary: None },
    Table { names: &["Trident", "ThrowingHammer", "ForceCube"], primary: &[3.0, 3.0, 3.0], secondary: None },
    Table { names: &["WandOfMagicMissile", "WandOfLightning", "WandOfDisintegration", "WandOfFireblast", "WandOfCorrosion", "WandOfBlastWave", "WandOfLivingEarth", "WandOfFrost", "WandOfPrismaticLight", "WandOfWarding", "WandOfTransfusion", "WandOfCorruption", "WandOfRegrowth"], primary: &[3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0], secondary: None },
    Table { names: &["RingOfAccuracy", "RingOfArcana", "RingOfElements", "RingOfEnergy", "RingOfEvasion", "RingOfForce", "RingOfFuror", "RingOfHaste", "RingOfMight", "RingOfSharpshooting", "RingOfTenacity", "RingOfWealth"], primary: &[3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0, 3.0], secondary: None },
    Table { names: &["AlchemistsToolkit", "ChaliceOfBlood", "CloakOfShadows", "DriedRose", "EtherealChains", "HolyTome", "HornOfPlenty", "MasterThievesArmband", "SandalsOfNature", "SkeletonKey", "TalismanOfForesight", "TimekeepersHourglass", "UnstableSpellbook", "ChronoflowPocketWatch"], primary: &[1.0, 1.0, 0.0, 1.0, 1.0, 0.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0], secondary: None },
    Table { names: &["Food", "Pasty", "MysteryMeat"], primary: &[4.0, 1.0, 0.0], secondary: None },
    Table { names: &["PotionOfStrength", "PotionOfHealing", "PotionOfMindVision", "PotionOfFrost", "PotionOfLiquidFlame", "PotionOfToxicGas", "PotionOfHaste", "PotionOfInvisibility", "PotionOfLevitation", "PotionOfParalyticGas", "PotionOfPurity", "PotionOfExperience"], primary: &[0.0, 3.0, 2.0, 1.0, 2.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0], secondary: Some(&[0.0, 3.0, 2.0, 2.0, 1.0, 2.0, 1.0, 1.0, 1.0, 1.0, 1.0, 0.0]) },
    Table { names: &["Rotberry$Seed", "Sungrass$Seed", "Fadeleaf$Seed", "Icecap$Seed", "Firebloom$Seed", "Sorrowmoss$Seed", "Swiftthistle$Seed", "Blindweed$Seed", "Stormvine$Seed", "Earthroot$Seed", "Mageroyal$Seed", "Starflower$Seed"], primary: &[0.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 1.0], secondary: None },
    Table { names: &["ScrollOfUpgrade", "ScrollOfIdentify", "ScrollOfRemoveCurse", "ScrollOfMirrorImage", "ScrollOfRecharging", "ScrollOfTeleportation", "ScrollOfLullaby", "ScrollOfMagicMapping", "ScrollOfRage", "ScrollOfRetribution", "ScrollOfTerror", "ScrollOfTransmutation"], primary: &[0.0, 3.0, 2.0, 1.0, 2.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0], secondary: Some(&[0.0, 3.0, 2.0, 2.0, 1.0, 2.0, 1.0, 1.0, 1.0, 1.0, 1.0, 0.0]) },
    Table { names: &["StoneOfEnchantment", "StoneOfIntuition", "StoneOfDetectMagic", "StoneOfFlock", "StoneOfShock", "StoneOfBlink", "StoneOfDeepSleep", "StoneOfClairvoyance", "StoneOfAggression", "StoneOfBlast", "StoneOfFear", "StoneOfAugmentation"], primary: &[0.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 0.0], secondary: None },
    Table { names: &["Gold"], primary: &[], secondary: None },
];
pub const WEAPON_COMMON: &[&str] = &["Blazing", "Chilling", "Kinetic", "Shocking", "Venomous"];
pub const WEAPON_UNCOMMON: &[&str] = &["Blocking", "Blooming", "Eldritch", "Elastic", "Lucky", "Projecting", "Unstable", "Vorpal"];
pub const WEAPON_RARE: &[&str] = &["Corrupting", "Crystal", "Grim", "Vampiric"];
pub const WEAPON_CURSES: &[&str] = &["Annoying", "Displacing", "Dazzling", "Explosive", "Friendly", "Polarized", "Pressurized", "Sacrificial", "Wayward", "Wondrous"];
pub const ARMOR_COMMON: &[&str] = &["Obfuscation", "Swiftness", "Viscosity", "Potential"];
pub const ARMOR_UNCOMMON: &[&str] = &["Brimstone", "Stone", "Entanglement", "Repulsion", "Camouflage", "Flow"];
pub const ARMOR_RARE: &[&str] = &["Affection", "AntiMagic", "Thorns"];
pub const ARMOR_CURSES: &[&str] = &["AntiEntropy", "Corrosion", "Displacement", "Metabolism", "Multiplicity", "Stench", "Overgrowth", "Bulk"];
