use serde::{Deserialize, Serialize};

const MB: u64 = 1024 * 1024;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, uniffi::Enum)]
pub enum DeviceTier {
    Low,
    Mid,
    High,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, uniffi::Enum)]
pub enum PowerMode {
    Conservation,
    Balanced,
    HighPerf,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, uniffi::Record)]
pub struct DeviceProfile {
    pub ram_mb: u32,
    pub free_storage_mb: u64,
    pub cpu_cores: u32,
    pub has_wifi_aware: bool,
    pub has_strongbox: bool,
    pub device_tier: DeviceTier,
    pub power_mode: PowerMode,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, uniffi::Record)]
pub struct DeviceLimits {
    pub sqlite_cache_kb: u32,
    pub max_lkq_bytes: u64,
    pub max_shard_bytes: u64,
    pub max_community_bytes: u64,
    pub max_gateway_beacons: u32,
    pub allow_local_llm: bool,
    pub max_concurrent_transfers: u32,
}

impl DeviceTier {
    /// Cutoffs sit between the marketed sizes because the OS reports less RAM
    /// than is installed (a "6 GB" phone shows about 5.6 GB).
    pub fn from_ram_mb(ram_mb: u32) -> Self {
        match ram_mb {
            0..5_120 => Self::Low,
            5_120..10_240 => Self::Mid,
            _ => Self::High,
        }
    }
}

/// Below this, Conservation mode starts and a device stops relaying for others.
pub const LOW_BATTERY_PCT: u8 = 15;

impl PowerMode {
    /// HighPerf is a user choice, never derived.
    pub fn from_readings(battery_pct: u8, throttled: bool) -> Self {
        if battery_pct < LOW_BATTERY_PCT || throttled {
            Self::Conservation
        } else {
            Self::Balanced
        }
    }
}

impl DeviceProfile {
    pub fn new(
        ram_mb: u32,
        free_storage_mb: u64,
        cpu_cores: u32,
        has_wifi_aware: bool,
        has_strongbox: bool,
        power_mode: PowerMode,
    ) -> Self {
        Self {
            ram_mb,
            free_storage_mb,
            cpu_cores,
            has_wifi_aware,
            has_strongbox,
            device_tier: DeviceTier::from_ram_mb(ram_mb),
            power_mode,
        }
    }

    pub fn intelligence_paused(&self) -> bool {
        self.power_mode == PowerMode::Conservation
    }

    pub fn limits(&self) -> DeviceLimits {
        let (cache_kb, lkq_mb, shard_mb, community_mb, beacons, llm, transfers) =
            match self.device_tier {
                DeviceTier::Low => (2_048, 50, 100, 50, 64, false, 2),
                DeviceTier::Mid => (8_192, 250, 1_024, 250, 256, true, 4),
                DeviceTier::High => (32_768, 1_024, 5_120, 1_024, 1_024, true, 8),
            };
        // No store may claim more than a quarter of the free space.
        let quarter_free = self.free_storage_mb / 4;
        let mut limits = DeviceLimits {
            sqlite_cache_kb: cache_kb,
            max_lkq_bytes: quarter_free.min(lkq_mb) * MB,
            max_shard_bytes: quarter_free.min(shard_mb) * MB,
            max_community_bytes: quarter_free.min(community_mb) * MB,
            max_gateway_beacons: beacons,
            allow_local_llm: llm,
            max_concurrent_transfers: transfers.min(self.cpu_cores.max(1)),
        };
        if self.power_mode == PowerMode::Conservation {
            limits.sqlite_cache_kb /= 2;
            limits.max_lkq_bytes /= 2;
            limits.max_shard_bytes /= 2;
            limits.max_community_bytes /= 2;
            limits.max_gateway_beacons /= 2;
            limits.allow_local_llm = false;
            limits.max_concurrent_transfers = 1;
        }
        limits
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn tier_uses_reported_not_marketed_ram() {
        for (ram, tier) in [
            (3_700, DeviceTier::Low),
            (5_600, DeviceTier::Mid),
            (7_400, DeviceTier::Mid),
            (11_200, DeviceTier::High),
        ] {
            assert_eq!(DeviceTier::from_ram_mb(ram), tier, "{ram} MB");
        }
    }

    #[test]
    fn caps_follow_tier_and_shrink_with_free_storage() {
        let caps = |ram, free| {
            let l = DeviceProfile::new(ram, free, 8, false, false, PowerMode::Balanced).limits();
            (l.max_lkq_bytes / MB, l.max_shard_bytes / MB)
        };
        assert_eq!(caps(4_000, 100_000), (50, 100));
        assert_eq!(caps(8_000, 100_000), (250, 1_024));
        assert_eq!(caps(12_000, 100_000), (1_024, 5_120));
        assert_eq!(caps(12_000, 400), (100, 100));
    }

    #[test]
    fn conservation_starts_on_low_battery_or_heat() {
        assert_eq!(PowerMode::from_readings(15, false), PowerMode::Balanced);
        assert_eq!(PowerMode::from_readings(14, false), PowerMode::Conservation);
        assert_eq!(PowerMode::from_readings(90, true), PowerMode::Conservation);
    }
}
