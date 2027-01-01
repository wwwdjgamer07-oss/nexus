# NEXUS

An offline-first, decentralized mesh messenger for Android. Phones talk directly to each other and
carry messages for one another, so it works without internet, accounts, phone numbers or servers.
Running it costs $0: there is nothing to host.

**[Download the APK](https://github.com/wwwdjgamer07-oss/nexus/releases/latest/download/app-arm64-v8a-release.apk)**
(Android 8 or newer, 64-bit ARM)

> Early version. The encryption has not been independently audited, so do not rely on it where your
> safety depends on it.

## Features
- **Messages, voice notes and files** over Bluetooth LE, Wi-Fi Aware, Wi-Fi Direct or the same Wi-Fi network.
  If a friend is out of range, other phones pass sealed messages on.
- **Voice and video calls** over a direct Wi-Fi link.
- **Add friends** by QR code, or send a request to somebody nearby.
- **Share offline:** a phone can open a hotspot where others chat in a browser and download the app.
- **Internet gateway** (off by default): let friends next to you use your internet for HTTPS.
- **Saves power:** below 15% battery, or when the phone is hot, background work pauses and messages continue.

## Privacy and security
- Messages and files are end-to-end encrypted (X25519, XChaCha20-Poly1305). Links use Noise XX, and
  identities are Ed25519 keys made on the phone.
- Your chats are encrypted on the phone, in a separate database from data carried for others.
- No access to contacts, SMS or call logs is requested.
- Phones that carry a message cannot read it, but they can see which key it is addressed to.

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

Plans are in [docs/ROADMAP.md](docs/ROADMAP.md).

## License
[AGPL-3.0](LICENSE)
