# Phase 7: swarm AI

Specification only. Nothing in this document is built.

**Goal.** Search and questions over your own messages and community documents, answered on the phone. Later,
phones that are charging improve a shared model together without anybody's messages leaving their phone.

Already in the code: both embedding tables, the quarantine with signature checks (`review_quarantine`), the
`intel_doc` and `embedding_sync` queue kinds, `DeviceLimits.allow_local_llm`, and Conservation mode, which
pauses the Intelligence Plane.

## 1. The wall between the two databases

| | `private.db` | `shared.db` |
|---|---|---|
| Source | Your messages | Signed community documents that passed quarantine |
| Vectors | `private_embeddings`, sealed | `shared_embeddings`, readable |
| Index | `sqlite-vec` table **in memory only** | `sqlite-vec` table on disk |
| May be sent | Never | Yes |

Rules:
1. `sqlite-vec` cannot search sealed vectors, and a plain index on disk would undo the sealing, as text can be partly
   guessed from its vector. So private vectors are unsealed into an in-memory table on the first search and wiped when the
   app goes to the background. 50,000 messages at 384 dimensions stored as `int8` need about 20 MB.
2. No `ATTACH`, and no query over both. Each database is searched on its own connection; the two result lists are
   merged in Rust memory by rank.
3. Every result carries its origin, and the answer shows it. Today's `Repo` choice in the Ask screen stays.
4. An answer that used private text is private: it is never stored in `shared.db` or offered as a document.
5. Text from `shared.db` is untrusted. It goes into the prompt as quoted data, and the model has no tools, no network and no
   way to send. A hostile document can make an answer wrong, but cannot make the phone do anything.

`sqlite-vec` is linked into `nexus-core`, not loaded at run time. It is before version 1.0, so pin it. Use its exact search;
the approximate indexes are still alpha.

## 2. Models

The APK stays near 10 MB. It has no model in it, only the engine, and if `llama.cpp` adds more than 3 MB,
the engine becomes a separate download too.

| Tier | Search | Answers |
|---|---|---|
| Low | Word search; embeddings only while charging | None |
| Mid | Embedding model, 384 dimensions | 1 to 1.5B, 4 bits, about 1 GB |
| High | Same | Up to 3B, 4 bits, about 2 GB |

Candidates, to be checked again when 7A starts:
- Embeddings: multilingual-e5-small, MIT, 384 dimensions, about 126 MB with 8 bits.
- Answers: Qwen2.5-1.5B-Instruct, Apache 2.0, 986 MB as Q4_K_M. Its 3B sister is under a research license, so it is
  **not** usable here; the High tier needs another 3B model with an open license.

Getting a model:
- Only when the user taps Download, which shows the size first. Wi-Fi only unless they allow mobile data.
- From a friend's phone over the mesh as well: a model is public, so `SHARD` may carry it. That needs files over 16 MB,
  which the app does not allow today.
- A list signed with the release key names each model, its size, SHA-256 and license. A file is used only after its
  hash matches. GGUF parsers have had memory bugs, so a file from anywhere else is refused.
- One tap deletes it. It counts against a quarter of free storage, like the other stores.

## 3. When it may work

| Work | Charging | Battery | Heat | Else |
|---|---|---|---|---|
| Embed a new message | No | 15% or more | Normal | Queue |
| Embed the old history | Yes | 15% or more | Normal | `WorkManager` |
| Answer a question | No, the user is waiting | 15% or more | Normal | Say why not |
| LoRA training | Yes | 80% or more | Below `THERMAL_STATUS_LIGHT` | Save and stop |
| Exchange of updates | Yes | 15% or more | Normal | Later |

- Background work uses `WorkManager` with `setRequiresCharging`, `setRequiresDeviceIdle` and `setRequiresStorageNotLow`.
- Heat is checked between batches through `PowerManager`, as `WorkManager` does not know it. Training saves its state at least once
  a minute and stops within 10 seconds.
- The User Plane always goes first. During a call nothing of this runs.
- `allow_local_llm` is the only switch the code asks. It is false on Low and in Conservation mode.

## 4. Learning together

**Phones train small LoRA adapters, never the model itself.** FedAvg means: many phones train the same adapter on
their own data for a few steps, and the average of the changes becomes the next version.

