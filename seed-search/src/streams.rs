//! Renewed experiment v2, source streams only. Does NOT implement item generation.
//! Original Renewed PRNG based on the game Java Random contract.
use crate::rng::Rng;

const ROOMS: u64 = 0x524f4f4d53454c32;
const REWARDS: u64 = 0x524f4f4d4c4f4f32;
const STEP: u64 = 0x9e3779b97f4a7c15;

pub fn room_selection_seed(floor_seed: u64) -> u64 {
    floor_seed ^ ROOMS
}

pub fn reward_seed(floor_seed: u64, ordinal: u32) -> u64 {
    floor_seed ^ REWARDS ^ STEP.wrapping_mul(u64::from(ordinal) + 1)
}

pub fn room_rng(floor_seed: u64, ordinal: u32) -> Rng {
    Rng::game(reward_seed(floor_seed, ordinal))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn java_source_stream_vectors() {
        let parse = |s: &str| u64::from_str_radix(s, 16).unwrap();
        let mut count = 0;
        for line in include_str!("renewed_stream_vectors.tsv").lines().skip(1) {
            let row: Vec<_> = line.split('\t').collect();
            assert_eq!(row.len(), 6);
            let floor = parse(row[0]);
            let ordinal = row[1].parse::<u32>().unwrap();
            assert_eq!(room_selection_seed(floor), parse(row[2]));
            assert_eq!(reward_seed(floor, ordinal), parse(row[3]));
            let mut rng = room_rng(floor, ordinal);
            assert_eq!(rng.long(), parse(row[4]));
            assert_eq!(rng.long(), parse(row[5]));
            count += 1;
        }
        assert_eq!(count, 42);
    }
}
