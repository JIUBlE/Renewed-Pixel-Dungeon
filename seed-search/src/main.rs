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
    Err("Usage: renewed-seed-search --version | inspect-stream <hex-floor-seed> <room-ordinal> | bench-prefix <count> <threads>\nFull item search is not enabled.".into())
}
fn main() {
    if let Err(message) = run() {
        eprintln!("{message}");
        std::process::exit(2);
    }
}
