# Wish Buddy: plan

Sources: `design/` (your files and images). Where they disagree, decisions are listed below.

## Decisions

- **Navigation:** the curved bar with a sliding bubble from `Navigation.mp4`, five destinations, Create in the middle. It is custom drawn, so it satisfies "no standard bottom bar".
- **Splash:** Android 12+ always shows a system splash and apps cannot turn it off. It is set to plain purple with no icon, so only the panda splash is visible.
- **Fonts:** body text uses Android's own Noto Sans Bengali. The splash tagline uses bundled Baloo Da 2 (OFL, licence in `assets/licenses/`).
- **Colour:** purple is the brand colour only. Each category gets its own palette (Milestone 2), per `Design Instruction.txt`.
- **Art:** `design/sheet_*` with real transparency can be sliced. `sheet_5` has a painted checkerboard and is reference only. Sheet poses are about 200-300 px; larger art will be generated when stickers need it.

## Technical challenges

| Challenge | Approach |
|---|---|
| 40-50+ original stickers, both languages | Mascot and background art plus text rendered by the app into WebP at build-asset time. Text stays correct Bangla, never AI-painted. |
| Bangla in exports | Draw with Android `StaticLayout`, which shapes conjuncts correctly. |
| GIF and MP4 export | No platform GIF encoder: small in-repo encoder. MP4 with `MediaCodec` + `MediaMuxer`. |
| Keyboard image insert | `commitContent()` only where the field accepts it, else share sheet. |
| Reminders | WorkManager, `POST_NOTIFICATIONS` asked on Android 13+. |
| Licensed music | Needs tracks you approve before Milestone 6. |

## Architecture

One Gradle module, packages by layer. MVVM: Composable → ViewModel → repository → Room / assets / files. Hilt wires it. Use cases only where logic is shared (for example days until next occasion).

```
com.wishbuddy
  core/       designsystem, navigation
  data/       local (Room), repository
  feature/    home, stickers, create, mywishes, buddylist, settings, keyboard
```

The sticker repository has no UI dependency, so the keyboard reuses it.

## Database

| Table | Columns |
|---|---|
| `stickers` | id, name, category, language, assetPath, format, tags, isFavorite, createdAt, lastUsedAt |
| `projects` | id, title, type, isDraft, isFavorite, dataJson, exportPath, createdAt, updatedAt |
| `wish_types` | id, name, builtInKey |
| `buddies` | id, name, photoPath, wishTypeId, date, isRecurring, notes, reminderEnabled, reminderDaysBefore |

`dataJson` is the editable project; `exportPath` is the rendered file.

## Navigation

```
Splash → Home | Stickers | Create | My Wishes | Buddy List
Home → Search, Settings, category → Stickers
Stickers → detail sheet → Create (sticker editor)
Create → Sticker | Poster | GIF/Video editor
Buddy List → buddy form → Create (prefilled)
```

## Assets

`app/src/main/assets/stickers/<category>/<id>.webp` plus one `catalog.json` with each sticker's metadata (name, category, language, tags, format). The catalog is imported into Room; favourites live in Room only.

## Libraries

Compose BOM, Material 3, Navigation Compose, Hilt, Room (KSP) now. DataStore and Coil in Milestone 2. WorkManager in Milestone 5.

## Milestones

1. Foundation: project, theme, splash, navigation, database.
2. Home and sticker gallery (40+ stickers, search, filters, favourites, share, save), settings.
3. Sticker creator.
4. Poster creator.
5. My Wishes and Buddy List with reminders.
6. GIF and video creator.
7. Keyboard.
8. Testing and release.

**MVP:** milestones 1-5. **Later:** 6, 7, cloud sync, monetisation.