Off by default, separate from search and answers, with its own explanation.

What is trained on: documents in `shared.db` and the user's own ratings of answers about them. **Never messages.** Updates can
leak training text, so private text stays out until a review shows a safe way.

One round:
1. A coordinator, which is any phone a group has chosen, publishes a signed plan: base model hash, adapter version,
   steps, clipping limit, end time.
2. Phones that are willing, charging and cool train, then clip the change and add noise (differential privacy).
3. Each signs its update and sends it as an `intel_doc` in the Intelligence Plane. It lands in the receiver's quarantine.
4. The Data Coordinator checks and combines (below).
5. The new adapter is tested on fixed questions. Worse than the last one means it is dropped. Otherwise it is signed and offered;
   every phone can go back to the one before.

Size: rank 8 on a 1.5B model gives roughly 5 to 20 MB, or a quarter of that with 4 bits. That is too much for
Bluetooth, so updates wait for Wi-Fi.

### Attacks

The Data Coordinator rejects an update if any of these fails:
1. Signature and friend or group membership, one update for each key and round.
2. Base model, adapter version and shape match the plan; all numbers are finite.
3. Its length (L2 norm) is within the clipping limit.
4. It is not an outlier: compared by cosine and distance with the other updates.

What is left is combined with a **trimmed mean** or Multi-Krum, not a plain average. Both need an honest majority:
Multi-Krum with *f* bad phones needs at least 2*f* + 3 updates. So a round with fewer than 5 is not used.

### Proof of a real phone

Keys are cheap, so one person could pose as fifty phones. Android Keystore attestation, in StrongBox if there is one, makes
that expensive: the phone signs its Nexus key with a hardware-backed key whose certificates lead to Google's root.
The chain can be checked offline; the list of revoked keys needs internet now and then.

Limits, to be told plainly:
- It shows a real, unmodified phone and app, not honest data.
- The certificates can make a phone recognisable. Use a fresh key for each group, and never send them with messages.
- Phones without it, and custom systems, can still chat, search and ask. They only cannot contribute updates.
- It must never decide who may use the mesh.

## 5. Milestones

Each ships on its own, and the next starts only when the one before holds.

**7A, local search.** Embedding download, queue and both indexes; search in Chats and Community.
Done when: top 5 contains the right message in 80% of 100 test questions in English and Hindi; a search takes under 200 ms over 50,000
messages on a Mid phone; a test proves no unsealed private vector is on disk and that no query sees both databases.

**7B, answers on the phone.** `llama.cpp` behind the existing Ask screen, with sources, Stop, and "I don't know" when nothing fits.
Done when: first word within 5 s and 5 words a second on a Mid phone; the model is out of memory 30 s after use; hostile
documents from a test set trigger nothing; the APK stays within 3 MB of today's size.

**7C, learning while charging.** Plans, training, quarantine, robust average, test, rollback.
Done when: in a simulation of 20 phones with 4 hostile ones, the result is no worse than without them; a phone at 79%, warm or
unplugged never trains; an update can be traced to no text in a memorisation test.

## 6. Risks and open questions

- **Training on phones is the weak point.** LoRA training on phone GPUs exists in a fork of `llama.cpp` (QVAC Fabric); I found no
  evidence that it is in the main project, and none of QLoRA (training on a 4-bit model) on Android. 7C starts with a
  two-week trial, and is dropped if a Mid phone cannot do a useful round in one night.
- Does it help at all? If 7B answers well with good search alone, 7C is not worth its risk.
- Who chooses the coordinator of a group, and what happens when that phone is gone?
- How much memory does Android really leave a 1 GB model on a 6 GB phone with a call coming in?

## Sources

- sqlite-vec: https://github.com/asg017/sqlite-vec/releases
- Qwen2.5-1.5B sizes: https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF
- License of Qwen2.5-3B: https://huggingface.co/Qwen/Qwen2.5-3B-Instruct/discussions/1
- multilingual-e5-small: https://huggingface.co/TwinSunsLLC/multilingual-e5-small-gguf
- LoRA on phone GPUs: https://huggingface.co/blog/qvac/fabric-llm-finetune
- MobileFineTuner: https://arxiv.org/html/2512.08211v2
