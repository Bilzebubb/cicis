---
name: Cicis
description: Offline personal-finance app for Indonesia, drawn as a Jabodetabek Commuter Line map.
colors:
  peron-navy: "#14213D"
  peron-navy-dark: "#3B5BA9"
  on-peron: "#FFFFFF"
  action-red: "#D7263D"
  action-red-container: "#FBE3E6"
  on-action-red-container: "#7A0F1F"
  signage-white: "#F5F6F8"
  section-white: "#FFFFFF"
  ink: "#14213D"
  ink-muted: "#5A6378"
  outline: "#8A90A0"
  rule-line: "#E4E7EC"
  surface-variant: "#E7E9EE"
  surface-highest: "#EEF0F3"
  primary-container: "#E3E7F0"
  night-bg: "#15171C"
  night-section: "#1D2026"
  night-container: "#22252C"
  night-ink: "#ECEEF2"
  night-ink-muted: "#A9AFBB"
  night-rule-line: "#2C3039"
  night-primary: "#B4C6F6"
  income-green: "#047857"
  income-green-night: "#34D399"
  warning-red: "#B91C1C"
  warning-red-night: "#F87171"
  caution-amber: "#B45309"
  caution-amber-night: "#FBBF24"
  line-blue: "#1B6FD8"
  line-pink: "#E0599B"
  line-green: "#1E9E5A"
  line-orange: "#F28C28"
  line-purple: "#7B4FC9"
  line-teal: "#0E9AA7"
  line-brown: "#8A5A2B"
  line-mustard: "#C9A100"
  line-magenta: "#B5179E"
  line-slate: "#5A6378"
typography:
  display:
    fontFamily: "Barlow Semi Condensed, sans-serif"
    fontSize: "36sp"
    fontWeight: 700
    lineHeight: "44sp"
    fontFeature: "tnum"
  headline:
    fontFamily: "Barlow Semi Condensed, sans-serif"
    fontSize: "24sp"
    fontWeight: 700
    lineHeight: "32sp"
    fontFeature: "tnum"
  title-large:
    fontFamily: "Barlow Semi Condensed, sans-serif"
    fontSize: "22sp"
    fontWeight: 600
    lineHeight: "28sp"
    fontFeature: "tnum"
  title:
    fontFamily: "Barlow, sans-serif"
    fontSize: "16sp"
    fontWeight: 600
    lineHeight: "24sp"
    letterSpacing: "0.15sp"
    fontFeature: "tnum"
  signage:
    fontFamily: "Barlow Semi Condensed, sans-serif"
    fontSize: "14sp"
    fontWeight: 700
    lineHeight: "20sp"
    letterSpacing: "1sp"
    fontFeature: "tnum"
  body:
    fontFamily: "Barlow, sans-serif"
    fontSize: "14sp"
    fontWeight: 400
    lineHeight: "20sp"
    letterSpacing: "0.25sp"
    fontFeature: "tnum"
  body-large:
    fontFamily: "Barlow, sans-serif"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "24sp"
    letterSpacing: "0.5sp"
    fontFeature: "tnum"
  label:
    fontFamily: "Barlow, sans-serif"
    fontSize: "12sp"
    fontWeight: 500
    lineHeight: "16sp"
    letterSpacing: "0.5sp"
    fontFeature: "tnum"
rounded:
  marker: "2dp"
  sm: "6dp"
  md: "10dp"
  lg: "14dp"
  station: "50%"
spacing:
  xs: "4dp"
  sm: "8dp"
  md: "12dp"
  lg: "16dp"
  gutter: "20dp"
  xl: "24dp"
  fab-clearance: "96dp"
