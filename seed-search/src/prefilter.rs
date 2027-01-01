//! Allocation-free exact source-level rejection filter. This is NOT a complete
//! item search. The first-floor natural count is a real game property, independent
//! of room selection and geometry. Additional predicates must each be proven.
use crate::rng::Rng;
const NATURAL_DOMAIN: u64 = 0x4e41545552414c31;

#[inline]
pub fn floor_seed(run_seed: u64, depth: u32, branch: u32) -> u64 {
    let mut rng=Rng::game(run_seed);
    rng.advance(2*(depth+30*branch));
    rng.long()
}

#[inline]
pub fn first_floor_natural_count(run_seed: u64) -> u8 {
    // Floor 1 never has LARGE feeling. NaturalLootPlan draws [6,3,1].
    let mut rng=Rng::game(floor_seed(run_seed,1,0)^NATURAL_DOMAIN);
    let sample=rng.float()*10.0;
    if sample<6.0 { 3 } else if sample<9.0 { 4 } else { 5 }
}

/// Parallel contiguous scan with no seed allocation, map, item object, JNI or
/// per-seed UI callback. This counts only the exact first-floor predicate.
pub fn count_five(start: u64, count: u64, workers: usize) -> u64 {
    assert!(workers>0 && workers<=256 && count>0 && start<=u64::MAX-count);
    let workers=workers.min(count.min(256) as usize);
    std::thread::scope(|scope| {
        let mut tasks=Vec::with_capacity(workers);
        for id in 0..workers {
            let from=start+count/workers as u64*id as u64+(count%workers as u64).min(id as u64);
            let to=start+count/workers as u64*(id+1) as u64+(count%workers as u64).min((id+1) as u64);
            tasks.push(scope.spawn(move || {
                let mut matches=0u64;
                for seed in from..to {
                    matches+=(first_floor_natural_count(seed)==5) as u64;
                }
                matches
            }));
        }
        tasks.into_iter().map(|task| task.join().expect("seed scanner")).sum()
    })
}

#[cfg(test)]
mod tests {
    #[test]
    fn partitions_match_serial() {
        let expected=(11..10014).filter(|&s| super::first_floor_natural_count(s)==5).count() as u64;
        for workers in [1,2,3,8] { assert_eq!(super::count_five(11,10003,workers),expected); }
    }
    #[test]
    #[ignore = "CI regenerates the real Java count fixtures"]
    fn java_live_first_floor_vectors() {
        let file=std::env::var("RENEWED_FIRST_FLOOR_VECTORS").unwrap();
        let data=std::fs::read_to_string(file).unwrap();
        let mut lines=data.lines();
        assert_eq!(lines.next(),Some("seed\tfloor_seed\tdraws"));
        let mut count=0;
        for line in lines {
            let mut f=line.split('\t');
            let seed=f.next().unwrap().parse::<u64>().unwrap();
            let floor=u64::from_str_radix(f.next().unwrap(),16).unwrap();
            let draws=f.next().unwrap().parse::<u8>().unwrap();
            assert_eq!(super::floor_seed(seed,1,0),floor);
            assert_eq!(super::first_floor_natural_count(seed),draws);
            count+=1;
        }
        assert_eq!(count,10000);
        println!("PASS: {count} first-floor source-filter seeds");
    }
}
