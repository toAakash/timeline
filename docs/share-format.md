# Timeline share file

A **share file** (`.tlshare`) carries some cards of one timeline to chosen people, and nobody else can open it (F150). It is the same whether it travels as a file or to a nearby phone. For exports and backups see the [bundle format](bundle-format.md).

## Profile codes

A QR code, or the same text in a message, connects two people (F142):

```
TIMELINE1:<ID>:<public key>:<kind>:<name>
```

- **ID**: 16 hexadecimal characters. They are the first 16 of the SHA-256 hash of the timeline's name, the time it was made in milliseconds and the phone's model, joined by line breaks (F140). The ID is worked out once and then kept.
- **Public key**: a P-256 key, X.509 encoded, in URL-safe Base64 without padding.
- **Kind**: as in the bundle format.
- **Name**: URL-encoded UTF-8.

The ID says who someone is but doesn't prove it. The key does. Each timeline has its own key pair. The private key stays on the phone, sealed with a key from the Android Keystore, and is in no backup.

## Layout

Numbers are big-endian.

| Bytes | Content |
| --- | --- |
| 8 | `TLSHARE1` in ASCII |
| 7 | Nonce prefix |
| 2 | Number of recipients, 1 to 200 |
| for each recipient | |
| 8 | Key id: the first 8 bytes of the SHA-256 hash of the recipient's encoded public key |
| 2 | Size of the one-time public key |
| that many | One-time public key, X.509 encoded |
| 48 | The content key, wrapped |
| then | The pieces |
| size below | Signature |
| 2 | Size of the signature |

**Content key.** 32 random bytes, new for every file. For each recipient it is wrapped with AES-256-GCM and an all-zero nonce, under a key that is used once: HKDF with HMAC-SHA256 over the ECDH secret of a one-time key pair and the recipient's key. The salt is `TLSHARE1`, and the info is the one-time public key followed by the recipient's public key.

**Pieces.** The content is sealed in pieces, exactly as in a protected backup (see Password protection in the bundle format), with the content key. The additional authenticated data is everything before the pieces.

**Signature.** ECDSA with SHA-256 over everything before it, made with the sender's private key. A reader takes the public key from `from.key` in the content, and must refuse the file if the signature doesn't fit. If it knows another key for `from.id`, it must not take anything in until the user has scanned the sender's code again.

## Content

A zip like a bundle's, with `images/` and `audio/`, whose `timeline.json` is:

```json
{
  "format": "timeline-share",
  "version": 1,
  "from": { "id": "0F6243AD87D3588A", "name": "Asha", "kind": "Person", "key": "MFkw…" },
  "createdAt": 1767082000000,
  "omitted": ["places"],
  "people": [ { "uid": "…", "name": "Priya", "emoji": null, "kind": "Person", "profileId": "…" } ],
  "cards": [ /* BundleCard… */ ]
}
```

- `omitted` lists what the sender left out: `photos`, `voiceNotes`, `notes`, `places`. The receiver keeps what a card already has of these.
- `people` are those tagged on the cards. A reader matches them by `profileId`, and by name if they have none.
- `cards` are `BundleCard`s without reminders, favourite marks and `createdAt`. Private cards are never in a share file. Photos and voice notes are named by a hash of their content, so the same photo is recognised.

## Telling changes apart

A card keeps its `uid` on every phone. For each person and card the app remembers a hash of the card as it was here and as it was in the file. An incoming card is then new, an update (only the sender changed it), a conflict (both changed it), or the same. Importance and colour are personal and don't count. `sides` are merged: for each `profileId` the newest `updatedAt` wins, and nobody else's file can change the user's own side.