components:
  top-bar:
    backgroundColor: "{colors.section-white}"
    textColor: "{colors.ink}"
    typography: "{typography.title-large}"
  balance-band:
    backgroundColor: "{colors.section-white}"
    textColor: "{colors.ink}"
    typography: "{typography.display}"
    padding: "4dp 20dp 24dp 20dp"
  fab-catat:
    backgroundColor: "{colors.action-red}"
    textColor: "{colors.on-peron}"
    typography: "{typography.signage}"
    rounded: "{rounded.lg}"
  nav-bar:
    backgroundColor: "{colors.section-white}"
    textColor: "{colors.ink-muted}"
    typography: "{typography.label}"
  nav-bar-active:
    textColor: "{colors.ink}"
  nav-marker:
    backgroundColor: "{colors.action-red}"
    rounded: "{rounded.marker}"
    width: "24dp"
    height: "3dp"
  kartu:
    backgroundColor: "{colors.section-white}"
    textColor: "{colors.ink}"
    rounded: "0dp"
    padding: "12dp 20dp"
  section-heading:
    textColor: "{colors.ink-muted}"
    typography: "{typography.signage}"
    padding: "20dp 0 4dp 0"
  item-transaksi:
    textColor: "{colors.ink}"
    typography: "{typography.title}"
    height: "64dp"
    padding: "10dp 12dp"
  segmented-active:
    backgroundColor: "{colors.peron-navy}"
    textColor: "{colors.on-peron}"
---

# Design System: Cicis

## Overview

**Creative North Star: "Peta Jalur KRL"**

Cicis is drawn as the signage of the Jabodetabek Commuter Line. Every wallet is a colored line and every transaction is a station on it. The shell is light: a white top bar and balance band in navy ink, on a cool off-white ground. White signage panels carry the content, and the line colors of the KRL map carry identity: wallets, categories and chart series. The thesis is a refusal of the grey Material card stack with letter avatars that every finance app ships.

The density is that of a station board read while walking: one tall condensed number, then flat full-bleed rows separated by hairlines, each row anchored on the left by a colored rail and a ring-shaped station dot. Hierarchy comes from type (condensed uppercase signage headings, tabular figures), never from stacked elevation. Red is scarce and has one job, the primary action and the active tab marker. Spending is written in neutral ink, income in green, and red-family color appears otherwise only as a warning.

The world works in both themes. At night the panels turn to a neutral charcoal (night-bg, night-section), not a blue-black, so the screen never reads muddy. The line colors and the action red stay the same in both themes.

**Key Characteristics:**
- Light shell: white top bar fused with the white balance band on Beranda, navy as ink rather than as a block.
- Flat full-width white sections with a 1dp bottom rule, no card stacks or shadows.
- Wallets and categories as KRL line colors; markers as hollow station rings, never letter avatars.
- Barlow Semi Condensed Bold for numbers and signage, Barlow for reading text, tabular figures everywhere.
- Action red reserved for "CATAT" and the active-tab marker.

## Colors

A signage palette: one deep navy ink, one cool off-white, one action red, and a ten-color line map for data.

### Primary
- **Platform-Board Navy** (peron-navy; night: peron-navy-dark, a clearer blue): the ink color in light theme and the fill of the selected segmented button. It is never used as a large block: the top bar and balance band are white.
- **On-Board White** (on-peron): text on the navy selected segment and on the red FAB.

### Secondary
- **Action Red** (action-red): the extended FAB "CATAT" and the 24x3dp marker under the active navigation label. Identical in light and dark. Its containers (action-red-container, on-action-red-container) exist in the Material scheme as tertiary roles.

### Tertiary: line palette
- **KRL Line Colors** (line-blue, line-pink, line-green, line-orange, line-purple, line-teal, line-brown, line-mustard, line-magenta, line-slate): wallet rails, station rings, wallet lines on Beranda and chart series. Popular wallets get a fixed line close to their brand (Tunai brown, GoPay teal, OVO purple, DANA/BCA/BRI blue, ShopeePay/BNI/SeaBank orange, Mandiri/Bank Jago mustard); every other wallet and every category takes a stable line by hashing its name.

### Semantic
- **Income Green** (income-green; night: income-green-night): positive amounts ("+Rp…") and the income bars of the monthly chart.
- **Warning Red** (warning-red; night: warning-red-night): negative wallet balances, budget overrun, destructive "Hapus", and the Material error role.
- **Caution Amber** (caution-amber; night: caution-amber-night): a budget at 80–100%.
- Each semantic color has a darker light-theme value and a lighter dark-theme value, chosen to keep text contrast at 4.5:1 or more.

### Neutral
- **Signage White** (signage-white; night: night-bg): screen background behind sections.
- **Section White** (section-white; night: night-section): the flat sections (Kartu, Jalur dompet panel, navigation bar).
- **Ink / Muted Ink** (ink, ink-muted; night: night-ink, night-ink-muted): primary text, spending amounts, secondary lines, signage headings.
- **Rule Line** (rule-line; night: night-rule-line): the hairline under every section, above the navigation bar, the empty track of a wallet line, and chart gridlines.
- **Outline, Surface Variant, Surface Highest, Primary Container** (outline, surface-variant, surface-highest, primary-container): Material scheme roles used by text fields, chips and dialogs.

