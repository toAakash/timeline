# Timeline bundle format

A **bundle** is how Timeline exports and imports data (F22–F27). It is a single UTF-8 JSON
document holding whole timelines and their cards. The format is published here so that other
tools can read and write it (D5). There is no encryption: anyone holding a bundle can read
everything in it (N7).

## Top level

```json
{
  "format": "timeline-bundle",
  "version": 2,
  "exportedAt": 1764547200000,
  "timelines": [ /* BundleTimeline… */ ]
}
```

| Field | Type | Notes |
| --- | --- | --- |
| `format` | string | Always `"timeline-bundle"`. A reader must reject anything else. |
| `version` | integer | Schema version, currently `2`. Version 1 has no backgrounds, homes or card weather, and still imports. A reader should reject a bundle whose `version` is greater than the one it understands. |
| `exportedAt` | integer | When the bundle was written, in Unix epoch milliseconds. Informational. |
| `timelines` | array | The exported timelines, in order. |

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

### Backgrounds

A background is `default`, `preset:<id>` for a picture that ships with the app, or `custom:<file>` for an uploaded photo. **Uploaded photos are not in the bundle.** If the file is not on the phone, the app shows the default background and says so. Unknown values read back as `default`.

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
  "weather": null
}
```

| Field | Type | Notes |
| --- | --- | --- |
| `title` | string | Required. |
| `startEpochDay` | integer | Required. Start date as an epoch day. |
| `startPrecision` | string | One of `Day`, `Week`, `Month`, `Year`. The precision the start is pinned at. |
| `endEpochDay` | integer or null | End date of a range, or null for a point card. |
| `endPrecision` | string or null | Precision of the end date, or null. |
| `type` | string | One of `Thought`, `Event`, `Phase`, `Milestone`. Unknown values read back as `Event`. |
| `importance` | integer | 1 (minor) to 5 (life event); clamped to that range on import. |
| `notes` | string or null | Optional free text. |
| `color` | string | One of `Default`, `Red`, `Orange`, `Green`, `Teal`, `Blue`, `Purple`, `Pink`. Unknown values read back as `Default`. |
| `tags` | array of string | May be empty. |
| `emoji` | string or null | A single emoji icon, or null. |
| `timeMinuteOfDay` | integer or null | Optional clock time as minutes past midnight (0–1439), for day-precision cards. |
| `createdAt` | integer | When the card was created, in Unix epoch milliseconds; 0 if unknown. |
| `weather` | string or null | Since version 2. One of `Sunny`, `Cloudy`, `Rain`, `Storm`, `Snow`, `Fog`, `Windy`. Only for a card pinned to a single day; dropped from any other card. |

## Dates

All dates are plain calendar dates expressed as **epoch days** and do not carry a time zone
(F10). A card keeps the precision it was created at: `"2019"` is stored as 1 January 2019 at
`Year` precision and must not be shown as an exact day.

## Round-trip guarantee

Exporting and importing a bundle preserves every field above (F26). Card images and uploaded background photos are not included. Card ids are **not** part of
the format; the app assigns fresh ids on import.
