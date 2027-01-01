//! Renewed-exclusive engine; experimental generation 3, no external seed-search runtime or data.
//! Full item manifests are not supported until the remaining content rules are implemented.
pub mod rng;
pub mod streams;
pub mod deck;

/// The Java and Rust generation contract, not the game's application release version.
pub const GENERATION_VERSION: u32 = 3;
pub mod prefilter;
pub mod catalog;
pub mod natural;
pub const NATURAL_EXPERIMENT_VERSION: u32 = 5;

mod bridge;
