//! Integer-only port of Renewed's Java Random.java and SnapshotRandom.java.
//! MX3 scramble by Jon Maiga (CC0), as documented in the game Java source.
const MULTIPLIER: u64 = 0x5deece66d;
const ADDEND: u64 = 11;
const MASK: u64 = (1u64 << 48) - 1;
const MX3: u64 = 0xbea225f9eb34556d;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Rng { state: u64 }

impl Rng {
    /// Exactly matches com.watabou.utils.Random.pushGenerator(long).
    pub fn game(mut seed: u64) -> Self {
        seed = (seed ^ (seed >> 32)).wrapping_mul(MX3);
        seed = (seed ^ (seed >> 29)).wrapping_mul(MX3);
        seed = (seed ^ (seed >> 32)).wrapping_mul(MX3);
        Self { state: ((seed ^ (seed >> 29)) ^ MULTIPLIER) & MASK }
    }

    fn bits(&mut self, n: u32) -> u32 {
        self.state = self.state.wrapping_mul(MULTIPLIER).wrapping_add(ADDEND) & MASK;
        (self.state >> (48 - n)) as u32
    }

    pub fn float(&mut self) -> f32 {
        self.bits(24) as f32 / 16_777_216.0
    }

    /// Advance by one LCG transition. A seeded Generator card draw consumes
    /// one float; the following logical draw skips exactly one additional step.
    #[inline]
    pub fn skip_one(&mut self) { self.bits(1); }

    pub fn long(&mut self) -> u64 {
        let high = (self.bits(32) as u64) << 32;
        let low = self.bits(32) as i32 as i64 as u64;
        high.wrapping_add(low)
    }

    /// Java nextInt(bound), including rejection for non-power-of-two bounds.
    pub fn bounded(&mut self, bound: u32) -> u32 {
        assert!(bound > 0 && bound <= i32::MAX as u32);
        if bound.is_power_of_two() {
            return ((u64::from(bound) * u64::from(self.bits(31))) >> 31) as u32;
        }
        loop {
            let sample = self.bits(31);
            let remainder = sample % bound;
            if sample - remainder <= i32::MAX as u32 - (bound - 1) {
                return remainder;
            }
        }
    }

    /// Skip nextInt(bound) when its value is unused, retaining rejection
    /// exactly. limit = floor(2^31 / bound) * bound - 1.
    #[inline]
    pub(crate) fn discard_bounded_limit(&mut self,limit:u32){
        while self.bits(31)>limit{}
    }

    /// Exponentiation by squaring of the affine LCG transition.
    pub fn advance(&mut self, mut count: u32) {
        let mut multiplier = MULTIPLIER;
        let mut addend = ADDEND;
        while count != 0 {
            if count & 1 == 1 {
                self.state = self.state.wrapping_mul(multiplier).wrapping_add(addend) & MASK;
            }
            addend = addend.wrapping_mul(multiplier.wrapping_add(1)) & MASK;
            multiplier = multiplier.wrapping_mul(multiplier) & MASK;
            count >>= 1;
        }
    }
}
