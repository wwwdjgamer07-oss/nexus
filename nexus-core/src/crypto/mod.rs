//! Device identity (Ed25519 + X25519) and Noise XX sessions.

use chacha20poly1305::aead::{Aead, KeyInit, Payload};
use chacha20poly1305::{XChaCha20Poly1305, XNonce};
use ed25519_dalek::{Signature as EdSignature, Signer, SigningKey, VerifyingKey};
use hkdf::Hkdf;
use sha2::{Digest, Sha256};
use snow::{Builder, HandshakeState, TransportState};
use x25519_dalek::{PublicKey, StaticSecret};
use zeroize::Zeroizing;

/// Ed25519 public key.
pub type PeerId = [u8; 32];
pub type Hash = [u8; 32];
pub type Signature = [u8; 64];

const NOISE_PATTERN: &str = "Noise_XX_25519_ChaChaPoly_BLAKE2s";
const NOISE_PROLOGUE: &[u8] = b"nexus-v1";
const NOISE_MAX: usize = 65_535;
const TAG: usize = 16;
const NONCE: usize = 24;
/// Nonce, two encrypted 32-byte secrets, tag.
const WRAPPED: usize = NONCE + 64 + TAG;
/// Ed25519 public key, signature over the X25519 key.
pub const PROOF: usize = 32 + 64;

#[derive(Debug, thiserror::Error)]
pub enum CryptoError {
    #[error("system random generator failed: {0}")]
    Rng(getrandom::Error),
    #[error("signature is not valid")]
    InvalidSignature,
    #[error("could not decrypt: wrong key or corrupted data")]
    Decrypt,
    #[error("could not encrypt")]
    Encrypt,
    #[error(transparent)]
    Noise(#[from] snow::Error),
    #[error("handshake payload is malformed")]
    MalformedHandshake,
    #[error("message is larger than {MAX_MESSAGE} bytes")]
    MessageTooLarge,
    #[error("not a valid envelope")]
    MalformedEnvelope,
    #[error("recipient key is not usable")]
    BadRecipientKey,
    #[error("handshake is not finished")]
    HandshakeIncomplete,
}

pub type Result<T> = std::result::Result<T, CryptoError>;

/// What a signature is for, so one kind can never be replayed as another.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Purpose {
    NoiseKey,
    Document,
    Beacon,
    Envelope,
}

impl Purpose {
    fn tag(self, message: &[u8]) -> Vec<u8> {
        let prefix: &[u8] = match self {
            Self::NoiseKey => b"nexus-noise-v1\0",
            Self::Document => b"nexus-doc-v1\0",
            Self::Beacon => b"nexus-beacon-v1\0",
            Self::Envelope => b"nexus-envelope-v1\0",
        };
        [prefix, message].concat()
    }
}

pub fn sha256(parts: &[&[u8]]) -> Hash {
    let mut hasher = Sha256::new();
    for part in parts {
        hasher.update(part);
    }
    hasher.finalize().into()
}

pub fn verify(signer: &PeerId, purpose: Purpose, message: &[u8], sig: &Signature) -> Result<()> {
    VerifyingKey::from_bytes(signer)
        .and_then(|key| key.verify_strict(&purpose.tag(message), &EdSignature::from_bytes(sig)))
        .map_err(|_| CryptoError::InvalidSignature)
}

/// Encrypts data for storage: random nonce, ciphertext, tag. `context` says where the value
/// lives, so a value moved to another row or column no longer decrypts.
/// XChaCha's 24-byte nonce makes random nonces safe for any number of rows.
pub fn seal(key: &[u8; 32], context: &[u8], plain: &[u8]) -> Result<Vec<u8>> {
    let mut nonce = [0; NONCE];
    getrandom::fill(&mut nonce).map_err(CryptoError::Rng)?;
    let sealed = XChaCha20Poly1305::new(&(*key).into())
        .encrypt(
            &XNonce::from(nonce),
            Payload {
                msg: plain,
                aad: context,
            },
        )
        .map_err(|_| CryptoError::Encrypt)?;
    Ok([&nonce[..], &sealed].concat())
}

/// Reverses [`seal`]. The result is wiped on drop.
pub fn unseal(key: &[u8; 32], context: &[u8], sealed: &[u8]) -> Result<Zeroizing<Vec<u8>>> {
    let (nonce, sealed) = sealed
        .split_first_chunk::<NONCE>()
        .ok_or(CryptoError::Decrypt)?;
    XChaCha20Poly1305::new(&(*key).into())
        .decrypt(
            &XNonce::from(*nonce),
            Payload {
                msg: sealed,
                aad: context,
            },
        )
        .map(Zeroizing::new)
        .map_err(|_| CryptoError::Decrypt)
}

