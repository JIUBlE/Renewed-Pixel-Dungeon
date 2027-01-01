//! Renewed Pixel Dungeon v3 experimental, value-only card selection.
//! This does not implement complete item generation or any complete game search RPC.
use crate::rng::Rng;

#[derive(Clone, Debug, PartialEq)]
pub struct Cards {
    weights: Vec<f32>,
    alternate: bool,
    seed: u64,
    drawn: u32,
}

impl Cards {
    pub fn new(primary: &[f32], secondary: Option<&[f32]>, alternate: bool, seed: u64) -> Self {
        let weights = if alternate { secondary.expect("alternate cards") } else { primary };
        assert!(weights.iter().all(|w| w.is_finite() && *w >= 0.0));
        Self { weights: weights.to_vec(), alternate, seed, drawn: 0 }
    }

    /// A renewable category resets its deck on exhaustion; an artifact deck never resets.
    pub fn draw(&mut self, primary: &[f32], secondary: Option<&[f32]>, unique: bool) -> Option<usize> {
        assert!(self.drawn < i32::MAX as u32 && self.weights.len() == primary.len());
        assert!(secondary.map_or(true, |s| s.len() == primary.len()));
        let mut rng = Rng::game(self.seed);
        rng.advance(2 * self.drawn);
        let sample = rng.float();
        let mut slot = pick(&self.weights, sample);
        if slot.is_none() && !unique {
            if secondary.is_some() {
                self.alternate = !self.alternate;
            }
            let next = if self.alternate { secondary.expect("alternate cards") } else { primary };
            self.weights.copy_from_slice(next);
            slot = Some(pick(&self.weights, sample).expect("empty renewable deck"));
        }
        if let Some(i) = slot {
            self.weights[i] -= 1.0;
        }
        self.drawn += 1;
        slot
    }
}

fn pick(weights: &[f32], sample: f32) -> Option<usize> {
    let mut total = 0.0f32;
    for &w in weights {
        total += w.max(0.0);
    }
    if total <= 0.0 {
        return None;
    }
    let target = sample * total;
    let mut cumulative = 0.0f32;
    for (i, &w) in weights.iter().enumerate() {
        cumulative += w.max(0.0);
        if target < cumulative {
            return Some(i);
        }
    }
    None
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::HashSet;
    #[test]
    fn unique_exhaustion_and_renewable_reset() {
        let a = [1.0, 0.0];
        let b = [0.0, 1.0];
        let mut unique = Cards::new(&a, None, false, 5);
        assert_eq!(unique.draw(&a, None, true), Some(0));
        assert_eq!(unique.draw(&a, None, true), None);
        let mut renewable = Cards::new(&a, Some(&b), false, 5);
        assert_eq!(renewable.draw(&a, Some(&b), false), Some(0));
        assert_eq!(renewable.draw(&a, Some(&b), false), Some(1));
        assert_eq!(renewable.draw(&a, Some(&b), false), Some(0));
    }
    fn weights(s: &str) -> Vec<f32> {
        s.split(',').map(|w| w.parse::<f32>().unwrap()).collect()
    }
    #[test]
    #[ignore = "requires the game-generated 10,000-seed fixture; CI runs explicitly"]
    fn java_live_deck_vectors() {
        let file = std::env::var("RENEWED_DECK_VECTORS").expect("generate Java live vectors first");
        let data = std::fs::read_to_string(file).expect("Java live deck vectors");
        let mut lines = data.lines();
        assert_eq!(lines.next(), Some("category\tseed\talt\tunique\tprimary\tsecondary\ttrace"));
        let mut seeds = HashSet::new();
        let mut categories = HashSet::new();
        let mut cases = 0usize;
        for line in lines {
            let fields: Vec<_> = line.split('\t').collect();
            assert_eq!(fields.len(), 7);
            let seed = u64::from_str_radix(fields[1], 16).unwrap();
            seeds.insert(seed);
            categories.insert(fields[0]);
            let a = weights(fields[4]);
            let b = if fields[5] == "-" { None } else { Some(weights(fields[5])) };
            let mut deck = Cards::new(&a, b.as_deref(), fields[2] == "1", seed);
            let trace = fields[6];
            assert_eq!(trace.len(), 96);
            for k in 0..48 {
                let token = &trace[k*2..k*2+2];
                let expected = if token == "--" { None } else { Some(usize::from_str_radix(token, 16).unwrap()) };
                assert_eq!(deck.draw(&a, b.as_deref(), fields[3] == "1"), expected,
                    "{} seed {:016x} draw {}", fields[0], seed, k);
                cases += 1;
            }
        }
        assert_eq!(seeds.len(), 10_000);
        assert!(categories.len() >= 19);
        assert!(cases > 2_000_000);
        println!("PASS: {cases} independent Rust/Java category-slot comparisons, {} deck seeds, {} categories",
            seeds.len(), categories.len());
    }
}
