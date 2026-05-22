# UI — Pages, Components, Theme

The app is a single-page conversational interface. One route, one screen. The visual style is **friendly warm** — teal accents on a cream background, soft rounded corners, generous whitespace. It should read as an approachable consumer health product, not a clinical hospital portal.

## Layout

```
┌───────────────────────────────────────────────────────────────┐
│  Header                                                       │
│   🤝  Know Your Cover                          🟢 PHI-safe    │
│       Your insurance, in plain English             session    │
├───────────────────────────────────────────────────────────────┤
│                                                               │
│                                                               │
│                    Chat thread (scrollable)                   │
│                                                               │
│      ┌─────────────────────────────────────────────────┐      │
│      │ Bot bubble + inline cards                       │      │
│      └─────────────────────────────────────────────────┘      │
│                  ┌──────────────────────────────────┐         │
│                  │ User bubble                      │         │
│                  └──────────────────────────────────┘         │
│      ┌ Quick reply chips (optional) ─────────────────┐        │
│      │  [ What's the sub-limit? ] [ Is pre-auth? ]   │        │
│      └────────────────────────────────────────────────┘       │
│                                                               │
├───────────────────────────────────────────────────────────────┤
│  Composer                                                     │
│  ┌──────────────────────────────────────────────┐ ┌───────┐  │
│  │  Type your Member ID or a question…          │ │ Send  │  │
│  └──────────────────────────────────────────────┘ └───────┘  │
├───────────────────────────────────────────────────────────────┤
│  Footer                                                       │
│   Informational only. Verify with your insurer before         │
│   treatment decisions.                                        │
└───────────────────────────────────────────────────────────────┘
```

## Pages

There is only one page (`App.tsx`) — a chat interface. Modals overlay the page; cards render inline in the chat thread.

| Route | Component | Purpose |
|---|---|---|
| `/` | `App` | The whole experience. |

## Components

### Layout

#### `Header.tsx`
- Left: handshake emoji + brand text "Know Your Cover" + subtitle "Your insurance, in plain English".
- Right: green pill badge "PHI-safe session" with a small dot indicator. Clicking it opens a small tooltip explaining what PHI-safe means.
- Sticky to the top, slight cream-on-teal divider below.

#### `Footer.tsx`
- One line of muted teal text: "Informational only. Verify with your insurer before treatment decisions."
- Sticky to the bottom.

### Chat

#### `ChatThread.tsx`
- Scrolling vertical list of `ChatMessage` items.
- Auto-scrolls to bottom on new messages (cancellable if the user has scrolled up).
- Renders the `QuickReplyChips` row beneath the most recent bot message only.

#### `ChatMessage.tsx`
- Two visual variants: `user` (right-aligned teal-tinted bubble, cream text) and `bot` (left-aligned cream bubble, deep-teal text).
- Bot variant can render inline cards directly under its text content.
- Streaming variant: shows the `TypingIndicator` until first token arrives.

#### `ChatComposer.tsx`
- Textarea (1 line default, grows to 3) with `Send` button on the right.
- Enter sends; Shift+Enter inserts a newline.
- Disabled while a stream is in progress, re-enabled on `done` or `error`.
- Initial placeholder: "Enter your Member ID, like MID-ACTIVE-001, or ask anything."

#### `QuickReplyChips.tsx` (N1 — nice-to-have, cuttable)
- Horizontal row of small rounded pill buttons.
- Tapping a chip submits its text as a user message.
- Auto-clears when the next user turn fires.

#### `TypingIndicator.tsx`
- Three dots, animated, in muted teal. Replaces the bubble content until the first streamed token arrives.

### Cards (rendered inline inside a bot message)

#### `PolicySummaryCard.tsx`
- Header strip: insurer logo placeholder (initials in a teal circle), plan name, status pill (Active / Near-expiry / Expired colour-coded).
- Body grid (2 columns):
  - Sum Insured — large INR amount with lakhs annotation.
  - Validity — start → end with the days-remaining-or-elapsed beneath.
  - Premium — annual INR.
  - Network — "10,000+ cashless hospitals" style.
- Covered categories: row of small chips ("Hospitalisation", "Day-care", "Ambulance", "Maternity").
- Masked Member ID at the very bottom in tiny muted text: `MID-•••-001`.

#### `CoverageBadgeCard.tsx`
- Top: large pill badge — green "Covered" or red "Not Covered".
- Treatment name as the card title.
- Field rows (label : value):
  - Sub-limit — INR or "Up to full sum insured".
  - Pre-authorisation — Yes (with lead-time) or Not required.
  - Waiting period — "Cleared" or "X months remaining".
  - Network — "Cashless at network" / "Out-of-network reimbursable" / "Network only".
- Two small footnote lines: in-network note (green-tinted) and out-of-network note (amber-tinted).

#### `RenewalAlertCard.tsx`
- Top urgency banner: colour-coded by urgency level.
  - `HIGH` (already expired or <7 days): amber-orange banner with warning icon.
  - `MEDIUM` (8–30 days): soft amber banner.
