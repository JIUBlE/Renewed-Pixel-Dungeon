//! Small, honest diagnostic CLI while full item generation is under development.
use renewed_seed_search::{rng::Rng, streams, GENERATION_VERSION};

fn run() -> Result<(), String> {
    let args: Vec<_> = std::env::args().skip(1).collect();
    if args.len() == 1 && args[0] == "--version" {
        println!("renewed-seed-search {} (generation {})", env!("CARGO_PKG_VERSION"), GENERATION_VERSION);
        return Ok(());
    }
    if args.len() == 3 && args[0] == "inspect-stream" {
        let input = args[1].trim_start_matches("0x");
        let seed = u64::from_str_radix(input,16).map_err(|_| "floor seed must be hexadecimal")?;
        let ordinal: u32 = args[2].parse().map_err(|_| "room ordinal must be a nonnegative integer")?;
        let selection = streams::room_selection_seed(seed);
        let reward = streams::reward_seed(seed, ordinal);
        let mut rng = Rng::game(reward);
        println!("generation\t{}\nroom_selection_seed\t{:016x}\nreward_seed\t{:016x}\nnext_long_1\t{:016x}\nnext_long_2\t{:016x}",
            GENERATION_VERSION,selection,reward,rng.long(),rng.long());
        return Ok(());
    }
    if args.len()==3 && args[0]=="bench-prefix" {
        let count=args[1].parse::<u64>().map_err(|_| "seed count must be an integer")?;
        let workers=args[2].parse::<usize>().map_err(|_| "thread count must be an integer")?;
        if count==0 || count>5429503678976 || workers==0 || workers>256 {
            return Err("invalid seed window or worker count".into());
        }
        let start=std::time::Instant::now();
        let matches=renewed_seed_search::prefilter::count_five(0,count,workers);
        let seconds=start.elapsed().as_secs_f64();
        println!("BENCH_PREFIX count={count} threads={workers} matches={matches} seconds={seconds:.6} seeds_per_second={:.0} scope=first-floor-natural-count-only",count as f64/seconds);
        return Ok(());
    }
    if args.len()==2 && args[0]=="inspect-vault-base" {
        let seed=args[1].parse::<u64>().map_err(|_|"invalid seed")?;
        if seed>=renewed_seed_search::natural::source::world::TOTAL_SEEDS{return Err("invalid seed".into())}
        let m=renewed_seed_search::natural::source::side::vault_base(seed)?;
        println!("VAULT_BASE seed={seed} depth={} branch=1 scope=all-initial-vault-heaps",m.depth);
        for item in m.items{println!("{} +{} cursed={} quantity={}",item.name,item.level,item.cursed,item.quantity);}
        return Ok(())
    }
    if args.len()==2 && args[0]=="inspect-mine" {
        let seed=args[1].parse::<u64>().map_err(|_|"invalid seed")?;
        if seed>=renewed_seed_search::natural::source::world::TOTAL_SEEDS{return Err("invalid seed".into())}
        let m=renewed_seed_search::natural::source::side::mining(seed)?;
        println!("MINING seed={seed} depth={} branch=1 quest_type={}",m.depth,m.quest_type);
        for item in m.food{println!("{} +{} cursed={} quantity={}",item.name,item.level,item.cursed,item.quantity);}
        return Ok(())
    }
    if (args.len()==9 && args[0]=="search-range") || (args.len()==10 && args[0]=="search-scoped") {
        use renewed_seed_search::natural::{ItemId,source::world};
        let target=ItemId::parse(&args[1]).ok_or("unknown item ID")?;
        let min=args[2].parse::<u8>().map_err(|_|"level")?;
        let uncursed=match args[3].as_str(){"uncursed"=>true,"any"=>false,_=>return Err("curse condition".into())};
        let first=args[4].parse::<u32>().map_err(|_|"first floor")?;
        let last=args[5].parse::<u32>().map_err(|_|"last floor")?;
        let start=args[6].parse::<u64>().map_err(|_|"start")?;
        let count=args[7].parse::<u64>().map_err(|_|"count")?;
        let workers=args[8].parse::<usize>().map_err(|_|"threads")?;
        let begin=std::time::Instant::now();
        let scope=if args.len()==10{world::SearchScope::parse(args[9].parse::<i32>().map_err(|_|"invalid scope")?).ok_or("invalid scope")?}else{world::SearchScope::Regular};
        let (hits,examples)=world::scan_scoped(target,min,uncursed,first,last,start,count,workers,scope)?;
        let seconds=begin.elapsed().as_secs_f64();
        println!("BENCH_RANGE scope={scope:?} start={start} count={count} floors={first}-{last} threads={workers} item={} matches={hits} seconds={seconds:.6} seeds_per_second={:.0}",target.name(),count as f64/seconds);
        println!("first_matches={examples:?}");
        return Ok(())
    }
    if args.len()==6 && args[0]=="search-world" {
        let target=renewed_seed_search::natural::ItemId::parse(&args[1]).ok_or("unknown item ID")?;
        let min=args[2].parse::<u8>().map_err(|_| "invalid minimum level")?;
        let uncursed=match args[3].as_str(){"uncursed"=>true,"any"=>false,_=>return Err("use uncursed or any".into())};
        let count=args[4].parse::<u64>().map_err(|_| "invalid count")?;
        let workers=args[5].parse::<usize>().map_err(|_| "invalid threads")?;
        if count==0||count>5429503678976||workers==0||workers>256{return Err("invalid window".into())}
        let start=std::time::Instant::now();
        let (matches,examples)=renewed_seed_search::natural::source::world::scan(target,min,uncursed,count,workers)?;
        let secs=start.elapsed().as_secs_f64();
        println!("BENCH_WORLD count={count} threads={workers} item={} min_level={min} uncursed={uncursed} matches={matches} seconds={secs:.6} seeds_per_second={:.0} scope=v5-regular-floor-prepaint-base-profile",target.name(),count as f64/secs);
        println!("first_matches={examples:?}");
        return Ok(());
    }
    if args.len()==6 && args[0]=="search-first" {
        let target=renewed_seed_search::natural::ItemId::parse(&args[1]).ok_or("unknown item ID")?;
        let min=args[2].parse::<u8>().map_err(|_| "invalid minimum level")?;
        let uncursed=match args[3].as_str(){"uncursed"=>true,"any"=>false,_=>return Err("use uncursed or any".into())};
        let count=args[4].parse::<u64>().map_err(|_| "invalid count")?;
        let workers=args[5].parse::<usize>().map_err(|_| "invalid threads")?;
        if count==0||count>5429503678976||workers==0||workers>256{return Err("invalid seed window".into())}
        let start=std::time::Instant::now();
        let (matches,examples)=renewed_seed_search::natural::scan_first(target,min,uncursed,count,workers);
        let seconds=start.elapsed().as_secs_f64();
        println!("BENCH_ITEM count={count} threads={workers} item={} min_level={min} uncursed={uncursed} matches={matches} seconds={seconds:.6} seeds_per_second={:.0} scope=v5-first-floor-natural-primary",target.name(),count as f64/seconds);
        println!("first_matches={examples:?}");
        return Ok(());
    }
    Err("Usage: renewed-seed-search --version | inspect-stream <hex-floor-seed> <room-ordinal> | bench-prefix <count> <threads> | inspect-mine <seed> | inspect-vault-base <seed> | search-range <class> <min-level> <any|uncursed> <first> <last> <start> <count> <threads> | search-world <class> <min-level> <any|uncursed> <count> <threads> | search-first <class> <min-level> <any|uncursed> <count> <threads>\nWorld search covers v5 regular-floor planned sources in the base profile only.".into())
}
fn main() {
    if let Err(message) = run() {
        eprintln!("{message}");
        std::process::exit(2);
    }
}
