# RiftTracker (Android companion app for the Riftbound card game)

Personal, sideloaded, unofficial companion app: counts points at the table (1v1, best of 1 or 3),
saves every match on the phone with stats, and has a card library and a deck builder (deck codes,
sideboard, banlist). Kotlin, Jetpack Compose, Room. The owner installs APKs built by GitHub Actions
(and GitHub releases made from them); there is no Play Store release. Not affiliated with Riot Games.
The README is the public description: keep it in step with the features.

## Environment (Claude Code cloud sessions)

- **Testing is on the JVM with Robolectric** (below). There's no KVM, but `scripts/emulator.sh 28` (or `35`: Pixel 9a
  size, Android 15) boots a real Android in slow software mode for what Robolectric can't show: system bars, camera
  hole, keyboard, backup. Use it after changes to those. It's far too slow to judge animation smoothness. Found this
  way (Dec 2026): a black clock on the black headers, and IMPORT hidden behind the keyboard.
- The Android SDK needs `dl.google.com` (SDK downloads and Google's Maven repo). The **gps_tracker**
  and Default cloud environments allow it. If `/opt/android-sdk` is missing, install it:
  ```bash
  mkdir -p /opt/android-sdk/cmdline-tools && cd /tmp && curl -sSfLO https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip && unzip -q commandlinetools-linux-13114758_latest.zip -d /opt/android-sdk/cmdline-tools && mv /opt/android-sdk/cmdline-tools/cmdline-tools /opt/android-sdk/cmdline-tools/latest
  yes | /opt/android-sdk/cmdline-tools/latest/bin/sdkmanager --licenses >/dev/null; /opt/android-sdk/cmdline-tools/latest/bin/sdkmanager "platforms;android-35" "build-tools;35.0.0" "platform-tools"
  echo "sdk.dir=/opt/android-sdk" > local.properties
  ```
- Maven Central answers **429 Too Many Requests** to these machines, sometimes for most of a day, and then also 404 for files it
  has. Google's mirror (`https://maven-central.storage-download.googleapis.com/maven2`) works: put it in place of Central with
  an init script in `~/.gradle/init.d/` (the script below already uses it). Always:
  1. `scripts/fetch-robolectric-runtime.sh` once per machine: curl-downloads (resumable, retried)
     the Robolectric Android runtimes into `app/build/robolectric-runtime/` and the ~160 MB
     graphics runtime into `~/.m2/repository`. `settings.gradle.kts` takes that one module from
     `~/.m2` when it's present (Gradle kept getting 429 on it); CI downloads it normally.
     `./gradlew clean` deletes the runtimes; avoid it or rerun the script.
  2. Run Gradle through `scripts/gradle-retry.sh <tasks>`, which reruns while failures are 429s.
- Robolectric runs **offline** from those jars. Each runtime jar has its own Gradle configuration:
  in one configuration, version conflict resolution would drop one of them.

## Build and test: do this before every push

```bash
scripts/gradle-retry.sh recordRoborazziDebug assembleRelease
```

Runs every test and renders screenshots to `app/screenshots/*.png` (gitignored). **Open and look at
the screenshots after every UI change.** CI runs the same and uploads the APK (screenshots and test
report only when it fails). Tests run on the debug build, phones get the **release build** (owner, Dec 2026: Compose
is much slower in a debuggable app); its build also runs Android's lint for fatal errors, which `assembleDebug` skips.
No minification.

| Test | What it covers |
|---|---|
| `game/RulesTest` | Scoring with simulated presses: win at 8 (any kind of point), side-track contents, corrections, undo (also of the winning point), draws, timeline; best-of-1/3 flow, who's suggested to go first, logged matches |
| `game/LegendsTest` | Legend library: unique names/ids, lookup, picker grouping and search, recent legends; the shipped files cover Radiance with art |
| `game/CardsTest` | Shipped card library: complete with pictures, filters, search, sorting, number ranges (might 4–6, the last number and up, tapping the row), tags (regions are alternatives, others all must match), keywords, sets, rarities, what typing suggests (tags, numbers like "might 5+", rules text) with counts that match what a tap finds, name-only search, rules text (any word order, symbols as words), tags, every rules-text symbol drawable |
| `game/DecksTest` | Deck rules: re-import keeps the deck, champions, what may go in, copies, every problem label (banned cards and battlefields), sideboard/maybeboard rules and moves, runes stay 12, stats, match runes, text round trip |
| `game/SampleHandTest` | Sample hands: the library (main deck minus the chosen champion), deal 4, pick at most 2, mulligan in place with the picked to the bottom, keep, deal again, small decks |
| `game/GoldfishTest` | Goldfish: start from the kept hand (legend and champion in their own zones, 2 runes), cards move anywhere and only once, land between others and zones rearrange, recycling to the bottom of the deck, the legend stays and only the champion goes back to its zone, units come in exhausted and moving exhausts them, exhaust/ready and buffs only on the board, exile, predicting (top of deck, recycle within the deck), draw, next turn (ready, channel 2, draw 1), runes exhaust, recycle to the bottom and channel by hand, points 0–8, battlefields per side |
| `game/DeckCodesTest` | Deck codes: Piltover Archive's golden fixtures (encode and decode, v3–v6), the README deck, our decks round trip, alt-art codes |
| `game/DiceTest` | The d20 for who goes first: geometry, fair results (chi² over 100,000 rolls, either player first half the time), every throw lands flat with the drawn number up and stays on screen |
| `data/BackupTest` | Backup file: round trip onto a new phone, restoring adds only what's missing (nothing on the phone changes, deleted decks get their matches back, clashing ids, the collection never counted twice), damaged, foreign, huge, older and newer files, a restore failing halfway adds nothing |
| `game/CollectionTest` | Collection: copies per printing and card, value, progress per set; the scanner's frames to cards (once until it leaves, second copies), the scanned list (counts, switching printings) |
| `data/CardPrintsTest` | Scanner against all shipped card pictures: the shipped prints cover every printing and equal what the phone makes, the phone's own for new cards, made-up photos (tilted, tinted, noisy, upside down, battlefields) never give a wrong card, an empty table and noise give none |
| `data/MigrationTest` | A version-1 database keeps its matches when the decks table is added; a version-2 one keeps matches and decks when the collection is |
| `game/CatalogImportTest` | OpenRift's catalog (sample fixture) to the app's libraries: original normal printing, other printings' codes, bans, straight apostrophes, legends named for their champion, battlefields, image ids |
| `game/PricesTest` | Price history: OpenRift's format, low else market, ranges back from the newest day, change, bad answers |
| `data/CardUpdatesTest` | In-app updates with a fake network: downloaded again after a format change, finishing when the screen closes, a broken saved file, saved and installed, at most hourly, ETag and 304, "Check now", failures and too-little data keep the current data, pictures fetched once (404s not retried), new legend art cropped, price history once a day |
| `stats/StatsTest` | Win rate (draw = a third), legends and opponents, decks, best run, going first vs second, evenings and months, periods |
| `ui/AppTest` | Real app on Robolectric with a fixed clock: a full best-of-3 played through the counter, the dice, undo, restart mid-match (saved state), the match menu, abandon (discard, or save with the rest "not played"), draw, history and stats screens, logging a past match, card library and filters, nothing carried over between games and matches, new card data keeping what's on screen, deck builder (views, runes, battlefields, sideboard/maybe, deck codes, banned cards), decks in matches, the deck tray (views, grouping, fan-out, drags), sample hand and mulligan, goldfishing (drags, motion measured frame by frame in `goldfishMotion`: drops glide from the finger, glides steady and never frozen, no stop-and-go or overshoot while the hand reflows, readied cards stay put, units entering exhausted, legend and champion zones, tap, hold menu, rune recycling and channeling, next turn, undo, a raised card in a big hand, making room, looking through the trash and exile (Recycle, Exile, To hand, a full one scrolled), predicting, battlefields, leaving, turning the phone on its side mid-game), every other screen with the phone on its side (what's open stays open, nothing off screen), the counter staying upright, settings and accent, Android's back (one step at a time, pages found as they were left), empty states; screenshots of each, and animation frames for GIFs. `AppDarkTest` reruns it all in dark mode |