- Title: "Your policy expires in 14 days" or "Your policy expired 21 days ago".
- "What you'll lose" bullet list.
- "Renew in 3 steps" numbered list.
- Grace period chip if applicable.
- CTA button (visual only — opens the mock renewal portal URL in a new tab).

#### `PlanCard.tsx`
- Compact tile used inside `PlanComparisonView` or stacked on small screens.
- Insurer + plan name + rank badge (#1, #2, #3).
- Premium (large INR).
- Sum insured.
- 2–3 key features as bullets.
- One-line justification in italics.

#### `PlanComparisonView.tsx`
- Three columns side-by-side, equal width.
- Each column is a `PlanCard` with consistent row heights for easy comparison.
- Top of each column: rank ribbon, premium, sum insured.
- Middle: features as parallel bullets (so eyes scan across).
- Bottom: per-plan justification.
- Below the table: a single "Email me a summary" CTA button.

#### `NotFoundCard.tsx`
- Friendly tone, no alarm colours.
- "We couldn't find a policy for that Member ID."
- Support phone + email.
- Secondary CTA: "Recommend me a plan instead" — submits the recommender intent on click.

### Modals

#### `EmailSummaryModal.tsx`
- shadcn `Dialog`. Centred, ~720px wide.
- Header: "Session summary".
- Email input field with validation.
- Live HTML preview of the rendered summary in an iframe with `sandbox` attributes.
- Toggle: "Show plain text" reveals the plain-text version in a `<pre>` block.
- Primary button: "Send" — fires the simulated POST, then shows a green "Sent to patient@example.com" toast and closes after 1.5s.
- Footer note: "Preview only. No email is actually sent in this demo."

## Theme — colour tokens

The palette is named in `theme/palette.ts` and mirrored in `tailwind.config.ts` as Tailwind CSS variables.

| Token | Hex | Use |
|---|---|---|
| `cream-50` | `#FBF7EE` | Page background. |
| `cream-100` | `#F4ECDB` | Bot bubble background. |
| `cream-200` | `#E9DEC4` | Subtle dividers, card headers. |
| `teal-50` | `#E6F4F1` | Hover states, light pills. |
| `teal-300` | `#7FBFB0` | Accent borders, badges. |
| `teal-500` | `#2E8B7A` | Primary brand, buttons, links. |
| `teal-700` | `#1F5F54` | Primary text on cream, header text. |
| `teal-900` | `#0E332D` | Strongest emphasis. |
| `coral-400` | `#E8826F` | Not-Covered badge background. |
| `coral-600` | `#B85844` | Not-Covered badge text. |
| `mint-300` | `#A8D8C4` | Covered badge background. |
| `mint-700` | `#2F7558` | Covered badge text. |
| `amber-300` | `#F1C97B` | Medium-urgency renewal banner. |
| `amber-500` | `#D89A3F` | High-urgency renewal banner. |
| `slate-500` | `#7A7268` | Body text, secondary. |
| `slate-700` | `#4A453E` | Body text, primary. |

Status pill colours:
- ACTIVE → mint background, deep-teal text.
- NEAR_EXPIRY → amber-300 background, amber-700 text.
- EXPIRED → coral-400 background, coral-700 text.

## Typography

| Use | Family | Weight | Size |
|---|---|---|---|
| Brand / header title | Plus Jakarta Sans | 700 | 20px |
| Card titles | Plus Jakarta Sans | 600 | 16px |
| Body / chat | Inter | 400 | 15px |
| Numbers (INR amounts) | Plus Jakarta Sans | 600 | 22px in cards, 15px inline |
| Muted footnote | Inter | 400 | 12px |

Both fonts loaded from Google Fonts in `index.html`.

## Spacing & shape

- Base unit: 4px (`tailwind`'s default scale).
- Bubble padding: `px-4 py-3`.
- Card padding: `p-5`.
- Border radius: `rounded-2xl` for cards, `rounded-xl` for bubbles, `rounded-full` for chips/pills.
- Card shadow: `shadow-[0_1px_2px_rgba(31,95,84,0.08),0_4px_12px_rgba(31,95,84,0.06)]` — a soft teal-tinted depth.

## Motion

Kept minimal so we don't burn time:
- Typing indicator: 3-dot pulse, 1.4s loop.
- Card mount: 200ms fade + 8px translate-up.
- Toast: 300ms slide-in from bottom-right.
- No motion library required; CSS transitions are enough.

## Responsive behaviour

The PoC is demoed on a laptop. We don't optimise for mobile, but at viewport widths under 720px:
- `PlanComparisonView` collapses to a single column of stacked `PlanCard` items.
- Header subtitle wraps under the brand.
- Composer textarea spans full width.

## Accessibility minimums

- Colour contrast verified at WCAG AA for all text/background pairs in the palette table above.
- Buttons are real `<button>` elements with focus rings (teal-500 outline).
- The PHI-safe badge has an `aria-label="PHI-safe session indicator"` and the tooltip is reachable by keyboard.
- The chat thread has `role="log"` and `aria-live="polite"` so streaming agent text is announced incrementally.
- The `Send` button is disabled when the input is empty (no JS-only submit).