/// Returns the identity that owns `x25519_public`, or an error if the proof does not hold.
pub fn verify_key_proof(proof: &[u8; PROOF], x25519_public: &[u8]) -> Result<PeerId> {
    let (peer, signature) = proof
        .split_first_chunk()
        .ok_or(CryptoError::InvalidSignature)?;
    let signature = signature
        .try_into()
        .map_err(|_| CryptoError::InvalidSignature)?;
    verify(peer, Purpose::NoiseKey, x25519_public, signature)?;
    Ok(*peer)
}

/// Keys of one direction between two friends on one day; see [`crate::mail`]. Wiped on drop.
pub struct MailKeys {
    pub signing: Zeroizing<[u8; 32]>,
    pub sealing: Zeroizing<[u8; 32]>,
}

/// Unwrapped device keys. Lives in memory only and is wiped on drop.
pub struct Identity {
    signing: SigningKey,
    x25519_secret: Zeroizing<[u8; 32]>,
    x25519_public: [u8; 32],
}

/// The only form of an identity that can be stored. `wrapped_secret` can only be
/// built by [`Identity::seal`] or read back from the database.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SealedIdentity {
    pub(crate) ed25519_public: PeerId,
    pub(crate) x25519_public: [u8; 32],
    pub(crate) wrapped_secret: [u8; WRAPPED],
}

impl SealedIdentity {
    pub fn peer_id(&self) -> PeerId {
        self.ed25519_public
    }

    /// Binding the public keys means swapping them in the database is detected.
    fn context(&self) -> Vec<u8> {
        [b"identity", &self.ed25519_public[..], &self.x25519_public].concat()
    }

    /// Unwraps with the key passed to [`Identity::seal`].
    pub fn open(&self, wrapping_key: &[u8; 32]) -> Result<Identity> {
        let plain = unseal(wrapping_key, &self.context(), &self.wrapped_secret)?;
        let mut seed = Zeroizing::new([0; 32]);
        let mut x25519_secret = Zeroizing::new([0; 32]);
        seed.copy_from_slice(&plain[..32]);
        x25519_secret.copy_from_slice(&plain[32..]);
        Ok(Identity {
            signing: SigningKey::from_bytes(&seed),
            x25519_secret,
            x25519_public: self.x25519_public,
        })
    }
}

impl Identity {
    pub fn generate() -> Result<Self> {
        let mut seed = Zeroizing::new([0; 32]);
        getrandom::fill(&mut *seed).map_err(CryptoError::Rng)?;
        let mut pair = Builder::new(NOISE_PATTERN.parse()?).generate_keypair()?;
        let mut x25519_secret = Zeroizing::new([0; 32]);
        x25519_secret.copy_from_slice(&pair.private);
        zeroize::Zeroize::zeroize(&mut pair.private);
        let mut x25519_public = [0; 32];
        x25519_public.copy_from_slice(&pair.public);
        Ok(Self {
            signing: SigningKey::from_bytes(&seed),
            x25519_secret,
            x25519_public,
        })
    }

    pub fn peer_id(&self) -> PeerId {
        self.signing.verifying_key().to_bytes()
    }

    pub fn x25519_public(&self) -> [u8; 32] {
        self.x25519_public
    }

    /// Public key, and a signature stating that our X25519 key belongs to it.
    pub fn key_proof(&self) -> [u8; PROOF] {
        let mut proof = [0; PROOF];
        proof[..32].copy_from_slice(&self.peer_id());
        proof[32..].copy_from_slice(&self.sign(Purpose::NoiseKey, &self.x25519_public));
        proof
    }

    pub fn sign(&self, purpose: Purpose, message: &[u8]) -> Signature {
        self.signing.sign(&purpose.tag(message)).to_bytes()
    }

    /// Encrypts the secrets for storage. `wrapping_key` must itself be protected by the
    /// platform keystore and never written to disk in the clear.
    pub fn seal(&self, wrapping_key: &[u8; 32]) -> Result<SealedIdentity> {
        let mut plain = Zeroizing::new([0; 64]);
        plain[..32].copy_from_slice(self.signing.as_bytes());
        plain[32..].copy_from_slice(&*self.x25519_secret);
        let mut sealed = SealedIdentity {
            ed25519_public: self.peer_id(),
            x25519_public: self.x25519_public,
            wrapped_secret: [0; WRAPPED],
        };
        sealed.wrapped_secret = seal(wrapping_key, &sealed.context(), &*plain)?
            .try_into()
            .map_err(|_| CryptoError::Encrypt)?;
        Ok(sealed)
    }
}