Robolectric quirk: at phone sizes, **dialogs containing a text field never go idle**. The app has
none: setup forms and the legend picker are screens/overlays, not dialogs. Dialogs without text fields
(abandon, delete) are fine; capture them with `captureScreenRoboImage`.

## Architecture

- `game/Model.kt`: `Match` → `Game` → `PointEvent` (side, kind, delta, time). Everything from the
  phone owner's point of view (`Side.ME` / `Side.OPP`).
- `game/Rules.kt`: **all scoring and match decisions as pure functions** (`GameRules`, `MatchRules`).
  Put new rules here and test them in `RulesTest`.
- `game/Legends.kt`: the built-in legend library (players pick, never type). New set: add it at the
  top of `sets` and its legends to `all`. Never rename a legend (matches store the name).
  Art: `app/src/main/assets/legends/<id>.webp|png|jpg` (id = `Legends.idOf(name)`, e.g.
  `kaisa`, `lee_sin`, `jarvan_iv`): the card's artwork only (no frame, name bar or text), ~720 px.
  A legend without art shows a monogram tile.
- **OpenRift** (`openrift.app`, free card catalog, no key) supplies all legend and battlefield art,
  domains and titles. Cloud dev machines could only reach it since the owner opened their network (Dec 2026), so
  `.github/workflows/update-legends.yml` (approved by the owner) runs
  `scripts/build_legend_assets.py --fetch` on GitHub every Monday and on demand: it downloads
  `GET /api/v1/catalog`, picks each champion's / battlefield's **original normal printing** (never
  overnumbered, alternate art, signed, promo-stamped or special-distribution; earliest English
  release; main set over supplemental on the same day), downloads
  `openrift.app/media/cards/<imageId>-full.webp`, crops the artwork and writes `assets/legends/<id>.jpg`
  + `legends.json` and `assets/battlefields/<id>.jpg` + `battlefields.json`, commits to the branch
  it ran on and starts the APK build. To try importer changes, push a branch and run the workflow
  on it (`gh workflow run update-legends.yml --ref <branch>`), then look at every image before
  merging. It refuses to change anything if it finds fewer than 20 legends. The champion of a legend
  card is its tag whose `tagCategoryMap` category is `legend`; names use straight apostrophes. The app
  merges `legends.json` into the built-in list at startup (`Legends.install`). Riftcodex was the
  earlier source (it lagged behind on Radiance and mixed in overnumbered art); it's no longer used.
- **In-app card updates** (owner: "API calls and checks entirely within the app"; OpenRift's API is
  free, no key, for "your own tools"): `data/CardUpdates.kt` checks `GET /api/v1/catalog?langs=EN` when
  the app opens (`MainActivity.onStart`), at most once an hour (OpenRift: responses cacheable an hour),
  with the saved ETag so unchanged data is a 304 with no body; "Check now" in Settings forces it.
  `game/CatalogImport.kt` is the Kotlin port of the importer's selection (original normal printing,
  codes, bans, champions; **keep it in step with scripts/build_legend_assets.py**) and writes the same
  three JSON files plus `imageId`s to files/openrift/ (written to a temp folder, then swapped in; under
  20 legends or 500 cards is ignored). Startup installs bundled assets, then the saved files on top.
  Card pictures the app doesn't ship are fetched one at a time when shown (`cardImage`, 400w, kept);
  new legends'/battlefields' art is cropped on the phone with the importer's boxes. OpenRift asks:
  User-Agent with the app and a contact (`RiftTracker/<version> (+https://github.com/mustypit/riftracker)`,
  owner's choice: no email), keep traffic light, **don't mirror images in bulk** (the weekly importer now
  only fetches new or changed pictures, by imageId). Settings: one row "Updated today · Check now".
  Failures keep the current data (an unreadable saved file falls back to the bundled one), and a check that has
  started always finishes, also when the screen closes. **Raise `CardUpdates.FORMAT` whenever `CatalogImport` writes
  something new**: phones then download the catalog again instead of getting a 304 without the new fields. New data
  redraws the app through `LocalCardData` (a static CompositionLocal): remembered state stays, so **use it as a key
  for any remembered lookup** in the libraries (art, problems, codes). (`key(version)` threw away half-filled
  screens.) `res/xml/` keeps the downloads out of Android's backup (25 MB per app). Tests use `CardUpdates.fetch` fakes (AppTest answers 304);
  `CardUpdatesTest`, `CatalogImportTest` (fixture `test/resources/openrift/catalog_sample.json`).
- **Printings** (owner's flow): `Card.printings` = every English printing with a picture (one per picture;
  `kind` normal/altart/overnumbered/signed/promo), the shown one first. The library shows each card's **newest
  standard printing** (`CatalogImport.rank(newest = true)`, importer `rank(newest=True)`); legend and battlefield
  art stay the original printing. Card page: a "PRINTINGS" carousel at the end; tapping one swaps the picture and
  set line **in place** (no new page). Decks: cards are added with the standard art; the deck's ⋮ menu → **Card
  arts** (`DeckArtsScreen`) lists only cards with other printings, the deck's one outlined with a check on its edge (the rest faded), tap to switch (`Deck.arts`
  slug → printing code; a card tap is never used for this, owner: too niche). Grid, list rows and legend show the
  chosen art; no labels ("alt art", "signed": owner, users can see it). Deck codes write the chosen printing
  (when the format knows its set) and read special printings back into `arts`. Other printings' pictures are
  fetched on first view (`CardImage(printing=)` → `p/<imageId>.webp` via `CardUpdates.cardImage`).
  `AppTest.printings` (real Mordekaiser printings in `test/resources/printings/`).
- **Prices** (owner's pick): Cardmarket only. `game/Prices.kt` holds Cardmarket's lowest listing (euro
  cents) per OpenRift printing id (`Printing.id`), from `GET /api/v1/prices` (once a day upstream), fetched
  with the card check (same hourly + ETag rule, saved to files/openrift-prices.json). Card page: a quiet price
  line (no box, smaller than the rules text) for the printing on show, and Cardmarket's mark (Simple Icons, CC0,
  `RiftIcons.Cardmarket`, brand blue on white) that opens that printing's product page (from its price history)
  or falls back to a Cardmarket search (URL unverified). Under it, the **price chart** (`ui/PriceChart.kt`):
  `GET /api/v1/prices/<printingId>?range=all` once when the page opens (kept a day, `CardUpdates.priceHistory` →
  `histories` StateFlow), Cardmarket's daily lowest listing (else market, OpenRift's own headline rule),
  `PriceHistory.within(7D/30D/90D/All)` counted back from the newest day (range kept in `MainViewModel.priceRange`,
  30D first), the change over the range in green/red, highest and lowest, and touch or drag for one day's price.
  OpenRift's format is in its open-source repo (`packages/shared/src/contracts/prices.ts`); the fixture
  `test/resources/openrift/price_history_sample.json` follows it (sample numbers, not real data).
  Deck → Stats: "Deck value" at the chosen arts, the priciest four, "All cards". OpenRift: prices belong to the
  marketplaces; its links to TCGplayer/CardTrader/CardNexus carry its referral code (not used: Cardmarket only).
