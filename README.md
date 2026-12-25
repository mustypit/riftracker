<p align="center"><img src="design/icon/logo.png" alt="RiftTracker" width="160"></p>

# RiftTracker

An unofficial Android companion for the Riftbound card game: count points at the table, keep every
match, browse the cards and build decks. Not affiliated with Riot Games.

- **At the table:** the phone lies between you, each half facing its player with the legend's art.
  Tap Conquer, Hold or Ability to score; first to 8, best of 1 or best of 3. Tap a score to take a
  point off, undo anything (the winning point too), see how each point was scored on the side track. A 3D d20 roll decides
  who goes first. The middle shows each player their games won and the time, the
  right way up for both. Battlefields and XP per game, and the screen stays on. Picking legends or a
  deck is optional: just press Start.
- **Matches and stats:** every match saved with a point-by-point chart. The Matches tab has your
  history plus win rates per legend you played, against each opposing legend and per battlefield,
  for all time or the last 30 or 7 days. Log matches played without the app.
- **Cards:** the whole card library with pictures, filters for domain, type, energy /
  power / might, tags, keywords, set, rarity and rules text (type "ion", "might 5+" or "draw" in the search
  box and tap the filter it offers)
  and banned cards marked. New cards and banlist changes
  arrive on their own: the app checks [OpenRift](https://openrift.app) when it opens. Every printing of
  a card (alternate arts, overnumbered, signed, promos) with its Cardmarket price, a price chart (7 days to all time) and a link to the shop.
- **Collection:** keep track of the cards you own, per printing, with how far each set is, what's missing and
  what it's all worth on Cardmarket. **Scan cards** with the camera (beta: it can miss cards): hold them in the frame one after another and
  they're recognised on the phone itself, then check the list and add them.
- **Decks:** build decks with the Riftbound rules checked as you go (copies, domains, signatures,
  runes, battlefields, banlist), with a sideboard and a maybeboard. While adding cards the deck stays in
  view in a tray, as a grid or in piles, grouped by type or by cost: tap or drag a card in, tap one in the tray for − / +, drag
  one out or onto another board, pull the tray up to fan the piles out, tap the champion to change it. View a deck as a list, a grid of
  every card, or stacked with counts; group by type or cost and sort by energy or name. Energy curve,
  power vs runes, and each battlefield with what it does. Import and export **deck codes** (the format
  Piltover Archive, Riftmana and other deck sites use) or plain card lists, and re-import a newer version of a deck from a code. Pick a deck when you start
  a match to track its record and games. Choose each card's art, see the deck's value on Cardmarket, and deal
  **sample hands** with the mulligan, then play them out: **goldfish** a deck turn by turn, dragging cards anywhere on a
  practice board, looking through the trash and exile and predicting from the deck, with the phone upright or on its side.
- **Backup:** save every match, deck and the cards you own to a file (Settings → Backup) and restore them on any phone. Restoring only
  adds what's missing; a damaged file is refused and changes nothing.
- The other screens work with the phone upright or on its side, and turning it keeps your place; scoring stays upright.
- Light and dark themes, your choice of accent colour, smooth animations.
- No ads, no account, no tracking: your matches, decks and collection stay on your phone, and the camera is
  only used by the scanner, which keeps and sends no pictures. The app goes online
  only to fetch card data, pictures and prices from OpenRift. (If your phone's own Google backup is on,
  Android includes them in it, like any app's data.)

## Install

Download the APK from the latest [release](https://github.com/mustypit/riftracker/releases) on your
phone and open it (allow installing from your browser when Android asks). Every new version installs
over the previous one and keeps your matches, decks and collection.

Newer test builds are on the **Actions** tab: open the latest **Build APK** run on `main` and
download the `rifttracker-apk` artifact (needs a GitHub account).

## Credits

- Card data, images and prices: [OpenRift](https://openrift.app)'s free Riftbound API, checked by the app
  and bundled weekly. Prices are Cardmarket's and belong to Cardmarket.
- Cardmarket logo: [Simple Icons](https://simpleicons.org) (CC0); Cardmarket is a trademark of its owner.
- Deck codes: [Piltover Archive's RiftboundDeckCodes](https://github.com/Piltover-Archive/RiftboundDeckCodes)
  format (Apache 2.0), ported to Kotlin.
- RiftTracker isn't endorsed by Riot Games and doesn't reflect the views or opinions of Riot Games
  or anyone officially involved in producing or managing Riot Games properties. Riot Games, Riftbound
  and all associated properties are trademarks or registered trademarks of Riot Games, Inc.

## Develop

Kotlin, Jetpack Compose and Room. See [CLAUDE.md](CLAUDE.md) for building and testing (JVM tests
with Robolectric screenshots; no emulator needed) and for how the app is put together.