/// Larger content goes through shards, not messages.
pub const MAX_MESSAGE: usize = 64 * 1024;
/// Sender's Ed25519 key and signature, encrypted along with the message.
const SENDER: usize = 32 + 64;
const ENVELOPE_OVERHEAD: usize = 32 + NONCE + TAG + SENDER;

/// A message sealed to one recipient, for delivery while they are offline.
/// Layout: ephemeral X25519 key, nonce, ciphertext, tag. Relays learn only its size.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Envelope(Vec<u8>);

impl Envelope {
    /// Accepts an envelope received from another device. Only the size can be checked here;
    /// the recipient detects anything else.
    pub fn from_bytes(bytes: Vec<u8>) -> Result<Self> {
        if (ENVELOPE_OVERHEAD..=ENVELOPE_OVERHEAD + MAX_MESSAGE).contains(&bytes.len()) {
            Ok(Self(bytes))
        } else {
            Err(CryptoError::MalformedEnvelope)
        }
    }

    pub fn as_bytes(&self) -> &[u8] {
        &self.0
    }
}

/// HKDF-SHA256 over the shared secret, bound to both public keys.
fn envelope_key(
    secret: &StaticSecret,
    other: &[u8; 32],
    ephemeral: &[u8; 32],
    recipient: &[u8; 32],
) -> Option<Zeroizing<[u8; 32]>> {
    let shared = secret.diffie_hellman(&PublicKey::from(*other));
    // A low-order public key would make the shared secret predictable.
    if !shared.was_contributory() {
        return None;
    }
    let mut key = Zeroizing::new([0; 32]);
    Hkdf::<Sha256>::new(Some(b"nexus-envelope-v1"), shared.as_bytes())
        .expand(&[&ephemeral[..], recipient].concat(), &mut *key)
        .ok()?;
    Some(key)
}

/// What the sender signs. Naming the recipient stops them from passing the message on to
/// someone else as if it had been sent there.
fn envelope_statement(recipient: &[u8; 32], ephemeral: &[u8; 32], message: &[u8]) -> Vec<u8> {
    [&recipient[..], ephemeral, message].concat()
}

/// One-way encryption. There is no forward secrecy against theft of the recipient's key,
/// because an offline recipient cannot contribute a fresh one; use [`Session`] when both
/// are online. A replayed envelope opens again, so callers must drop known message IDs.
impl Identity {
    /// Both friends derive the same keys: one with `sending`, the other without.
    pub fn mail_keys(
        &self,
        peer: &PeerId,
        x25519: &[u8; 32],
        sending: bool,
        day: i64,
    ) -> Result<MailKeys> {
        let secret = StaticSecret::from(*self.x25519_secret);
        let shared = secret.diffie_hellman(&PublicKey::from(*x25519));
        if !shared.was_contributory() {
            return Err(CryptoError::BadRecipientKey);
        }
        let own = self.peer_id();
        let (from, to) = if sending { (&own, peer) } else { (peer, &own) };
        let kdf = Hkdf::<Sha256>::new(Some(b"nexus-mailbox-v1"), shared.as_bytes());
        let key = |use_for: &[u8]| -> Result<_> {
            let mut key = Zeroizing::new([0; 32]);
            kdf.expand(&[use_for, from, to, &day.to_be_bytes()].concat(), &mut *key)
                .map_err(|_| CryptoError::Encrypt)?;
            Ok(key)
        };
        Ok(MailKeys {
            signing: key(b"sign")?,
            sealing: key(b"seal")?,
        })
    }

    /// `recipient` is the peer's X25519 key, as verified by a handshake.
    pub fn seal_for(&self, recipient: &[u8; 32], message: &[u8]) -> Result<Envelope> {
        if message.len() > MAX_MESSAGE {
            return Err(CryptoError::MessageTooLarge);
        }
        let mut seed = Zeroizing::new([0; 32]);
        getrandom::fill(&mut *seed).map_err(CryptoError::Rng)?;
        let secret = StaticSecret::from(*seed); // wiped on drop
        let ephemeral = PublicKey::from(&secret).to_bytes();
        let key = envelope_key(&secret, recipient, &ephemeral, recipient)
            .ok_or(CryptoError::BadRecipientKey)?;
        let statement = Zeroizing::new(envelope_statement(recipient, &ephemeral, message));
        let signature = self.sign(Purpose::Envelope, &statement);
        let plain = Zeroizing::new([&self.peer_id()[..], &signature, message].concat());
        Ok(Envelope(
            [&ephemeral[..], &seal(&key, b"envelope", &plain)?].concat(),
        ))
    }