- **Cards tab search bar**: scrolling back up slides a compact search bar (with a filters button) over the grid;
  scrolling on down hides it; the normal header takes over at the top (`AppTest.cardSearchBarFrames` → GIF).
- **Card library** (Cards tab): `game/Cards.kt`: `Card`; `CardQuery` (name text, rules text, tags,
  domains, type, `numbers` per stat, keywords, sets, rarities, sort) and `Cards.search`. The search box matches
  **names only** (owner: "shadow" must only find cards named …shadow…), and **while typing** `Cards.suggest` offers
  what the text could mean as a filter, as chips under the box with how many cards a tap leaves (never 0; owner's
  "typing system", Dec 2026): tags, keywords, sets and rarities with a word starting with it (whole-name starts first,
  then most common), a number for each stat ("4", "might 5+", "energy 2-4", "<=3"), and last the words in the rules
  text. A tap adds it and clears the box. Text that's no card's name but could be a filter keeps the cards on screen. Rules text (sheet's "Text", like Scryfall):
  every word must appear, any order, over `Cards.plainText` (markup dropped, symbols as words:
  "might", "2 energy", "fury rune"). Tags (type line: champions, regions, species) and keywords: a card needs
  every one, except **regions, sets and rarities, where any will do** (no card is from both Ionia and Noxus).
  `numbers`: a range per `Stat`, whose last number means "and up" (8+, power 4+); a card without that stat
  never matches (power counts as 0 for cards with an energy cost). `Cards.matcher(q)` prepares the test once per
  list; the sheet's counts (`tagFilters`, `setCounts`, `rarityCounts`, `numbersLeft`) take the pool of cards (a deck's
  allowed ones when adding). `RulesText.parse` splits OpenRift markup `[Keyword]`, `_(reminder)_`, `:rb_…:` into
  words and symbols. Data: `assets/cards/cards.json` + `assets/cards/<slug>.webp` (whole card, 400 px,
  ~31 MB for ~1,100 cards; the importer writes them, each card's newest standard printing).
  `ui/CardsScreen.kt` (owner-approved mockups): search field in the header, no count header and
  no set dividers; domain and type chips; active filters as yellow removable tokens + "+ Filters";
  "N cards" + sort (Energy/Name/Set); one flat 3-column grid (battlefields full width). Filter sheet is
  an in-screen overlay (not a dialog: Robolectric quirk with text fields): a **row of numbers** for
  Energy, Might and Power (tap one, a second for a range, or drag across; numbers no card has are faded), one
  searchable **Tags & keywords** field (`TagField`: picked ones as tokens inside, at most eight matches and only while
  it's in use; owner: a wall of keyword chips was too cluttered), Set and Rarity chips with counts, and Text.
  A search without cards offers "Drop <filter>" chips (`NoCards`). The sheet resizes by dragging its handle or title row (far down closes
  it). Backdrop and sheet catch taps with `pointerInput`, not `clickable`: `clickable` merges all the
  sheet's controls into one accessibility node (tests then hit the wrong spot). Card page: the card picture large (nearly full width), grouped **Cost**
  tile (energy disc + one power symbol per power, in the card's domains; it's "power", not "runes"),
  Might tile, rules text with inline symbols, keywords, then set · number · rarity · artist. No
  horizontal strips of cards (owner: too many cards). Images decode on a background pool and are handed
  back on the main thread (`CardArt`; resuming a coroutine after `withContext(IO)` broke Compose tests).
  Search state and scroll live in `MainViewModel`; a deck's add-cards page has a search of its own (`vm.kept`). Lookups go through indexes built in
  `Cards.install` (`bySlug`, `battlefield(name)`, `byCode(code)`): never scan `Cards.all` per item in
  UI code. `CardArt` caches decoded pictures by memory (an eighth of the heap); `CardThumb` is the
  zoomed artwork square for list rows. Symbols: `ui/RiftSymbols.kt`, generated from
  `design/symbols/*.svg` (domain emblems traced from OpenRift's images, might and the any-domain
  rune from OpenRift's SVGs, exhaust redrawn on a trace of the printed card; energy drawn in code as a
  white disc with a dark rim). Owner wants these as close to the printed symbols as possible.
- **Collection** (owner asked for it with the scanner, Dec 2026): copies owned **per printing**, Room table `collection` (key
  `Printing.key` = OpenRift's printing id, like prices; slug and code as a way back if ids change; DB version 3,
  `MIGRATION_2_3` only creates the table). `game/Collection.kt` is pure (counts, value, progress per set). Cards tab: **Library ·
  Collection**; the collection is the same `CardsScreen` with another card pool, so search and filters work in it: a
  summary (cards, copies, value, a bar per set that filters by it), "Owned ⇄ Missing", `n×` badges and the owned printing's
  picture. Card page: an "Owned − n +" row for the printing on show.
- **Card scanner** (marked BETA, owner, Dec 2026: "doesn't work too well" on real cards yet; scan button beside the Cards search box, `ui/ScanScreen.kt`): cards held in the guide one after another are
  recognised without a tap, flash and tick, and land in a list below (− n +, tap the name for another printing); nothing joins
  the collection before ADD, and leaving asks. All on the phone, **no ML library** (ML Kit reports usage to Google: against "no
  tracking"). `game/CardMatcher.kt`: each picture as a 16×22 grid of brightness and colour (`CardPrint`), a coarse search over
  position, size and turn against every card (all cores), then the best 24 nudged into place; needs `MIN_SCORE` and a
  `MIN_LEAD` over the next *different* card. The prints of **every printing** ship in
  `assets/cards/prints.bin` (~1 KB each), made by `scripts/build_card_prints.py`: other printings' pictures were downloaded once,
  slowly (owner's go-ahead, Dec 2026) and not kept, and the weekly workflow adds only new ones. `data/CardPrints.kt` makes prints on the
  phone only for cards from a later in-app update, once their picture is there. Raise `FORMAT` in both when `CardPrint` changes.
  Printings that look the same (promo stamps, signatures, reprints) count as the most ordinary one until switched in the list.
  `ScanWatch`: two frames in a row to count, three without it before it counts again. Camera: CameraX (`ui/PhoneCamera.kt`,
  preview and frames both 4:3 so the guide covers the same part); tests swap `AppGraph.camera`. Thresholds were set on
  made-up photos (over all 1,808 printings: 443 of 450 accepted, none as the wrong card), **not yet on real cards**. `AppTest.scanningCardsIntoTheCollection` (shots `80`–`86`).
- **Deck builder** (Decks tab, owner-approved mockup v3): `game/Decks.kt`: `Deck` (legend slug, chosen
  champion slug, main slug→copies incl. the champion, runes Domain→count, battlefield names) and
  `DeckRules` (pure): Riftbound rules: legend (its only tag = its champion), chosen champion = a champion
  unit with that tag, 40-card main (≤3 copies or `maxCopies`, ≤3 signature cards of the deck's
  champion, only the legend's two domains, no tokens), 12 runes in those domains, 3 different
  battlefields. Unfinished/illegal decks are allowed and labelled (`problems()`: "37/40", "Off-domain",
  "Runes n/12", "Fields n/3"…). Runes: "+" on a side takes one from the other (always 12), divider
  draggable. Stats: stacks by cost, energy curve with its average, power symbols per domain (two-domain
  cards split evenly) and "Match" (runes in that ratio); no power "curve" (no Riftbound tool has one).
  Text export/import (`toText`/`fromText`). Stored in Room table `decks` (JSON per row, DB version 2,
  `MIGRATION_1_2` only creates the table; `MigrationTest` opens a v1 file with a match). UI:
  `ui/DecksScreen.kt` (list, new deck: legend then champion, rename/paste overlays). The deck screen
  (owner-approved, Piltover Archive-style): header with domain chips and "✓ Legal" (or the first problem);
  tabs **Deck · Stats · Matches** (Stats = the deck's record, Matches = its games). Deck tab: **List / Grid**
  buttons in one frame plus **Stacked** (Grid only; `MainViewModel.deckStacked`) with icons redrawn on
  Piltover's construction (`RiftIcons.ViewList/ViewGrid/ViewStacked`), and one **group-and-sort** menu
  (a compact "≡ Type" button opening chip rows: Type · Cost · None, Energy · Name). Opens in **Grid, Stacked** (owner). Order: **Legend ·
  Main deck · Battlefields · Runes · Sideboard · Maybeboard · Stats** (owner: a sideboard right under the main deck was hard to tell apart) (the maybeboard follows the view, faded); section heads show counts (green when complete, red when not).
  The **chosen champion is one copy** in its own Champion section; its other copies are ordinary cards.
  Grid shows every copy unless Stacked (one card + `CopyBadge` ×n). Battlefields and runes keep their
  own look in both views. List rows: cost (energy, power under it), a landscape art window (`CardArtThumb`), name, tag, ×n pill
  (none for 1); stacked counts sit bottom-centre; the energy curve is tall with counts on the bars; tap a row to open −/+,
  ⇄ Move, Card. A round + (accent) opens add cards. No Stacks views or card-size stepper (owner).
  Adding cards:
  `CardsScreen(deckId=…)`: the library limited to allowed cards, "n×" badges, and the **deck tray** (`ui/DeckTray.kt`,
  owner's pick "A3", Dec 2026: the old screen felt clunky without seeing the deck). The tray is a dark panel docked at the
  bottom: champion (tap: the legend's champions replace the piles, the chosen one outlined; `DeckRules.changeChampion`),
  the board's count (no bar: owner, the number says it), **Stacks / Grid** icons (`RiftIcons.TrayStacks/TrayGrid`), a
  one-tap **Type ⇄ Cost** grouping toggle (the word rolls), Main · Side · Maybe tabs (no counts). Opens as **Grid grouped by
  type** (owner; `MainViewModel.trayGrid/trayByType`): `trayGroups` = Units · Spells · Gear (small label + count), each split
  into piles per energy cost, names A–Z, no cost markers (the order is the cue); by cost = one unlabelled group. Grid: four
  across, scrolling down, a label row per group. Stacks: the piles in a sideways-scrolling row (strips thin out when a cost
  has many cards). Switching view or grouping flies each card to its new place (`SharedTransitionLayout` + `sharedElement`,
  420 ms). **The handle and header drag the tray** between collapsed (header only), normal and pulled up (~86% of the
  screen), settling at the nearest; a tap on the handle toggles normal / up. Stack cards are 84 dp at normal and 104 dp
  pulled up, where the **piles fan out** to fill the height (owner's pick "A" of three: the bigger 128 dp cards left the
  bottom empty), up to whole cards one under another. Tap a library card to add one; **long-press and drag** (lifts after
  180 ms with a haptic tick, `LIFT_MILLIS`; owner: the standard long press felt slow): a library card onto
  the tray adds it (tray lights up, a "+1" slot where it sorts in) or onto a tab adds it to that board; a tray card dragged
  out of the tray takes a copy out ("−1" on it) or onto another tab moves it there (`DeckRules.move`). `Modifier.dragToTray`:
  let go without moving, a long press (≥ the system timeout) opens the card page and a shorter one is a tap; moving
  first scrolls; taps are consumed. The dragged card
  floats above the finger. The tray scrolls to the pile of a card just added. **Tap a tray card**: it rises a little and
  its ×n count slides from the top-right corner into a − ×n + stepper centred on its top edge (`TrayCard`, 240 ms; + greys
  out at the copy limit; placed with `layout`, not offset, so it stays centred); tapping it again, another card, or adding
  closes it. Back returns to the deck (no Done button). `AppTest.deckBuilder` covers the stepper, drags in, out and to the
  side, expanding and the champion (tests tap pile cards on their visible strip: lower down the next card covers them),
  screenshots `24b`–`24i`; `AppTest.trayWithAFullDeck` (an imported 40-card deck) shots `49*` and frames `anim/trayfull_*`; frames `anim/tray_*`. Motion: counts and copy numbers roll, curve bars grow,
  views crossfade, + buttons squish. `AppTest.deckAnimationFrames` records `anim/deck*` frames. `MainViewModel.editDeck` keeps drafts and saves after each
  change. **Banlist**: `Card.banned` comes from OpenRift's `bans` (importer, refreshed weekly). Banned
  cards carry a red "BANNED" tag (`BannedTag`: on card pictures via `CardImage(showBanned)`, deck rows,
  the card page, battlefield cards and the battlefield picker). Battlefields everywhere use `BattlefieldCard`
  (art band with the name, then rules text); `DeckRules.bannedCards` checks legend, main
  and battlefields (by name) and `problems()` puts "Banned" first, so the deck reads as illegal.
  **Sideboard and maybeboard** (owner: "build it with all the rules"; layout A, one page): `Deck.side` /
  `Deck.maybe` (JSON fields, no migration), `Board` MAIN/SIDE/MAYBE. Side: up to `SIDEBOARD` = 10 (July 2026
  tournament rules; was 8), only cards the deck may hold, copy limit counts main + side (`Deck.copies`),
  banned counts; more than 10 is labelled "Side n/10". Maybe: no limits, never illegal, not in deck codes.
  `DeckRules.add/remove(deck, board, c)`, `move(deck, c, from, to, all)` (main↔side keeps the total; out of
  maybe obeys the copy limit). Deck page: SIDEBOARD n/10 and MAYBEBOARD (faded) after the runes; ⇄ on any row opens `MoveSheet` (1 / All to each other board, card page). Add cards: the tray has a
  Main · Side · Maybe switch (`MainViewModel.addBoard`) choosing where taps go; badges "n×" main, "n S"
  side, "n M" maybe. Text export has "Sideboard:"; import reads Sideboard/Maybeboard sections.
  **No sideboarding inside a match** (owner): the sideboard is for deckbuilding on the go. During a
  match the phone lies on the table and isn't touched until the game ends; tapping through swaps
  would show the opponent what you're siding. A between-games sideboard screen was built and removed.
- **Deck codes** (`game/DeckCodes.kt`): Piltover Archive's open format (github.com/Piltover-Archive/
  RiftboundDeckCodes, Apache 2.0), used by Piltover Archive, Riftmana, Riftbound Zone and companion apps.
  `DeckCodeFormat` is a port of the reference implementation (format 1, versions 1–6: varints grouped by
  copy count then set/variant, base32; v4 rune flags, v5 sparse counts and SP cards, v6 extra legends);
  `DeckCodeFormat.encode/decode` must match the reference byte for byte: `DeckCodesTest` runs its golden
  fixtures (`src/test/resources/deckcodes/`). The code's main list holds legend, main cards, rune cards
  (×runes per domain: "Fury Rune" OGN-007…) and battlefields; then sideboard and chosen champion.
  `DeckCodes.fromDeck/toDeck` map to our `Deck` by card code (`Card.code`, plus `Card.codes`: every
  printing's code from the importer, so reprints and alt/signed art suffixes still match). Deck page:
  "Copy deck code" next to "Copy as text"; the Decks tab's "Import" box takes a code or a list
  (`DeckCodeFormat.looksLikeCode`). The deck's ⋮ → **Import** (owner: decks get edited on other sites) takes the same box
  and replaces the deck (`DeckRules.replaceWith`: same deck id, name and maybeboard kept, so its matches still
  point at it; `AppTest.reimportADeck`).
- **Sample hand** (deck's ⋮ → "Sample hand"; owner's name and flow, from a GIF mockup): `game/SampleHand.kt` (pure;
  `AppGraph.random`): 4 cards from the main deck without the chosen champion's one copy; tap cards to pick up to 2 (they
  shrink a little and darken); one button reads KEEP HAND / MULLIGAN 1 / MULLIGAN 2 (label rolls), then **PLAY ›** (owner:
  keeping only decides the hand; starting to play is a separate choice); "Deal another hand" beside it. Picked cards drop
  away and replacements fly into the same places (no "new" markers). No first/second switch or turn logic (owner: players
  do that by hand). `ui/SampleHandScreen.kt`, dark stage in both themes, no title or deck name (owner: only the back
  arrow); `AppTest.sampleHand` (shots `66*`, frames `anim/hand_*`).
- **Goldfish** (sample hand → PLAY ›; owner-approved mockups, Dec 2026): `game/Goldfish.kt` (pure, numbered copies like
  the sample hand; `Zone` HAND/BASE/MINE/THEIRS/DECK/TRASH/EXILE), `ui/GoldfishScreen.kt` (full screen, dark, screen
  kept on), `ui/GoldfishMotion.kt` (all motion) and `ui/GoldfishPile.kt` (looking through the trash or exile). Starts at
  turn 1 with the kept hand, the legend and the champion in **zones of their own** left of the
  runes, in the same row (owner; `Zone.LEGEND/CHAMPION`: the legend never leaves, tap exhausts it; only the champion goes
  back in its zone, which closes while it's out, giving the runes its room, and opens when it's lifted), the
  deck's runes shuffled with 2 channeled. **Drag any card anywhere** (hand, either battlefield, base, deck top, trash,
  exile); the lifted card and the place that opens for it are the only cues (owner: no outlines). A card lands between
  the two it's held over, which also rearranges a zone (`move(index)`, no undo step, exhausts nothing). **Units come onto
  the board exhausted and moving one to another zone exhausts it** (owner; `Goldfish.units`). **Tap** exhausts/readies on
  the board; **hold** (300 ms) opens Buff (green +1) · Recycle (bottom of the deck; the owner first left it out, then asked for it) · Exile · Inspect. Runes in one row, 48×67 dp,
  overlapping as the pool grows; tap exhausts; **dropped on the rune deck** a rune is recycled to its bottom (owner: no
  rune menu); the rune deck's top one **dragged onto the runes** is channeled. **Tap a hand card** to raise it above the
  fan, straight and 1.2×, neighbours parting (owner: 7+ cards were hard to read); big hands tilt and curve less, so they
  stay on screen and above the bar.
  **Trash and exile** (owner, mockup approved): tapping the pile opens `PileView`: a panel over the board *and the hand*,
  everything else dimmed but that pile, its cards three across, newest first, flying out of the pile and back, scrolling
  when full. Tap a card: large, tap again: back. Hold: **Recycle** (bottom of the deck, `recycle`) · **Exile** · **To hand**
  (exile: Recycle · To hand). It stays open until a tap outside or it's empty. The top card still drags off the pile.
  **Predict** (owner, after RiftAtlas): holding the deck opens a menu with Predict (a prompt: nothing is turned up before
  it's tapped); then the same panel with the deck's top card, face up, and a "+ 1 MORE" tile for the next. Hold a card: **Top
  of deck** (`toTop`) · **To hand** · **Recycle** · **Exile**. Left = top; what's left when it closes stays on top in that order.
  `predicted` (the copies seen) lives in the screen, not in `Goldfish`: turning up a card is no change to undo.
  **Motion** ("Crisp", owner's pick from a playable mockup comparing today / crisp / springy: snappy, minimal, **no FX**, never
  past its place): stiffnesses in `Crisp`. A piece shrinks at once under the finger (0.95), comes up from where it lay and
  leans the way it's dragged (`Lift`); zones close without it and open a place where it would land (`PieceRow`, `Hand`).
  `Flip`: every piece remembers where it was drawn, so drops (from under the finger, at its speed, also back when nothing
  changed), draws, next turn, channels, raising and undo glide there and resize, new pieces out of their pile; only a real
  change of layout position starts a glide (re-layouts mid-glide had frozen cards, then made them jump); when a piece's spot
  moves mid-glide it keeps its speed towards the new spot, capped so it never overshoots (restarting from rest was a
  stop-and-go jitter). How far a piece is turned and which side is up carry over between zones (`rememberTurn`, `TwoSided`:
  drawn cards and channeled runes turn over on the way). What goes into a pile under its top card glides as a `Ghost`.
  Pieces in flight draw in overlays over every zone and the bar (one under an open pile, one over it). Off until the first
  action. NEXT TURN runs in quick steps (`Flip.waits/turnWaits`): ready left to right, the runes one after the other, then
  the card; no toast (the turn number rolls).
  Nothing under the camera cutout (`WindowInsets.displayCutout`). NEXT TURN readies all, channels 2, draws 1; DRAW draws
  any time; points are a manual −/n/8/+ in the top bar; ↶ undoes any change
  (`MainViewModel.fishHistory`). Battlefields start as "+" tiles: yours lists the deck's first, a line, then all A–Z;
  the opponent's all A–Z; "None" clears (first when the deck has none); playing without them is fine. Back or ⋮ → New
  hand asks "End this game?" (END GAME / KEEP PLAYING). Piles: deck, trash, exile (only once used) with count badges;
  `CardBack` is the icon's vortex on the icon cards' colours. No rules engine (costs, timing, targets are the player's).
  **Layout** = the approved mockups' phone scaled as a whole to fit (owner: proportionally; `LocalDensity` override), sizes in
  `Fit`. Upright (360×780): battlefields, a full-width base, legend · champion · runes, hand, bar; height left over goes to
  the hand and the base, never the battlefields (owner). **On its side** (740×360, `Fit.sideways`, `Rail`): back, turn,
  points, undo and ⋮ down the left; battlefields and base in one row; legend · champion · runes; the hand nearly straight,
  reaching below the edge (a tapped card comes all the way up); piles and buttons on the right. Turning the phone recreates
  the activity: the game is in `MainViewModel`, the open pile and predicted cards in `rememberSaveable`. Both layouts are
  built from the same zone lambdas in `GoldfishBoard`. The other screens' sideways layouts: "Sideways" below.
  Exhausted cards take their sideways width, except in the legend and champion zones, where they shrink; a zone's name shows
  only while it's empty.
  `AppTest.goldfishSideways` (shots `68*`), `AppTest.goldfish` (shots `67*`, frames `anim/fish_*`), `goldfishMotion`.
- **Sideways** (every screen but the counter has a layout for the phone on its side, Dec 2026; the choices marked *guess* are Claude's, not the
  owner's): `ui/Sideways.kt`: `isSideways()` (the configuration's orientation) picks the layout inside each screen, built from
  the same pieces as upright. `Modifier.sidewaysRoom()` in `AppShell` keeps the screens clear of the camera and side navigation
  buttons (black beside the camera, `C.Paper` under the buttons) and puts a strip behind the clock, so panes don't deal with insets.
  Tabs: a rail down the left (`TabRail`). `HeaderBlock` is low, back beside the title; `pane = true` keeps its upright form as
  a `SIDE_PANE` (300 dp) down the left. *Guess*: what stays put is on the left, what scrolls on the right: Matches (record, tabs,
  period), match and legend pages, Cards (search and filters), deck page (art, tabs, views), card page (whole card). Adding
  cards: the tray is a panel down the right (`DeckTray(side = true)`: always full height, no handle, header in two rows).
  Sample hand: one row of four. Play, Log a match, Settings: two columns.
  **The counter is always upright** (owner, Dec 2026: "scoring is forced upright"; a sideways counter was built and removed):
  `KeepUpright()` in `Sideways.kt` locks the activity while the counter is on screen. It must not let go while the activity
  is being recreated (`isChangingConfigurations`), or a match started sideways would turn back and forth.
  Turning recreates the activity: anything open or typed is in `rememberSaveable` (or the view model).
  Tests: `AppTest.screensSideways` (shots `70*`), also on a 360×740 dp phone (`70s*`), and `counterStaysUpright`.
- **Decks in matches**: `Match.deck` is a snapshot of the deck when the match started (JSON field,
  old rows null; later edits don't rewrite history). Play / Log a match: with saved decks, the
  "Your deck" slot opens a deck picker (recent first, "Just a legend" for the old flow) and sets the
  legend (`legendNameOf`); without decks the old legend slot shows. Who goes first offers the deck's
  battlefields as one-tap tiles ("…" for any other). Decks tab rows show record, rate and last five;
  the deck page starts with its record (bar, going first/second, by opponent legend, latest matches);
  match review shows a deck chip that opens the deck. **No opponent names** (owner): the field is
  gone, the opponent is their legend (`nameOf(OPP)`), the Rivals tab is gone; old matches keep names.
- `stats/Stats.kt`: pure stats over finished matches.
- `data/Db.kt`: Room, one row per match with the match as JSON (new fields get defaults when old
  rows are read). The running match is a row with `finished = 0`, saved after every press, so it
  survives the app closing. A real schema change still needs a version bump and a migration
  (never destructive: it's the user's history).
- **Back** (`AppShell`): anything that opens over a screen closes itself with `OnBack` (not `BackHandler`: `OnBack` is off
  while its screen slides away). A screen sliding away takes no taps either (two quick taps on the arrow went back twice).
  Screens' saveable state (`rememberSaveable`, scroll positions) is kept while another screen or tab is open and
  forgotten when the screen leaves the stack. A deleted deck or match is taken off the whole stack
  (`MainViewModel.close`). At the table, back closes the dice, then the extras; with nothing open it leaves the app.
  `AppTest.back*`.
- **Backup** (Settings → Backup, `data/Backup.kt`): "Back up" writes every finished match, every deck and the collection (not the
  running match, nor settings) to one JSON file through Android's file picker and reads it back to check it; "Restore" reads
  one, says what it adds, and adds it in one transaction. `BackupFile`: `format`, a checksum over everything, unknown sections ignored, all or
  nothing (damaged, foreign and newer files are refused). **Raise `BackupFile.FORMAT` whenever `Match`, `Deck` or `Owned` store
  something new** (older apps would silently drop it) and keep reading the old ones: `test/resources/backup/` holds a
  format-1 file that must always open. `RestorePlan.of` (pure): restoring **only adds** what the phone lacks; a deck edited
  since comes back beside it as "Name (backup)"; ids are kept where free, so matches keep their deck.
  Owned cards: each printing gets the copies it's short of (the higher count wins), so restoring twice adds nothing.
- **Shared UI pieces** (use these, don't restyle per screen): `ui/Components.kt` (header block, chips,
  segmented control, text field, `BigButton`, match row, empty state); `ui/Menus.kt`: `DarkMenu` + `MenuRow` for
  ⋮ action menus, `PickerMenu` + `PickerItem` for picking a value (sorts), `Prompt` for every
  confirmation (abandon match, delete match, delete deck); `ui/CardViews.kt`: card pictures (`CardImage`,
  thumbs, `CardArt` cache), printed symbols, rules text, `BannedTag`, `PrintingCarousel`. Fixed colours
  live in `C` (`Theme.kt`): `C.Panel` for dark floating panels (menus, deck tray), `C.Stage` behind legend art.
- `ui/`: Compose, look **"Light"** (owner's pick after three rounds of mockups, Dec 2026; replaced the "bold blocks" with black bars):
  white paper (Graphite in the dark), no header blocks, hairlines instead of blocks, medium weights, sentence case, 16 dp margins; the
  legends' and cards' art brings the colour. Shared: `Modifier.block()` (a hairline card), `Label` (small text over a group). In the
  dark every strong fill (`C.Solid`) is the accent. Green `C.Green` #3FAE63 = you and wins, red `C.Red` #E2483A = opponent and losses
  (`C.Good/Bad` as text, `C.outcomeBadge` behind white letters). The counter (owner's pick "C", Dec 2026): each half
  shows the legend's art with a dark radial veil, strongest behind the score, white digits, no name
  label, and three round point buttons (flag = conquer, shield = hold, spark = ability; `RiftIcons.kt`): dark glass over the art
  **blurred** behind them (`softened`, drawn only inside the circles and following each button as it's pressed or fades: `PointGlass`),
  a 3 dp ring in the legend's first domain colour and the icon in a brighter tint of it, labels on a soft dark gradient. No −1 button and no pips under the
  score: a **side track** on the outer edge (design "C": slim bar in the legend's two domain
  colours, filling smoothly, with each point's icon floating beside it) shows how each point was
  scored (`GameRules.scoredKinds`); **tapping a filled cell removes that point** (`GameRules.removePoint`,
  undo: `restorePoint`), and **tapping a score takes a point off**. Nothing is written about it in the middle (owner removed
  "−1 · UNDO"); the undo arrow puts it back. Without art: dark background washed with the two
  domain colours; without domains: the seat colour. Text on coloured buttons picks dark/white by
  luminance. Raw art behind the score failed the readability check (32% of pixels under 3:1); keep
  the veil. `MainViewModel` holds navigation (tab + screen stack), the running match and actions.
  `AppGraph` is where tests swap the clock and the dice's random source.

## Product decisions

- No turn tracking (people forget to press it); only how long each game and match lasts.
- **Legends and decks are optional** (owner, Dec 2026, mockup approved): START is always ready; a filled slot
  shows × to clear it. A side without a legend is "You" / "Opponent" (`Match.myLabel`, `opponentName`,
  `opponentLabel`), played in its seat colour (green / red, like legends without art), a person tile as its
  avatar (`LegendAvatar("")`); history "vs Opponent"; stats group those matches as one faded, untappable
  "No legend" row, always last (`Stats.byMyLegend/byOppLegend` return it as legend ""), counted in every
  record. Logging a past match needs only valid results. `AppTest.aMatchWithoutLegends` (shots `60`–`65`).
- Who goes first is asked at the start of each game (loser of the previous game is suggested).
  **ROLL** (replaced "flip a coin"; owner's idea from Lotus's high roll, then "a real 3D d20"): each
  player's d20 is thrown in from their edge and rolls to a stop (`game/D20.kt`: icosahedron, opposite
  faces sum to 21, rigid-body throw with bounces, walls, rolling, settling flat), higher goes first,
  ties are thrown again (`game/Dice.kt`). **Fairness**: numbers are drawn first from `AppGraph.random`
  (SecureRandom in the app), then the free simulation is relabelled by one of the die's 60 symmetries so
  that number lands on top (the motion never decides the result). Drawn in `CounterScreen.drawD20`:
  orthographic camera straight above (owner: no perspective; height shows only in the shadow), drawn under
  the middle bar (which stays usable) and kept inside each half, faces lit and tinted across the legend's two domain colours, white outlined
  numbers (6. and 9.), soft shadow; the opponent's die faces them. Settled: winner's die grows, their
  half lights up (gradient of their colours, white glow, twinkling stars `Sparkles`), loser's die dims;
  one tap fades back to the board and starts the game. `DiceTest` checks geometry, fairness (chi² over
  100,000 rolls) and that every throw ends flat with the drawn number up; `AppTest.highRollFrames`
  records `anim/roll_*`. Rejected: tumbling digits with a glow (owner didn't like it), flat 2D d6.
- No rules nagging: the owner removed the "winning point by conquering?" check (players know the
  rules). **End of a match**: no card; the loser's half dims, the point buttons leave and "Save match" takes their place in your half. The
  undo arrow still works and takes the winning point back (owner: points get given by mistake), and **nothing may pop** when it does:
  everything on the counter that comes or goes fades. Between games of a best of 3 the card stays (result, who goes first, battlefields).
  Saving (also an abandoned match) shows Matches, where the match arrives (`MainViewModel.justSaved`); Play stays prefilled for a rematch.
- **Tabs**: Play · Matches · Cards · Decks · Settings. Matches holds the history and the stats
  (History · Legends · Against · Fields), all filtered by the same period chips. A screen opened on
  top slides in over the one behind (which eases back and dims), over the tab bar; going back reverses
  it (`screenTransition`). Tabs inside a screen slide across with a gliding accent underline (`tabSlide`).
- **Settings** (the last tab, or the counter's menu): "Background darkness" slider for the veil
  over legend art (`Veil.alphas`, `SettingsStore`, SharedPreferences). 0 = the veil that passed the
  readability check; it can only go darker. Default 0.35. "Light or dark": Phone (default) / Light /
  Dark (`ThemeMode`, applied in `MainActivity`). About shows only the version and the disclaimer
  (the owner didn't want signing-key details shown to users).
- **Middle seam** (`MiddleSeam`, Dec 2026, owner's pick "A" of three mockups; replaced the floating capsule, which got
  so wide with its undo message that it covered the XP handles): no box, a thin line on the seam with each player's
  time and game dots (best of 3, in their legend's first domain colour, filled per game won) facing them; undo and ⋮
  as bare icons beside it (44 dp to tap). The undo arrow, tapped, follows itself (owner):
  from its tail round the bend, a little past its place and back (`undoArrow`).
  `seamShade` darkens the art behind it, over the dice too (the winner's half turns bright), but stays under the
  score digits and XP handles. The dice roll under it. Point buttons carry their label underneath (Conquer · Hold · Ability).
- **Match menu** (the ⋮ in the middle; owner: the stock white dropdown looked off on the table): `MatchMenu`, a dark
  panel dropping into the owner's half, icon rows Draw game · Abandon match (red) · Settings.
  **Abandon** asks (`AbandonPrompt`, title + "n games finished"): SAVE MATCH keeps it (`MatchRules.abandon`:
  finished games stay, the game in progress and the rest of the format are "not played", `Match.abandoned`, JSON
  field) or DISCARD deletes it. An abandoned match has **no winner**: grey "–" block in history, "ABANDONED"
  header, hollow dots and "Not played" cards for the missing games; `Stats.record/form/bestRun` skip it, while its
  finished games still count in per-game stats (legends' games, battlefields).
- **Extras panel** (Lotus-style): a handle at each half's inner edge, at that player's left (the time and
  buttons hold the middle); drag it towards your edge (or tap) to open, back to close. Holds XP for now (`Game.xp`); a
  badge shows XP while closed. Buttons keep `BUTTON_EDGE_MARGIN` free at each half's outer edge for
  the home bar / camera.
- **Match review score chart** (`ScoreChart`): lanes per player, running score on a line coloured by
  the leader, lead changes outlined, breakdown by point kind, lead changes and longest run
  (`GameRules.chart/breakdown/longestRun`).
- **Battlefields**: each game stores the battlefield each player brought (`Game.battlefields`), picked
  (optional) on the "who goes first" card or later from the match review; stats per battlefield
  (counted per game) in Matches → Fields. Library from OpenRift via the same importer
  (`assets/battlefields/<id>.jpg` + `battlefields.json`, art = the band between the upside-down text
  and the name on the landscape card); no built-in list. Points are not tagged to battlefields.
- **Accent** (Settings → Accent, owner's pick "1", like X's display settings): a slice of the real app
  (match row, filter tokens) that recolours as you tap, eight pastel presets spread around
  the wheel (Butter default · Apricot · Blush · Orchid · Lavender · Periwinkle · Sky · Pearl; no red
  or green, those mean opponent/you; each tested: black text ≥ 9:1, on the black header ≥ 10:1), and
  "+" for a custom hue at the same pastel saturation/lightness (the slider shows only then). **No
  explanatory or warning text** (owner: users judge readability themselves; customisation is a last
  resort). Stored as ARGB in `SettingsStore`. `C.Accent` / `C.OnAccent` replace yellow everywhere
  (filter tokens, counts, tab underlines, lead-change outlines; in the dark also buttons and selections). Rejected: a plain
  row of saturated circles, named preview tiles, domain emblems, follow-my-legend, a slider with a
  readability check.
- **Dark palette** is Graphite (neutral grey: paper #121314, cards #1D1E20), owner's pick; the
  first warm dark felt yellowish. Black and slate variants were tried and dropped.
- **Dark mode** follows the phone unless set in Settings: colours are roles in `Theme.kt` (`C.Paper/Card/Ink/Muted/Line/
  Track/Soft/Solid/OnSolid/Header`), each with a light and a dark value; `C.Black`, green and red are fixed;
  the accent is the owner's pick. Use the roles in new UI, never `Color.White`/hex for surfaces or text.
  `AppDarkTest` reruns every UI flow in dark mode (screenshots `dark_*.png`).
- **System bars** (`MainActivity`): the clock and the navigation bar follow the app's theme; a screen with art or a dark stage under the
  clock asks for white icons with `StatusIcons.Wish` (deck page, sample hand, goldfish). The tab bar's height is consumed as an inset, so `imePadding()` on a tab's
  screen leaves the right room for the keyboard.
- Every screen that opens over the tabs leaves room for Android's three navigation buttons: `navigationBarsPadding()` inside a scrolling
  page, `NavRoom()` last in a lazy list. (Dec 2026, found on the emulator: the deck's + sat half under them.) Robolectric has no such bar.
- The counter and goldfishing are full screen (`ui/FullScreen.kt`): system bars hidden (swipe to show), art edge to edge. They're
  hidden again whenever the window gets the focus: Android 9 forgot it when the phone was turned (found on the emulator).
- Play tab icon: solid crossed swords with points, guards, grips and pommels (`RiftIcons.CrossedSwords`,
  owner's pick "1" after stick swords, d20, cards, shield and text-only tabs were tried), one even-odd path
  generated by `design/icon/play_swords.py` (the back sword is cut where the front one crosses).
  They cross low and steep (owner, Dec 2026: at 12, 9.9 and 40.5° from upright). The tab bar has no pill: the open tab is just darker.
- Next: deck versions. Deferred: XP/levels. Not wanted: 4-player boards, a rules
  engine. A separate desktop project ("Riftbound Table", play against Claude through the owner's
  Claude Code login) was handed off to its own session; it reuses `game/` from here.
- **Minimal UI copy** (owner's request): short one-line headers ("Play", "Settings"), no
  explanatory sentences under settings, one-line empty states, no "(optional)" labels, dialogs with a
  title and buttons only. The ★ on a player button marks who lost the last game, without a caption.
  Don't add explanations back.
- **Counter layout** is the owner's, made in the "Scoring layout" editor artifact
  (claude.ai/artifact/YcBpvMzscdAD2BFuJx8e8A; saved to its `layouts/latest` doc, read with
  ArtifactData; dp centres inside a 360x378 half, y from the middle bar): score 189 sp centred 36%
  down the half (`SCORE_SIZE`, `SCORE_CENTRE`), side track `top 22 / bottom BUTTON_EDGE_MARGIN+130 /
  end 17`, XP badge `start 16 / top 38` (moved from 36/20 to clear the middle). **Point buttons** (Dec 2026, owner's
  pick "C" of three distances: opponents' taps kept landing on the camera): 84 dp (was 78), `BUTTON_EDGE_MARGIN` 76 dp
  from the outer edge (was 58), side track bottom = that + 130 dp. On short phones `scoreFit` moves the score up and
  shrinks it so it never covers the buttons (`AppTest.pointButtonsOnASmallPhone`, 360×720 dp: every tap scores);
  on a Pixel 7 the owner's score position and size are unchanged. For layout changes, ask the
  owner to edit and save there, then read the doc.
- **Motion** (`Motion.kt`, all short; settled with the owner on a playable page, Dec 2026):
  **A match starts and leaves** (`TableMotion`): the counter is a layer over the screens; your half slides up from the bottom, the
  opponent's down from the top, they meet, then the seam snaps in by opacity. Leaving is the reverse. Opening the app mid-match shows it at once.
  Rejected: legend pictures growing or flying into place, icons flying to the side track.
  **Scoring**: the score rolls like a wheel (`RollingNumber`), the point's icon pops onto the side track with a burst ring, buttons squish
  (`squishWhenPressed`); a point taken off shrinks away and the ones above slide down (`TrackPoints`).
  **Screens**: a deeper one slides in over the one behind, tabs move a little towards the new tab (`screenTransition`), tabs inside a screen
  slide (`tabSlide`), pickers come up from the bottom (`Sheet`). **Cards**: a card's page grows out of the picture tapped and back into it
  (`ui/CardFlight.kt`, drawn by hand rather than with shared elements, which would lay out the whole app twice); filtering glides cards to their places
  (`animateItem`), a deck's views too (`DeckCards`, shared bounds). **Lists**: rows rise in when a page opens, not when it's gone back to
  (`rise`, `LocalArriving`); numbers roll or count up. A new theme or accent fades over the old one (`AppLook`).
  Frames to look at: `AppTest.tableAnimationFrames`, `cardAnimationFrames`, `pointPopAnimationFrames`, `screenAnimationFrames` →
  `app/screenshots/anim/` (paused `mainClock`).
- **App icon** (owner's pick "Royal Ruby", Nov 2026; replaced the golden rune, kept in `design/icon/rune/`):
  three fanned gold cards (owner's Houdini model: LoR-style chamfered frames, ruby in a setting at the top)
  with a glowing gold vortex on the centre card, rendered in Blender Cycles. The logo's caps are metal and only
  its side walls emit, so it glows without going flat; the bloom comes from the emission pass. Source, scene and
  how to re-render: `design/icon/cards/`. Adaptive icon: foreground = the render with its background
  (`mipmap-*/ic_launcher_foreground.webp`), the **whole fan inside the 66 dp safe circle** (checked under circle,
  squircle, rounded-square and teardrop masks), background `@color/icon_background` #060712 (the render's edge),
  monochrome = the vortex. README logo = the 72 dp viewport. Not the Riftbound logo: Riot's policy forbids using
  its logos/trademarks, so marks must be original (the vortex is an original design).
- No ads or tracking. Matches and decks stay on the phone; the app's only network use is OpenRift's
  card data and pictures (INTERNET permission, added for that). The camera is only for the scanner; frames are never kept or sent.

## Conventions

- Signing: `app/build.gradle.kts` signs debug and release with the key at `SIGNING_KEYSTORE_PATH`
  (alias `androiddebugkey`, password `android`, overridable with `SIGNING_KEY_ALIAS` /
  `SIGNING_PASSWORD`). CI decodes the `SIGNING_KEYSTORE` secret (base64) to a temp file and sets that
  path, then checks the APK's certificate SHA-256 is
  `f3a6406a295f2e5fd75a7706f49dbac721719c57164a3c0e5cf00684e4d84307` (fails otherwise). Writing the
  key to `~/.android/debug.keystore` was ignored on GitHub runners: don't go back to that. Never
  change the key, the applicationId or the signing setup; `versionCode` = `GITHUB_RUN_NUMBER` of
  the Build APK workflow (if it's ever renamed or recreated, add an offset).
- Releases: `.github/workflows/release.yml` (run from Actions, inputs tag/title/run_id) takes a Build
  APK run's artifact as is (no rebuild), checks the signing fingerprint and publishes a GitHub
  release with `RiftTracker-<tag>.apk`. The repo is public, so release downloads need no account.
- Develop on the branch the session names (or `main` for this repo); commit and push when done;
  don't open PRs unless asked. Prototypes the owner wants to see first go on a branch (GIFs before
  pushing to main). Branch deletion is blocked for Claude: tell the owner which branches to delete.
- `versionName` is bumped by hand for a release (1.4 now). CI builds only `main` (plus branches run by
  hand from the Actions tab), skips docs-only pushes and cancels a superseded run; artifacts: APK 7 days; screenshots
  and test report only when a build fails (3 / 7 days). This repo is public, so its Actions minutes and storage
  are free (billing shows a gross amount, billed $0); the owner's 0.5 GB included storage is used by their
  private repos. Still keep artifacts small (~70 GB of old screenshot bundles were deleted in Nov 2026). Make releases from a recent build (releases keep their own APK copies).
- Readability: import names instead of writing out `androidx.…` / `io.github.mustypit.…` inline.
