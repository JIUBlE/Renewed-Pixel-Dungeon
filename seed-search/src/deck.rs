//! Renewed Pixel Dungeon v3 experimental, value-only card selection.
//! This does not implement complete item generation or any complete game search RPC.
use crate::rng::Rng;

const MAX_SLOTS: usize = 32;

/// Allocation-free hot-path deck for the game's integral card tables.
/// Keep the rolling 48-bit state: no scramble or logarithmic jump per draw.
/// The f32 target comparison deliberately matches Java (not integer modulo).
#[derive(Clone, Debug, PartialEq)]
pub struct Cards {
    weights: [u8; MAX_SLOTS],
    len: usize,
    total: u16,
    alternate: bool,
    rng: Rng,
    drawn: u32,
}

impl Cards {
    pub fn new(primary: &[f32], secondary: Option<&[f32]>, alternate: bool, seed: u64) -> Self {
        assert!(primary.len() <= MAX_SLOTS);
        assert!(secondary.map_or(true, |s| s.len()==primary.len()));
        let mut result = Self { weights: [0; MAX_SLOTS], len: primary.len(), total: 0,
            alternate, rng: Rng::game(seed), drawn: 0 };
        result.load(if alternate { secondary.expect("alternate cards") } else { primary });
        result
    }
    /// Restore a detached audit checkpoint; the hot-path generator never parses fixtures.
    pub(crate) fn from_snapshot(weights: &[f32], alternate: bool, seed: u64, drawn: u32) -> Self {
        let mut out=Self::new(weights,None,false,seed);
        out.alternate=alternate;
        out.drawn=drawn;
        out.rng.advance(drawn.checked_mul(2).expect("draw counter"));
        out
    }
    pub(crate) fn snapshot(&self) -> (bool,u32,&[u8]) {
        (self.alternate,self.drawn,&self.weights[..self.len])
    }

    fn load(&mut self, weights: &[f32]) {
        assert_eq!(weights.len(), self.len);
        self.total=0;
        for (i,&w) in weights.iter().enumerate() {
            // Explicit contract: all current Java card tables use small integers.
            // Refuse a new fractional table instead of altering its probability.
            assert!(w.is_finite() && w >= 0.0 && w <= u8::MAX as f32 && w.fract()==0.0);
            self.weights[i]=w as u8;
            self.total+=u16::from(self.weights[i]);
        }
    }

    #[inline]
    pub fn draw(&mut self, primary: &[f32], secondary: Option<&[f32]>, unique: bool) -> Option<usize> {
        assert!(self.drawn < i32::MAX as u32 && self.len == primary.len());
        let sample=self.rng.float();
        self.rng.skip_one(); // next Java draw skips one nextLong for each preceding draw
        self.drawn+=1;
        if self.total==0 {
            if unique { return None; }
            if secondary.is_some() { self.alternate=!self.alternate; }
            self.load(if self.alternate { secondary.expect("alternate cards") } else { primary });
            assert!(self.total>0,"empty renewable deck");
        }
        let target=sample*f32::from(self.total);
        let mut cumulative=0u16;
        for (i,w) in self.weights[..self.len].iter_mut().enumerate() {
            cumulative+=u16::from(*w);
            if target < f32::from(cumulative) {
                *w-=1;
                self.total-=1;
                return Some(i);
            }
        }
        unreachable!("positive integer card deck")
    }
}

/// Experimental v4 reservation mask, one machine word; no heap allocation.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct ArtifactReservations { mask: u32, len: usize }
impl ArtifactReservations {
    pub fn from_preview(initial: &Cards, end: &Cards) -> Self {
        assert_eq!(initial.len,end.len);
        let mut mask=0u32;
        for i in 0..initial.len {
            let a=initial.weights[i]; let b=end.weights[i];
            assert!(a<=1 && b<=1 && b<=a);
            if a>b { mask|=1u32<<i; }
        }
        Self { mask, len: initial.len }
    }
    pub fn contains(&self, slot: usize) -> bool {
        assert!(slot<self.len);
        self.mask & (1u32<<slot) != 0
    }
    pub fn mask_gameplay(&self, initial: &Cards) -> Cards {
        assert_eq!(self.len,initial.len);
        let mut result=initial.clone();
        for i in 0..result.len {
            if self.contains(i) {
                result.total-=u16::from(result.weights[i]);
                result.weights[i]=0;
            }
        }
        result
    }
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
    #[test]
    fn artifact_reservations_isolate_runtime() {
        let weights = [1.,1.,0.,1.,1.,0.,1.,1.,1.,1.,1.,1.,1.,1.];
        for seed in 0..10_000 {
            let initial = Cards::new(&weights,None,false,seed);
            let mut content = initial.clone();
            let mut planned = HashSet::new();
            for _ in 0..seed%13 {
                if let Some(slot) = content.draw(&weights,None,true) { planned.insert(slot); }
            }
            let mask = ArtifactReservations::from_preview(&initial,&content);
            let mut runtime = mask.mask_gameplay(&initial);
            let mut seen = HashSet::new();
            for _ in 0..weights.len()+2 {
                if let Some(slot) = runtime.draw(&weights,None,true) {
                    assert!(!mask.contains(slot) && !planned.contains(&slot) && seen.insert(slot));
                }
            }
            let mut replay = initial.clone();
            for _ in 0..seed%13 {
                if let Some(slot) = replay.draw(&weights,None,true) { assert!(mask.contains(slot)); }
            }
            assert_eq!(content,replay);
        }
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
