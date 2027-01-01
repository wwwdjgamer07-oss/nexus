pub mod crypto;
pub mod db;
pub mod device;
pub mod ffi;
pub mod mail;
pub mod routing;
pub mod shard;

uniffi::setup_scaffolding!();