### Named Rules
**The One Red Job Rule.** Action red appears only on the primary action ("CATAT") and the active-tab marker. Amounts are never red for being expenses; red-family color elsewhere means a warning (warning-red), not an action.

**The Neutral Ink Rule.** Spending is written in ink ("−Rp…"), income in green ("+Rp…"). Transfers, debts and balance adjustments are written in muted ink because they are neither.

**The Line Is Identity Rule.** A wallet's or category's color comes from the line palette and is the same on every screen. Do not pick colors per screen.

## Typography

**Display Font:** Barlow Semi Condensed, SemiBold and Bold (bundled TTF, OFL)
**Body Font:** Barlow, Regular to Bold (bundled TTF, OFL)

**Character:** Condensed grotesque signage over a plain, friendly grotesque for reading. Every style sets `tnum`, so rupiah figures line up and do not jump when they change.

### Hierarchy
- **Display** (Semi Condensed Bold, 36sp/44sp): the total balance in the band. Display Large/Medium share the face at the Material sizes.
- **Headline** (Semi Condensed Bold, 24sp/32sp): large figures in headers.
- **Title Large** (Semi Condensed SemiBold, 22sp/28sp): top-bar title, the Masuk/Keluar figures in the band.
- **Title** (Barlow SemiBold, 16sp/24sp): transaction category and amount, row titles, emphasized figures.
- **Signage** (Semi Condensed Bold, 14sp, 1sp tracking, uppercase): section headings ("JALUR DOMPET", "TRANSAKSI TERBARU"), headings inside sections, "CATAT", "SIMPAN". The top bar's month is uppercase with 0.5sp tracking.
- **Body** (Barlow Regular, 14sp/20sp; large 16sp/24sp): secondary lines ("Senin · GoPay · catatan"), dialog text; wallet names and balances use Body Large SemiBold.
- **Label** (Barlow Medium, 12sp/16sp): navigation labels (SemiBold when active), field labels, chart axis text.

### Named Rules
**The Tabular Figures Rule.** Every text style carries `tnum`. A new style that drops it breaks column alignment of amounts.

**The Signage Heading Rule.** Section headings are uppercase Semi Condensed Bold in muted ink with 1sp tracking, and they name the section ("Jalur dompet", "Akan datang (7 hari)"). They are headings, not decorative kickers above other headings.

## Layout

Single-column phone layout. Content sits on a 20dp horizontal gutter (gutter); sections run full-bleed and their contents take the gutter inside. Section headings sit 20dp below the previous block and 4dp above their content. Rows are at least 48dp tall (wallet lines) or 64dp (transactions), with 10dp vertical and 12dp horizontal text padding. Lists end with 96dp bottom padding (fab-clearance) so the FAB never covers the last row. The spacing rhythm is 4 / 8 / 12 / 16 / 20 / 24dp; 12dp is the default gap between form fields.

Beranda reads top to bottom: white balance band under the white top bar (4dp top, 24dp bottom padding, 16dp before Masuk/Keluar), the white "Jalur dompet" section, then the transaction list. The wallet name column is fixed at 92dp so every line starts at the same x.

The entry form is a full-screen dialog, not an AlertDialog: a white bar with close icon, title and "SIMPAN", then a scrolling column with a 20dp gutter. Horizontally scrolling chip rows run to the screen edges with the gutter as content padding, so they are not clipped. Text scales with the system font setting; nothing is set in fixed px.

## Elevation & Depth

Flat. No shadows on sections or rows; depth comes from tone (cool off-white background, white bars and sections) and 1dp rule lines. Material components that carry their own default elevation (the FAB, menus, dialogs, snackbar) keep it; nothing custom adds any.

### Named Rules
**The Flat Board Rule.** A content section is a full-width white panel with a bottom rule, never a raised or rounded card floating on the background.

## Shapes

Hard-edged panels and round stations. Sections have no radius. Material shapes are gently rounded for controls: small 6dp, medium 10dp, large 14dp (chips, fields, dialogs, FAB use these through the theme). The tab marker has a 2dp radius. The round forms are the line vocabulary: 6dp-thick strokes with round caps for wallet lines, hollow 3dp station rings, and circular PIN keys on the lock screen.

