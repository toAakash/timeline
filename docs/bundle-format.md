# Timeline bundle format

A **bundle** is how Timeline exports and imports data (F22–F27, F104). The format is published here so
that other tools can read and write it (D5).

Since version 3 a bundle is a **zip file**:

| Entry | Content |
| --- | --- |
| `timeline.json` | The UTF-8 JSON document described below. It comes first. |
| `images/<name>` | Photos of cards and journal entries, and uploaded backgrounds. |
| `audio/<name>` | Voice notes, AAC in `.m4a` files. |

The JSON names the photos and voice notes it uses. A name may only have letters, digits, `-` and `_`, then a dot and an extension of up to 5 letters or digits. A file that is missing from the zip is left off its card. Versions 1 and 2 were the JSON document alone, without a zip, and still import.

Without a password, anyone holding a bundle can read everything in it (N7). See Password protection.

Version 1.0.4 of the app adds optional fields to format version 3: profiles, relationships, private cards and sides. Older versions of the app ignore them. An export of a single timeline leaves out its private cards (F148). To send cards to one person there is another format, the [share file](share-format.md).

## Top level

```json
{
  "format": "timeline-bundle",
  "version": 3,
  "exportedAt": 1764547200000,
  "timelines": [ /* BundleTimeline… */ ],
  "people": [ /* BundlePerson… */ ],
  "journal": [ /* BundleJournalEntry… */ ],
  "savedFilters": [ /* BundleFilter… */ ],
  "backgroundPhotos": [ /* BundleBackgroundPhoto… */ ]
}
```

| Field | Type | Notes |
| --- | --- | --- |
| `format` | string | Always `"timeline-bundle"`. A reader must reject anything else. |
| `version` | integer | Schema version, currently `3`. Version 1 has no backgrounds, homes or card weather, and still imports. A reader should reject a bundle whose `version` is greater than the one it understands. |
| `exportedAt` | integer | When the bundle was written, in Unix epoch milliseconds. Informational. |
| `timelines` | array | The exported timelines, in order. |
| `people` | array | Since version 3. People on the exported cards, or everyone when all timelines are exported. |
| `journal` | array | Since version 3. Only filled when all timelines are exported (F105). |
| `savedFilters` | array | Since version 3. Only filled when all timelines are exported. |
| `backgroundPhotos` | array | Since version 3. The uploaded backgrounds in use, with their colours. |

## `BundleTimeline`

```json
{
  "id": "india",
  "name": "India",
  "startEpochDay": -8175,
  "position": 0,
  "cards": [ /* BundleCard… */ ],
  "backgroundMode": "ByDates",
  "background": "preset:photo3",
  "backgroundRanges": [
    { "startEpochDay": 18173, "endEpochDay": 19429, "background": "preset:photo1" }
  ],
  "homes": [
    { "country": "IN", "startEpochDay": 9617 }
  ]
}
```

| Field | Type | Notes |
| --- | --- | --- |
| `id` | string | Stable timeline id. On import, a clash with an existing timeline is resolved by the user (replace, or keep both with a fresh id). |
| `name` | string | Display name. |
| `startEpochDay` | integer | The timeline's origin date as an epoch day (days since 1970-01-01, may be negative). |
| `position` | integer | Sort order in the side panel. |
| `cards` | array | The timeline's cards. |
| `backgroundMode` | string | Since version 2. `OnePhoto` or `ByDates`. Unknown values read back as `OnePhoto`. |
| `background` | string | Since version 2. The photo for the whole timeline, or for all other dates in `ByDates` mode. See Backgrounds. |
| `backgroundRanges` | array | Since version 2. Photos for ranges of dates, with both end days included. Where ranges overlap, the later entry wins. A range that ends before it starts is skipped. |
| `homes` | array | Since version 2. Where the user lived: an ISO 3166 two-letter `country` and the day it started. A home lasts until the next one starts. |
| `kind` | string | Optional, `Person` when missing. What the timeline is about: `Person`, `Family`, `Company`, `Team`, `Pet`, `Place`, `Trip` or `Other`. Unknown values read back as `Person`. |
| `profileId` | string | Optional. The timeline's ID, 16 hexadecimal characters (F140). A timeline that is on the phone already keeps the ID it has there. One without an ID gets a new one. |
| `about`, `photo` | string or null | Optional. The text and the picture of the profile. The photo is a name under `images/`. |
| `relations` | array | Optional. What people are to the owner: `person` is their `uid`, and `relation` is one of `Grandparent`, `Parent`, `Spouse`, `Sibling`, `Child`, `Grandchild`, `Friend`, `Colleague`, `Teammate`, `Member`, `Team`. Unknown ones are skipped. |

### Backgrounds

A background is `default`, `preset:<id>` for a picture that ships with the app, or `custom:<file>` for an uploaded photo. Since version 3 the photo is in the zip. If it is neither there nor on the phone, the app shows the default background and says so. Unknown values read back as `default`.

## `BundleCard`

```json
{
  "title": "Independence",
  "startEpochDay": -8175,
  "startPrecision": "Day",
  "endEpochDay": null,
  "endPrecision": null,
  "type": "Milestone",
  "importance": 5,
  "notes": "The end of nearly two centuries of British rule.",
  "color": "Blue",
  "tags": [],
  "emoji": "🇮🇳",
  "timeMinuteOfDay": null,
  "createdAt": 0,
  "weather": null,
  "uid": "3f0c6a52-6c1e-4d0f-9a53-0d1f6f0f2b11",
  "repeatsYearly": false,
  "reminderDaysBefore": 1,
  "reminderMinuteOfDay": 540,
  "links": [],
  "people": [],
  "images": ["7d9e.jpg"],
  "voiceNotes": [],
  "favourite": false
}
```