    /// Returns the verified sender and the message.
    pub fn open_envelope(&self, envelope: &Envelope) -> Result<(PeerId, Vec<u8>)> {
        let (ephemeral, sealed) = envelope
            .0
            .split_first_chunk::<32>()
            .ok_or(CryptoError::MalformedEnvelope)?;
        let secret = StaticSecret::from(*self.x25519_secret);
        let key = envelope_key(&secret, ephemeral, ephemeral, &self.x25519_public)
            .ok_or(CryptoError::Decrypt)?;
        let plain = unseal(&key, b"envelope", sealed)?;
        let (sender, rest) = plain
            .split_first_chunk()
            .ok_or(CryptoError::MalformedEnvelope)?;
        let (signature, message) = rest
            .split_first_chunk()
            .ok_or(CryptoError::MalformedEnvelope)?;
        let statement = Zeroizing::new(envelope_statement(&self.x25519_public, ephemeral, message));
        verify(sender, Purpose::Envelope, &statement, signature)?;
        Ok((*sender, message.to_vec()))
    }
}

/// Noise XX: the initiator writes, reads, writes; the responder reads, writes, reads.
/// Noise only proves the X25519 key, so each side also sends its Ed25519 identity with
/// a signature over that key. Drop the handshake after any error.
pub struct Handshake {
    state: HandshakeState,
    proof: [u8; PROOF],
    first_message: bool,
    remote: Option<PeerId>,
}

impl Handshake {
    pub fn initiator(identity: &Identity) -> Result<Self> {
        Self::new(identity, true)
    }

    pub fn responder(identity: &Identity) -> Result<Self> {
        Self::new(identity, false)
    }

    fn new(identity: &Identity, initiator: bool) -> Result<Self> {
        let builder = Builder::new(NOISE_PATTERN.parse()?)
            .prologue(NOISE_PROLOGUE)?
            .local_private_key(&*identity.x25519_secret)?;
        Ok(Self {
            state: if initiator {
                builder.build_initiator()?
            } else {
                builder.build_responder()?
            },
            proof: identity.key_proof(),
            first_message: true,
            remote: None,
        })
    }

    pub fn write(&mut self) -> Result<Vec<u8>> {
        // The first message is not encrypted, so it must not carry our identity.
        let payload: &[u8] = if self.first_message { &[] } else { &self.proof };
        let mut out = vec![0; 512];
        let len = self.state.write_message(payload, &mut out)?;
        self.first_message = false;
        out.truncate(len);
        Ok(out)
    }

    pub fn read(&mut self, message: &[u8]) -> Result<()> {
        let mut payload = [0; 512];
        // Bounded here so an oversized message is an error rather than a large read.
        if message.len() > payload.len() {
            return Err(CryptoError::MalformedHandshake);
        }
        let len = self.state.read_message(message, &mut payload)?;
        if std::mem::replace(&mut self.first_message, false) {
            return if len == 0 {
                Ok(())
            } else {
                Err(CryptoError::MalformedHandshake)
            };
        }
        let (Ok(proof), Some(static_key)) =
            (payload[..len].try_into(), self.state.get_remote_static())
        else {
            return Err(CryptoError::MalformedHandshake);
        };
        self.remote = Some(verify_key_proof(proof, static_key)?);
        Ok(())
    }

    pub fn is_finished(&self) -> bool {
        self.state.is_handshake_finished() && self.remote.is_some()
    }

    pub fn finish(self) -> Result<Session> {
        match self.remote {
            Some(remote) if self.state.is_handshake_finished() => Ok(Session {
                transport: self.state.into_transport_mode()?,
                remote,
            }),
            _ => Err(CryptoError::HandshakeIncomplete),
        }
    }
}

/// Encrypted channel to one authenticated peer. Messages must arrive in order.
pub struct Session {
    transport: TransportState,
    remote: PeerId,
}

impl Session {
    pub const MAX_PLAINTEXT: usize = NOISE_MAX - TAG;