## Components

### Buttons
- **Primary ("CATAT"):** Material extended FAB in action red with white Add icon and "CATAT" in signage type (Semi Condensed Bold, 1sp). Shown only on Beranda and Transaksi.
- **Form save:** "SIMPAN" as a text button in the theme primary on the white bar, Material's disabled tone when disabled.
- **Text buttons:** "Lihat semua", "Kelola", "Tampilkan N dompet kosong" sit at the right of a heading or under a list, in the theme primary.
- **Destructive:** "Hapus" as a text button in warning red.

### Segmented control
- **Style:** Material segmented row ("Keluar", "Masuk", "Transfer"); the selected segment fills with navy and white text, with the default check icon removed.

### Chips
- **Style:** Material FilterChip for frequency and wallet choice. Wallet chips lead with an 8dp dot in the wallet's line color.

### Cards / Containers (Kartu)
- **Corner Style:** none.
- **Background:** section white (night-section at night).
- **Shadow Strategy:** none (see Elevation & Depth).
- **Border:** a single rule-line divider at the bottom.
- **Internal Padding:** 20dp horizontal, 12–16dp vertical.

### Inputs / Fields
- **Style:** Material OutlinedTextField with the theme's outline and shapes; amount fields use a "Rp " prefix and a number keyboard.
- **Supporting text:** explains the effect in plain Indonesian ("Sudah sesuai", "Dicatat penyesuaian …").

### Navigation
- **Top bar:** section white (night-section at night) with ink title and icons; status bar icons follow the theme. Month name in uppercase between prev/next arrows; "Bulan ini" appears only off the current month; overflow menu for backup, restore, settings.
- **Bottom bar:** four tabs (Beranda, Transaksi, Statistik, Anggaran) on section white with a rule line above. No Material pill: the active tab gets ink-colored icon and SemiBold label, plus a 24x3dp action-red marker under the label; inactive tabs are muted ink. Labels always show.

### Rel (signature: transaction rail)
A 32dp column at the left of every transaction row: a 6dp vertical line in the wallet's line color running the full row height, with a hollow station ring at its middle. The ring's radius grows with the amount on a fixed log scale (5dp at Rp5.000 or less, 14dp at Rp10 juta or more), so a big purchase is visibly a big station on any day. A transfer draws the upper half in the source wallet's color and the lower half in the destination's, with the ring in ink.

### Garis (signature: wallet line)
One row per wallet with a balance in "Jalur dompet": wallet name (92dp), then a 2dp rule-line track with a 6dp round-capped colored line whose length is the balance's share of the largest wallet (at least 6%), ending in a 6dp station ring; balance on the right, in warning red if negative. Tapping a row opens "Sesuaikan saldo". Zero-balance wallets are hidden behind a toggle.

### Station marker (Avatar)
Rows that name a category, wallet or person lead with an 18dp hollow ring (3dp stroke) in its line color inside a 40dp box. It replaces letter avatars.

### Charts
Monthly bars pair income green with ink-colored spending bars, 3dp corner radius, on four rule-line gridlines with a "maks Rp…" label. Category and series colors come from the line palette.

## Do's and Don'ts

### Do:
- **Do** keep the shell light: top bar, balance band and form bar are white panels with navy ink.
- **Do** give every wallet and category its line color from the palette via the shared lookup, and mark rows with a hollow station ring.
- **Do** build content as flat full-width white sections with a bottom rule and a 20dp gutter.
- **Do** set numbers in Barlow Semi Condensed with tabular figures, and write spending in ink, income in green ("+Rp…"), neutral moves in muted ink.
- **Do** name sections with uppercase Semi Condensed Bold signage headings in muted ink (1sp tracking).
- **Do** leave 96dp at the bottom of any list under the FAB.

### Don't:
- **Don't** use action red for anything but "CATAT" and the active-tab marker; don't color expenses red.
- **Don't** use letter avatars or filled icon circles as row markers; use the station ring.
- **Don't** stack raised or rounded Material cards on the background, or add shadows to sections.
- **Don't** bring back the Material pill indicator in the navigation bar.
- **Don't** drop `tnum` or swap in a system font for figures and signage.
- **Don't** paint bars or bands in navy, or tint the night theme blue-black; large dark blocks make the app read muddy (butek).