| Field | Type | Notes |
| --- | --- | --- |
| `title` | string | Required. |
| `startEpochDay` | integer | Required. Start date as an epoch day. |
| `startPrecision` | string | One of `Day`, `Week`, `Month`, `Year`. The precision the start is pinned at. |
| `endEpochDay` | integer or null | End date of a range, or null for a point card. |
| `endPrecision` | string or null | Precision of the end date, or null. |
| `type` | string | One of `Thought`, `Event`, `Phase`, `Milestone`, and since version 3 `Birthday`, `Anniversary`. Unknown values read back as `Event`. |
| `importance` | integer | 1 (minor) to 5 (life event); clamped to that range on import. |
| `notes` | string or null | Optional free text. |
| `color` | string | One of `Default`, `Red`, `Orange`, `Green`, `Teal`, `Blue`, `Purple`, `Pink`. Unknown values read back as `Default`. |
| `tags` | array of string | May be empty. |
| `emoji` | string or null | A single emoji icon, or null. |
| `timeMinuteOfDay` | integer or null | Optional clock time as minutes past midnight (0–1439), for day-precision cards. |
| `createdAt` | integer | When the card was created, in Unix epoch milliseconds; 0 if unknown. |
| `weather` | string or null | Since version 2. One of `Sunny`, `Cloudy`, `Rain`, `Storm`, `Snow`, `Fog`, `Windy`. Only for a card pinned to a single day; dropped from any other card. |

| `uid` | string | Since version 3. Stays the same through an export, so that links work. A card that is already on the phone gets a new one, and links in the file follow it. |
| `repeatsYearly` | boolean | Since version 3. Only for a card pinned to a single day. |
| `reminderDaysBefore`, `reminderMinuteOfDay` | integer or null | Since version 3. Both or neither: days before the card's day, and the clock time as minutes past midnight. Only for a card pinned to a single day. |
| `links` | array of string | Since version 3. `uid`s of linked cards. A link counts for both cards, whichever holds it. |
| `people` | array of string | Since version 3. `uid`s of people. |
| `images` | array of string | Since version 3. Names under `images/`. The first is the card's preview. |
| `voiceNotes` | array of string | Since version 3. Names under `audio/`. |
| `favourite` | boolean | Optional, `false` when missing. Whether the user marked the card as a favourite (F131). Added to version 3 later, so older readers of version 3 may ignore it. |
| `isPrivate` | boolean | Optional, `false` when missing. A private card is never shared (F148). |
| `origin` | string or null | Optional. The ID of the timeline that sent this card, or null for the user's own. |
| `place` | string or null | Optional. The country it happened in, as an ISO 3166 two-letter code, if its sender included it. |
| `sides` | array | Optional. What each person added to the card (F156): `profileId`, `name`, `note`, `images` and `updatedAt`. |

## Other objects, since version 3

- **`BundlePerson`**: `uid`, `name`, and `emoji` and `note`, which can be null. Optional are `profileId`, `key` (the public key that share files for them are locked with), `keyVerified` (ignored on import, because a file can't vouch for a key), `kind`, `birthdayEpochDay` and `photo`.
- **`BundleJournalEntry`**: `uid`, `epochDay`, `text`, `mood` (`Great`, `Good`, `Okay`, `Low`, `Awful` or null), `prompt` (the question it answers, or null), `images`, `voiceNotes`, `createdAt` and `updatedAt`.
- **`BundleFilter`**: `name`, and `filter`, a string that holds the filter as JSON. One that can't be read is skipped.
- **`BundleBackgroundPhoto`**: `file` (a name under `images/`), `light`, `panel` and `accent`, the colours worked out from the photo.

## Dates

All dates are plain calendar dates expressed as **epoch days** and do not carry a time zone
(F10). A card keeps the precision it was created at: `"2019"` is stored as 1 January 2019 at
`Year` precision and must not be shown as an exact day.

## Round-trip guarantee

Exporting and importing a bundle preserves every field above, the photos and the voice notes (F26). Photos and voice notes get new file names on import. The database ids of cards are **not** part of the format; the app assigns fresh ones. The trash is never exported. Neither are the private keys for sharing, or what was shared with whom.

## Password protection

A protected backup (F112, `.timeline`) is the zip above, encrypted. Numbers are big-endian.

| Bytes | Content |
| --- | --- |
| 8 | `TLBACKUP` in ASCII |
| 1 | Version, `1` |
| 4 | PBKDF2 iterations, `310000` when written by the app |
| 16 | Salt |
| 7 | Nonce prefix |
| rest | The pieces |

The key is PBKDF2 with HMAC-SHA256 over the password in UTF-8 and the salt, 256 bits long. The zip is cut into pieces of 65,536 bytes, and only the last may be shorter. Each piece is sealed with AES-256-GCM and followed by its 16-byte tag. The 12-byte nonce is the prefix, then the piece number from 0 in 4 bytes, then 1 for the last piece or 0 for any other. The 36 header bytes above are the additional authenticated data of every piece.