    /// Verified identity of the other side. The caller decides whether to trust it.
    pub fn remote(&self) -> PeerId {
        self.remote
    }

    /// X25519 key of the other side, proven by the handshake. Store it in `peers`; it is the
    /// key [`Identity::seal_for`] needs once they go offline.
    pub fn remote_x25519(&self) -> Option<[u8; 32]> {
        self.transport.get_remote_static()?.try_into().ok()
    }

    pub fn encrypt(&mut self, plaintext: &[u8]) -> Result<Vec<u8>> {
        let mut out = vec![0; plaintext.len() + TAG];
        let len = self.transport.write_message(plaintext, &mut out)?;
        out.truncate(len);
        Ok(out)
    }

    pub fn decrypt(&mut self, message: &[u8]) -> Result<Vec<u8>> {
        let mut out = vec![0; message.len()];
        let len = self.transport.read_message(message, &mut out)?;
        out.truncate(len);
        Ok(out)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn connect(a: &Identity, b: &Identity) -> (Session, Session) {
        let mut i = Handshake::initiator(a).unwrap();
        let mut r = Handshake::responder(b).unwrap();
        r.read(&i.write().unwrap()).unwrap();
        i.read(&r.write().unwrap()).unwrap();
        r.read(&i.write().unwrap()).unwrap();
        assert!(i.is_finished() && r.is_finished());
        (i.finish().unwrap(), r.finish().unwrap())
    }

    #[test]
    fn signatures_bind_signer_message_and_purpose() {
        let (a, b) = (Identity::generate().unwrap(), Identity::generate().unwrap());
        let sig = a.sign(Purpose::Document, b"hi");
        assert!(verify(&a.peer_id(), Purpose::Document, b"hi", &sig).is_ok());
        assert!(verify(&a.peer_id(), Purpose::Document, b"ho", &sig).is_err());
        assert!(verify(&b.peer_id(), Purpose::Document, b"hi", &sig).is_err());
        assert!(verify(&a.peer_id(), Purpose::Beacon, b"hi", &sig).is_err());
    }

    #[test]
    fn sealed_identity_hides_secrets_and_detects_tampering() {
        let id = Identity::generate().unwrap();
        let sealed = id.seal(&[9; 32]).unwrap();
        for secret in [id.signing.as_bytes(), &*id.x25519_secret] {
            assert!(!sealed.wrapped_secret.windows(32).any(|w| w == secret));
        }
        let opened = sealed.open(&[9; 32]).unwrap();
        assert_eq!(opened.peer_id(), id.peer_id());
        assert_eq!(*opened.x25519_secret, *id.x25519_secret);

        assert!(sealed.open(&[8; 32]).is_err());
        let mut swapped = sealed.clone();
        swapped.x25519_public = [1; 32];
        assert!(swapped.open(&[9; 32]).is_err());
    }

    #[test]
    fn noise_xx_authenticates_both_peers_and_round_trips() {
        let (a, b) = (Identity::generate().unwrap(), Identity::generate().unwrap());
        let (mut sa, mut sb) = connect(&a, &b);
        assert_eq!((sa.remote(), sb.remote()), (b.peer_id(), a.peer_id()));
        assert_eq!(sa.remote_x25519(), Some(b.x25519_public));

        let sent = sa.encrypt(b"hello").unwrap();
        assert!(!sent.windows(5).any(|w| w == b"hello"));
        assert_eq!(sb.decrypt(&sent).unwrap(), b"hello");
        assert!(sb.decrypt(&sent).is_err(), "replay accepted");
        let reply = sb.encrypt(&vec![7; Session::MAX_PLAINTEXT]).unwrap();
        assert_eq!(sa.decrypt(&reply).unwrap(), vec![7; Session::MAX_PLAINTEXT]);
        assert!(sa.encrypt(&vec![0; Session::MAX_PLAINTEXT + 1]).is_err());

        let mut tampered = sa.encrypt(b"pay 1").unwrap();
        tampered[0] ^= 1;
        assert!(sb.decrypt(&tampered).is_err());
    }

    #[test]
    fn each_session_has_its_own_keys() {
        // Same long-term keys, new ephemerals: an old recording stays unreadable.
        let (a, b) = (Identity::generate().unwrap(), Identity::generate().unwrap());
        let recorded = connect(&a, &b).0.encrypt(b"old").unwrap();
        assert!(connect(&a, &b).1.decrypt(&recorded).is_err());
    }

    #[test]
    fn claiming_someone_elses_identity_fails() {
        let (a, victim, mallory) = (
            Identity::generate().unwrap(),
            Identity::generate().unwrap(),
            Identity::generate().unwrap(),
        );
        let mut i = Handshake::initiator(&a).unwrap();
        let mut r = Handshake::responder(&mallory).unwrap();
        // Mallory replays the victim's genuine proof over a different Noise key.
        r.proof = Handshake::responder(&victim).unwrap().proof;
        r.read(&i.write().unwrap()).unwrap();
        assert!(matches!(
            i.read(&r.write().unwrap()),
            Err(CryptoError::InvalidSignature)
        ));
        assert!(i.finish().is_err());
    }

    #[test]
    fn envelope_round_trips_and_names_its_sender() {
        let (a, b) = (Identity::generate().unwrap(), Identity::generate().unwrap());
        for message in [&b""[..], b"see you at the well", &[7; MAX_MESSAGE]] {
            let envelope = a.seal_for(&b.x25519_public, message).unwrap();
            let relayed = Envelope::from_bytes(envelope.as_bytes().to_vec()).unwrap();
            assert_eq!(
                b.open_envelope(&relayed).unwrap(),
                (a.peer_id(), message.to_vec())
            );
        }
        let text = b"see you at the well";
        let (one, two) = (
            a.seal_for(&b.x25519_public, text).unwrap(),
            a.seal_for(&b.x25519_public, text).unwrap(),
        );
        assert_ne!(one.0[..32], two.0[..32], "ephemeral key reused");
        assert!(!one.0.windows(text.len()).any(|w| w == text));
        assert!(
            !one.0.windows(32).any(|w| w == a.peer_id()),
            "sender visible to relays"
        );
        assert!(matches!(
            a.seal_for(&b.x25519_public, &[0; MAX_MESSAGE + 1]),
            Err(CryptoError::MessageTooLarge)
        ));
        assert!(matches!(
            a.seal_for(&[0; 32], text),
            Err(CryptoError::BadRecipientKey)
        ));
        assert!(Envelope::from_bytes(vec![0; ENVELOPE_OVERHEAD - 1]).is_err());
    }

    #[test]
    fn envelope_is_unreadable_to_anyone_but_the_recipient() {
        let (a, b, c) = (
            Identity::generate().unwrap(),
            Identity::generate().unwrap(),
            Identity::generate().unwrap(),
        );
        let envelope = a.seal_for(&b.x25519_public, b"hi").unwrap();
        for outsider in [&c, &a] {
            assert!(matches!(
                outsider.open_envelope(&envelope),
                Err(CryptoError::Decrypt)
            ));
        }
    }

    #[test]
    fn envelope_tampering_is_detected_everywhere() {
        let (a, b) = (Identity::generate().unwrap(), Identity::generate().unwrap());
        let envelope = a.seal_for(&b.x25519_public, b"hi").unwrap();
        for i in 0..envelope.0.len() {
            let mut bad = envelope.clone();
            bad.0[i] ^= 1;
            assert!(b.open_envelope(&bad).is_err(), "byte {i}");
        }
        let mut short = envelope.clone();
        short.0.pop();
        assert!(b.open_envelope(&short).is_err());
    }

    #[test]
    fn recipient_cannot_forward_a_message_as_if_sent_to_someone_else() {
        let (a, b, c) = (
            Identity::generate().unwrap(),
            Identity::generate().unwrap(),
            Identity::generate().unwrap(),
        );
        let envelope = a.seal_for(&b.x25519_public, b"I owe you 5").unwrap();
        let (ephemeral, sealed) = envelope.0.split_first_chunk::<32>().unwrap();
        let secret = StaticSecret::from(*b.x25519_secret);
        let key = envelope_key(&secret, ephemeral, ephemeral, &b.x25519_public).unwrap();
        let signed_by_a = unseal(&key, b"envelope", sealed).unwrap();

        // B re-encrypts A's signed text to C under a new ephemeral key.
        let secret = StaticSecret::from([5; 32]);
        let ephemeral = PublicKey::from(&secret).to_bytes();
        let key = envelope_key(&secret, &c.x25519_public, &ephemeral, &c.x25519_public).unwrap();
        let sealed = seal(&key, b"envelope", &signed_by_a).unwrap();
        let forged = Envelope([&ephemeral[..], &sealed].concat());
        assert!(matches!(
            c.open_envelope(&forged),
            Err(CryptoError::InvalidSignature)
        ));
    }
}
