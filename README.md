# NEXUS

An offline-first, decentralized mesh messenger for Android. Phones talk directly to each other and
carry messages for one another, so it works without internet, accounts, phone numbers or servers.
Running it costs $0: there is nothing to host.

**[Download the APK](https://github.com/wwwdjgamer07-oss/nexus/releases/latest/download/app-arm64-v8a-release.apk)**
(Android 8 or newer, 64-bit ARM)

> Early version. The encryption has not been independently audited, so do not rely on it where your
> safety depends on it.

## Features

**Messages**
- **Mesh:** texts, photos, files and voice notes over Bluetooth LE, Wi-Fi Aware, Wi-Fi Direct or the same Wi-Fi network.
  The fastest link is chosen by itself.
- **Relay:** if a friend is out of range, other phones pass sealed messages on. PRoPHETv2 picks the phones most
  likely to meet them.
- **Worldwide relay** (off by default): texts to friends far away wait in the public BitTorrent DHT (BEP 44).
  Nexus moves from mesh to internet and back by itself, without duplicates. Both friends must turn it on. Files need the mesh.
- **Files that arrive:** each file is split 4+2 with Reed-Solomon (SHARD), so any 4 of 6 pieces rebuild it.

**Calls and Wi-Fi**
- **Stickers and GIFs, offline:** more than 2,500 OpenMoji stickers, your own from photos, and GIFs from your gallery.
- **Profiles and chat extras:** picture and a line about you, for friends only and inside the encrypted link; reactions,
  replies, a pinned message, stars, disappearing messages and a wallpaper per chat.
- **Live status and privacy:** ticks for sent, delivered and read, "typing" and "online" for friends in range; each can be
  turned off in Settings.
- **Calls without a router:** voice and video between phones near each other. A call that starts over Bluetooth
  opens its own Wi-Fi link (Android 10 or newer) and closes it afterwards.
- **Mesh Wi-Fi:** one tap opens a hotspot between friends for calls and large files. No internet needed.

**Getting people in**
- **Invite link and QR code:** one code opens Nexus, or the download page if it is missing, and opens the chat with you. Your friend accepts there before anything is shared.
- **Share offline:** a phone can open a hotspot where others chat in a browser and download the app.

**Internet and battery**
- **Internet gateway** (off by default): friends next to you can use your internet for HTTPS and the worldwide relay.
- **Battery:** in the background Wi-Fi sleeps unless it is needed, and the radios wake together
  ([design](docs/ENERGY_PROPORTIONAL_DESIGN.md)). Below 15% battery, or when the phone is hot, background work pauses
  and mesh messages continue.

## Privacy and security
- Messages and files are end-to-end encrypted (X25519, XChaCha20-Poly1305). Links use Noise XX, and
  identities are Ed25519 keys made on the phone.
- **Two databases, one wall:** your chats and contacts are in `private.db`, with their text encrypted. Data carried for others is in
  `shared.db`. They never share a connection.
- No access to contacts, SMS or call logs is requested.
- Phones that carry a message cannot read it, but they can see which key it is addressed to.
- With the worldwide relay on, computers in the BitTorrent network see your internet address, or that of the friend
  whose internet you use. They see neither the text nor who it is from or for.

## Roadmap
- **Phase 7, swarm AI:** search and questions over your own messages, on the phone; later, learning together while charging.
  Only [a specification](docs/PHASE7_SWARM_AI.md) so far.
- Everything else is in [docs/ROADMAP.md](docs/ROADMAP.md).

## Build
`nexus-core/` is the Rust core (storage, crypto, routing). `android/` is the Kotlin and Jetpack Compose
app, connected to it by UniFFI.

You need JDK 17, the Android SDK, the NDK version named in `android/app/build.gradle.kts`, Rust with the
`aarch64-linux-android`, `armv7-linux-androideabi` and `x86_64-linux-android` targets, and `cargo install cargo-ndk`.

```sh
cargo test
cd android
./gradlew testDebugUnitTest assembleDebug
```

Release builds are signed only if `android/keystore.properties` exists, with `storeFile`, `storePassword`,
`keyAlias` and `keyPassword`. Keep it and the key out of git.

## Support

NEXUS is free and has no ads. To support it, use [GitHub Sponsors](https://github.com/sponsors/wwwdjgamer07-oss), or UPI inside
the app under Settings, About, Support NEXUS.

Donations can be split between the human contributors; AI and bots get nothing. See [how shares work](CONTRIBUTING_PAYOUTS.md).

Official signed releases check where donations go and who signed the app, and offer nothing if that was changed. This protects
against simply swapping the target in a copied APK. It is no guarantee: the source is open, so a rebuilt app can leave the check
out. Download NEXUS only from this repository's releases.

## License
[AGPL-3.0](LICENSE)

All emojis designed by [OpenMoji](https://openmoji.org/) – the open-source emoji and icon project
([source](https://github.com/hfg-gmuend/openmoji)). License: [CC BY-SA 4.0](licenses/OPENMOJI-CC-BY-SA-4.0.txt).
The graphics in the app's sticker pack were resized and converted to WebP.
