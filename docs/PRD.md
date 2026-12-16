# Dokandar product requirements (MVP)

Exported 16 Dec 2026 from the living doc: https://claude.ai/artifact/58QHX2aitYZwo1BWHbnFvD

## Summary and goals

Dokandar is a free, offline Android app that replaces a shopkeeper's paper বাকির খাতা. The MVP covers three books, party dues, the cashbox and stock, in Bangla, on cheap phones, with no account, no server and no fees.

**Problem.** Small shops in Bangladesh track credit in paper notebooks. Notebooks get lost, totals are added by hand, and customers dispute what they owe. Existing apps solve this but put features behind subscriptions and paid SMS.

**Product.** A native Kotlin app with four tabs: খাতা (customer and supplier dues), ক্যাশবক্স (daily cash), স্টক (stock) and মেন্যু (settings and backup). Every entry saves on the phone instantly; a daily backup goes to the owner's own Google Drive.

| # | Goal | How we know |
| --- | --- | --- |
| G1 | Record any due in under 10 seconds | Home → party → entry → saved in 3 taps plus typing |
| G2 | Totals are always right | Balances computed from entries; zero mismatches against the paper khata in a 2-week shop pilot |
| G3 | Works with no internet | Every MVP feature except Drive backup works in airplane mode |
| G4 | Data is never lost | Daily automatic backup; a restore on a second phone reproduces every total |
| G5 | Free to use and free to run | No subscription, no paid features, no server cost |

**Not in the MVP:** reports beyond the party statement, more than one business, group reminders, due dates, cash count, profit, staff accounts, cloud sync, payments or wallets, and iOS. Scope lists them with their phase.

## Users

The primary user is the shop owner, recording entries at the counter while serving customers. A family member or helper sometimes uses the owner's phone.

These personas are illustrative, built from the screenshots and common shop patterns, not from user research.

| Persona | Shop | Phone and skills | Needs most |
| --- | --- | --- | --- |
| Sojib, 34 | Mudi shop; about 80 credit customers and 6 suppliers | 3 GB Android; uses WhatsApp and bKash daily | Fast due entries, WhatsApp reminders |
| Rahima, 46 | Pharmacy; buys from 10 companies on credit | Older 2 GB phone, large text, reads Bangla only | Supplier payables, simple screens, Bangla digits |
| Faruk, 28 | Rice and pulses wholesale | Mid-range phone, comfortable with apps | Stock in bags with value, cash at closing time |

**Design constraints these users create**

- **Bangla first.** Bangla text and digits by default; English is a setting.
- **Busy counter.** One-handed use, big buttons, few fields, a number keypad that opens by itself.
- **Interruptions.** A half-filled form survives switching to another app and back.
- **Shared phone.** Amounts can be hidden with one tap, and the app can be locked.
- **Patchy, costly internet.** Nothing waits on the network; backups are small.

## MVP scope

The MVP is the 21 Phase 1 features from the overview report: 17 Must and 4 Should. A Should feature may slip to the first update without blocking release. Light and dark mode are required on every screen.

| ID | Feature | Module | Screens | Priority |
| --- | --- | --- | --- | --- |
| F01 | Add, edit and delete customers and suppliers | খাতা | S05 | Must |
| F02 | Add a party from the phonebook | খাতা | S05 | Should |
| F03 | দিলাম / পেলাম entries with note, date and photo | খাতা | S07 | Must |
| F04 | Running balance per party; মোট পাবো and মোট দেবো | খাতা | S04, S06 | Must |
| F05 | Search, filter and sort parties | খাতা | S04 | Must |
| F06 | Edit and delete entries, edit history, recycle bin | খাতা | S06, S07, S20 | Must |
| F07 | Party statement as PDF | খাতা | S09 | Must |
| F08 | Share an entry receipt | খাতা | S08 | Must |
| F09 | Single তাগাদা (payment reminder) message | খাতা | S06 | Should |
| F10 | Cash sale, cash purchase, expense | ক্যাশবক্স | S10, S11 | Must |
| F11 | Owner in and owner out, low-cash prompt | ক্যাশবক্স | S11, S12 | Must |
| F12 | Cash from party entries (dues collected, payments) | ক্যাশবক্স | S10 | Must |
| F13 | Daily cash summary with date switcher and opening cash | ক্যাশবক্স | S10 | Must |
| F14 | Hide amounts | All tabs | S04, S10, S13 | Should |
| F15 | Products with units, including custom units | স্টক | S14 | Must |
| F16 | Stock in and stock out, product ledger | স্টক | S15, S16 | Must |
| F17 | Stock value at average cost | স্টক | S13, S15 | Must |
| F18 | Backup to Google Drive and to a file; restore | মেন্যু | S01, S18 | Must |
| F19 | App lock with PIN or fingerprint | মেন্যু | S19 | Should |
| F20 | Bangla and English, Bangla digits, light and dark theme | মেন্যু | S01, S17 | Must |
| F21 | Shop profile (name, address, phone, bKash/Nagad number) on receipts and PDFs | মেন্যু | S02, S17 | Must |

**After the MVP**

- **Phase 2:** five reports and Excel export, multiple businesses, group তাগাদা, due dates and alerts, cash count (ক্যাশবক্স মিলাই), expense categories, sale price and profit, a stock বেচা that records a customer due, a cash/credit switch on party entries, low-stock alerts, business notes.
- **Phase 3:** shop QR code, barcode scanning, sync across phones, staff accounts, customer statement link.

## Screens

The MVP has 20 screens. Their IDs are shared by the design system, the tech spec and the build plan. The navigation map in the overview report shows how the four tabs connect.

| ID | Screen | Contents | Features |
| --- | --- | --- | --- |
| S01 | Welcome | App name, language choice (বাংলা / English), start button, "ব্যাকআপ থেকে ফিরিয়ে আনুন" | F18, F20 |
| S02 | Shop setup | Shop name (required), phone (optional) | F21 |
| S03 | খাতা home, empty | Hero header with shop name, illustration, one-line instruction, add button | F01 |
| S04 | খাতা home | Hero header, eye toggle, totals card (মোট পাবো / মোট দেবো), search, chips (সব / কাস্টমার / সাপ্লায়ার), sort, counts, party rows, add button | F04, F05, F14 |
| S05 | Add / edit party | Customer/supplier toggle, phonebook button, name, phone, opening due with date, photo | F01, F02 |
| S06 | Party ledger | Balance header, call / WhatsApp / তাগাদা actions, entries with running balance, দিলাম and পেলাম buttons; menu: statement, edit, delete | F03, F04, F06, F09 |
| S07 | Add / edit entry | দিলাম and পেলাম amount fields, calculator keypad, note, date, photo | F03, F06 |
| S08 | Entry saved | Receipt (previous balance, gave, got, current balance), share via WhatsApp, SMS, others | F08 |
| S09 | Statement | PDF preview of the whole ledger, share, print | F07 |
| S10 | ক্যাশবক্স | Date switcher, cash in hand, today's sale, money-in and money-out rows, eye toggle, add button | F10, F12, F13, F14 |
| S11 | Cash entry | Type chips, amount with keypad, note, date | F10, F11 |
| S12 | Low-cash prompt | Dialog asking if the owner added the shortfall | F11 |
| S13 | স্টক home | Total stock value card, search, product rows (quantity, unit, value), add button | F15, F17 |
| S14 | Add / edit product | Name, unit picker with custom unit, optional opening stock | F15 |
| S15 | Product ledger | Stock and value header, moves with running stock, কেনা and বেচা buttons | F16, F17 |
| S16 | Stock in / out | Quantity with unit, total cost (stock in only), note, date | F16 |
| S17 | মেন্যু | Shop card; shop profile, backup, app lock, language, theme, recycle bin, help, about | F18–F21 |
| S18 | Backup and restore | Last backup, back up now, auto backup, Google account, save to file, restore | F18 |
| S19 | App lock | Set PIN, fingerprint switch; unlock screen | F19 |
| S20 | Recycle bin | Deleted parties, entries and products with days left and restore | F06 |

## User stories: onboarding and খাতা

Each story lists its acceptance criteria as checkboxes. Tick them as the build passes each one; a feature is done when all its boxes are ticked.

**US-01 First launch (F20, F21).** As a new shopkeeper, I want to start without an account, so I can use the app within a minute.

- [ ] S01 opens with বাংলা selected; choosing English switches every label immediately.
- [ ] S02 requires a shop name of 1–60 characters; the button stays disabled until it is filled.
- [ ] The phone is optional; if entered, it must be 11 digits starting with 01.
- [ ] Onboarding needs no sign-in, no OTP and no internet, and ends on S03.

**US-02 Add a party (F01).** As a shopkeeper, I want to add a customer or supplier with their old due, so my paper khata moves into the app.

- [ ] The add button on S03 and S04 opens S05 with কাস্টমার selected.
- [ ] Name is required (1–60 characters); the confirm button stays disabled until it is filled.
- [ ] Phone is optional. Spaces, dashes, +880 or 880 prefixes and Bangla digits are accepted and saved as 01XXXXXXXXX.
- [ ] The opening-due field appears after a name is typed. Its date defaults to today and can be moved back but not forward.
- [ ] Opening due has direction chips, আমি পাবো and আমি দেবো, preset by R-P2 and changeable. It shows as the first ledger row, শুরু.
- [ ] A phone number already used by another party shows a warning with a link to that party; saving is still allowed.
- [ ] Saving opens S06 for the new party.

**US-03 Add from phonebook (F02).** As a shopkeeper, I want to pick a contact, so I don't type names and numbers.

- [ ] ফোনবুক থেকে যোগ করি opens the system contact picker without asking for contacts permission.
- [ ] The picked contact fills name and phone, and both stay editable.

**US-04 Find a party (F04, F05).** As a shopkeeper, I want to find anyone in seconds and see who owes what.

- [ ] S04 shows মোট পাবো and মোট দেবো (R-P3) and counts such as "কাস্টমার ১২ / সাপ্লায়ার ৩".
- [ ] Search matches name or phone as the user types, with Bangla or English digits.
- [ ] Chips filter by সব, কাস্টমার or সাপ্লায়ার. Sort options: last activity (default), highest amount, name.
- [ ] Each row shows an initials avatar, name, type, time of last entry, and the balance with its word (পাবো or দেবো) and colour. A zero balance shows ০ in muted text.
- [ ] A list of 1,000 parties scrolls without visible stutter on a 2 GB phone.

**US-05 Record an entry (F03).** As a shopkeeper, I want to note what I gave and got in a few taps, so the counter keeps moving.

- [ ] On S06, দিলাম and পেলাম open S07 with that field focused and the keypad open.
- [ ] For suppliers, the got field reads পেলাম/কেনা.
- [ ] Both amounts may be filled in one entry; at least one must be above zero, and each is within R-L1.
- [ ] The in-app keypad uses Bangla digits, supports + − × ÷, and shows the result (120×5 = 600) and a live balance preview (আগে → এখন) before saving.
- [ ] Note (up to 200 characters), date (today by default; past allowed, future not) and one photo are optional.
- [ ] Saving takes under 300 ms and opens S08. A supplier payment that would push cash below zero first shows S12 (R-C4).

**US-06 Share the receipt (F08).** As a shopkeeper, I want to send proof of the entry, so the customer trusts my khata.

- [ ] S08 shows shop name, party, date and time, previous balance, gave, got and current balance.
- [ ] WhatsApp opens a chat with the party's number and the receipt text filled in (copy section). SMS opens the SMS app the same way.
- [ ] অন্যান্য opens the share sheet with the receipt as an image.
- [ ] With no phone saved, the WhatsApp and SMS buttons show "ফোন নম্বর যোগ করুন" and open the party form.
- [ ] If WhatsApp is not installed, its button opens the share sheet instead.

**US-07 Read a ledger (F04).** As a shopkeeper, I want each party's full history, so I can settle disputes.

- [ ] S06 lists entries newest first with date, time, note, photo icon, দিলাম and পেলাম, and the running balance after each (R-P4).
- [ ] The header shows the balance with its word and "শেষ লেনদেন ২ দিন আগে"; a zero balance reads "হিসাব মিটে গেছে".
- [ ] Totals of দিলাম and পেলাম appear at the bottom; a call button shows when a phone is saved.

**US-08 Edit or delete an entry (F06).** As a shopkeeper, I want to fix mistakes without losing trust.

- [ ] Tapping an entry opens it in S07; after saving, every balance and total updates.
- [ ] Edited entries carry an "এডিট করা" tag; tapping it shows the earlier values and when they changed (R-D3).
- [ ] Delete asks for confirmation, moves the entry to the recycle bin (R-D2) and shows আনডু for 5 seconds.

**US-09 Delete a party (F01, F06).** As a shopkeeper, I want to remove old parties safely.

- [ ] The confirmation shows the party's balance if it is not zero.
- [ ] A deleted party and its entries leave every total until restored from S20.

**US-10 Statement PDF (F07).** As a shopkeeper, I want a printable statement, so a customer sees every entry.

- [ ] S09 shows a PDF with the shop profile, party name and phone, all entries with running balance, totals and the date it was made. It is always white A4 paper, even in dark mode.
- [ ] Bangla joined letters (ক্ষ, স্ট, ন্ত) render correctly.
- [ ] Share opens the share sheet with the PDF; print opens the Android print dialog.
- [ ] A 500-entry statement is ready in under 3 seconds.

**US-11 Payment reminder (F09).** As a shopkeeper, I want to ask politely for dues in one tap.

- [ ] তাগাদা shows on S06 only when the balance is পাবো.
- [ ] It opens WhatsApp or SMS with the reminder template, which the owner can edit before sending.
- [ ] If the shop profile has a bKash or Nagad number, the message includes it.

## User stories: ক্যাশবক্স

**US-12 Set opening cash (F13).** As a shopkeeper, I want to tell the app what is in the drawer today, so its cash figure starts right.

- [ ] The first time S10 opens, it asks "আজ ক্যাশবক্সে কত টাকা আছে?" with the keypad; ৳0 is allowed.
- [ ] The answer is saved as an opening-cash entry (R-C5) and can be edited later from the money-in list.

**US-13 See a day's cash (F12, F13).** As a shopkeeper, I want to see how much cash should be in the drawer, so I spot losses the same day.

- [ ] S10 shows, for the selected date: ক্যাশে আছে (cash in hand, R-C1), আজকের বেচা (R-C3), total in and total out.
- [ ] Money-in rows: ক্যাশ বেচা, বাকি আদায়, মালিক দিল. Money-out rows: ক্যাশ কেনা, খরচ, পেমেন্ট দেয়া, মালিক নিল.
- [ ] বাকি আদায় and পেমেন্ট দেয়া fill themselves from party entries (R-C2). They are edited from the party ledger, and their rows say so.
- [ ] The date switcher (◀ আজ ▶) moves one day; tapping the date opens a calendar; future dates are disabled.
- [ ] Tapping a row lists that day's entries of that type; each opens for editing.
- [ ] Reproduces the screenshot day: মালিক দিল 1,000 + ক্যাশ বেচা 800 − পেমেন্ট দেয়া 1,000 = ক্যাশে আছে 800.

**US-14 Add a cash entry (F10, F11).** As a shopkeeper, I want to record cash sales, purchases, expenses and my own money.

- [ ] The add button on S10 opens S11 with type chips: ক্যাশ বেচা (default), ক্যাশ কেনা, খরচ, মালিক দিল, মালিক নিল.
- [ ] The amount uses the same calculator keypad as S07. The note is optional. The date defaults to the date shown on S10.
- [ ] Saving returns to S10 with the totals updated.

**US-15 Low-cash prompt (F11).** As a shopkeeper, I want the app to notice when I paid from my own pocket, so cash never shows an impossible figure.

- [ ] When a cash purchase, expense, owner-out or supplier দিলাম would make cash in hand below zero on its date, S12 appears before saving (R-C4).
- [ ] "হ্যাঁ, মালিক দিল" saves a মালিক দিল entry for exactly the shortfall, then the original entry.
- [ ] "না, তবুও সেভ করুন" saves only the original entry, and cash in hand shows below zero in the negative colour.
- [ ] Back or a tap outside cancels and returns to the form with nothing saved.

**US-16 Hide amounts (F14).** As a shopkeeper, I want to hide figures when customers can see my screen.

- [ ] The eye button on S04, S10 and S13 replaces every amount with "৳ ••••".
- [ ] The choice applies to all tabs and lasts until the app is closed.

## User stories: স্টক

**US-17 Add a product (F15).** As a shopkeeper, I want to list my goods with the units I sell them in.

- [ ] S14 needs a name (1–60 characters) and a unit.
- [ ] Built-in units: কেজি, গ্রাম, লিটার, পিস, টি, ডজন, বস্তা, কার্টন, প্যাকেট, সেট, বক্স, মিটার, ফুট. "নতুন ইউনিট" adds a custom unit, which then appears for every product.
- [ ] A product with the same name and unit as an existing one shows a warning; saving is still allowed.
- [ ] Optional opening stock (quantity and total cost) is saved as the first stock-in.

**US-18 Stock in (F16, F17).** As a shopkeeper, I want to record goods I bought, so I know what I hold and what it cost.

- [ ] কেনা on S15 opens S16 with quantity, total cost (required, above zero), note and date.
- [ ] Quantity allows up to 3 decimal places (2.5 কেজি) and shows the unit beside the field.
- [ ] Average cost updates by R-S1. Reproduces the screenshots: 20 বস্তা for ৳1,200 gives ৳60 per bag and a value of ৳1,200.

**US-19 Stock out (F16, F17).** As a shopkeeper, I want to record goods that left the shop.

- [ ] বেচা on S15 opens S16 with quantity, note and date; there is no price in the MVP.
- [ ] A quantity above the stock on that date is blocked with "স্টকে আছে ১০ বস্তা" (R-S6).
- [ ] Stock value drops by quantity × average cost (R-S2). Selling 10 of the 20 bags leaves 10 bags worth ৳600.

**US-20 See stock (F16, F17).** As a shopkeeper, I want my total stock value and each product's history.

- [ ] S13 shows মোট স্টক মূল্য and rows with quantity, unit and value; search by name.
- [ ] Products with zero stock show "স্টক শেষ" in muted text with an attention dot.
- [ ] S15 lists moves newest first with date, কেনা or বেচা quantity, cost for purchases, and stock balance after each move.
- [ ] Moves can be edited or deleted like party entries. Average cost and every later balance recompute (R-S4); a change that would make stock negative later is blocked.

## User stories: settings, backup and security

**US-21 Shop profile (F21).** As a shopkeeper, I want my shop details on everything I send.

- [ ] S17 → দোকানের তথ্য edits shop name, address, phone, bKash/Nagad number and logo.
- [ ] Receipts, statements and reminders use the current profile.

**US-22 Back up to Google Drive (F18).** As a shopkeeper, I want my khata saved somewhere safe without thinking about it.

- [ ] Backup is off until the owner signs in with Google on S18. Sign-in asks only for the app's own hidden Drive folder, not the whole Drive.
- [ ] Once on, a backup runs every day in the background and retries when the network returns. A "শুধু Wi-Fi থাকলে" switch limits it to Wi-Fi.
- [ ] Each backup is one file holding the database and photos; the last 7 are kept.
- [ ] S18 and the menu show "শেষ ব্যাকআপ: আজ ৯:১০ PM".
- [ ] After 3 days without a backup (or with backup never turned on and 20 entries saved), the menu shows an attention dot and S04 shows a gold banner.
- [ ] এখনই ব্যাকআপ runs at once and shows progress and the result.

**US-23 Back up to a file (F18).** As a shopkeeper without Google, I want a copy on my phone or memory card.

- [ ] ফাইলে সেভ writes the same backup file through the system file picker.

**US-24 Restore (F18).** As a shopkeeper with a new phone, I want everything back exactly.

- [ ] S01 and S18 offer restore from Drive or from a file.
- [ ] Before restoring, the app shows the backup date, shop name and counts of parties, entries and products.
- [ ] Restore needs a second confirmation, and first saves a safety backup of the current data.
- [ ] After restore, every balance, cash figure and stock value matches the source phone.
- [ ] A backup from a newer app version is refused with "অ্যাপ আপডেট করুন".

**US-25 App lock (F19).** As a shopkeeper who shares a phone, I want my khata locked.

- [ ] S19 sets a 4-digit PIN, entered twice. Fingerprint can be switched on where the phone supports it.
- [ ] The lock shows on app start and after the app has been in the background for 1 minute.
- [ ] After 5 wrong PINs, entry pauses for 30 seconds.
- [ ] "PIN ভুলে গেছেন?" resets the PIN after the phone's own screen lock is confirmed.

**US-26 Language and theme (F20).** As a shopkeeper, I want the app in my language and comfortable to read.

- [ ] ভাষা switches between বাংলা and English at once. Digits follow the language, with an option to always use English digits.
- [ ] থিম offers system (default), light and dark.

**US-27 Recycle bin (F06).** As a shopkeeper, I want to undo a wrong delete days later.

- [ ] S20 lists deleted parties, entries, products and stock moves with "আর ২৩ দিন" left, and a restore button.
- [ ] Restoring a party restores its entries. Items are removed for good after 30 days.

## Business rules and calculations

Every total is computed from saved entries and never stored as the only copy. The worked examples in the overview report (Pran দেবো 300, cash 800, rice ৳600) are the first automated tests.

| ID | Rule |
| --- | --- |
| R-M1 | Money is stored as whole paisa (৳12.50 = 1250). No decimal arithmetic on money anywhere. |
| R-M2 | Ledgers, receipts and PDFs show 2 decimals (৳১,২০০.০০). Totals cards and list rows drop ".০০" when the paisa part is zero. ৳ goes first; grouping is lakh-style (১২,৩৪,৫৬৭). |
| R-P1 | Party balance = opening + Σ পেলাম − Σ দিলাম. Above zero reads দেবো, below zero reads পাবো, zero reads হিসাব মিটে গেছে. |
| R-P2 | Opening due defaults to the দিলাম side (আমি পাবো) for a customer and the পেলাম side (আমি দেবো) for a supplier. The owner can flip it, for example for a customer who paid in advance. |
| R-P3 | মোট পাবো = sum of all পাবো balances; মোট দেবো = sum of all দেবো balances. Deleted parties are left out. |
| R-P4 | Entries are ordered by entry date, then creation time. A backdated entry slots in at its date, and every later running balance recomputes. |
| R-C1 | Cash in hand on a date = all cash in up to and including that date − all cash out up to and including that date. |
| R-C2 | Cash in: opening cash, ক্যাশ বেচা, মালিক দিল, and customer পেলাম (বাকি আদায়). Cash out: ক্যাশ কেনা, খরচ, মালিক নিল, and supplier দিলাম (পেমেন্ট দেয়া). Customer দিলাম (credit sale) and supplier পেলাম (goods on credit) do not touch cash. |
| R-C3 | আজকের বেচা in the MVP = the day's ক্যাশ বেচা entries. |
| R-C4 | Before saving a cash-out entry, compute cash in hand on its date. If it would fall below zero, show S12 with the shortfall. Later dates are not checked. |
| R-C5 | Opening cash is one entry dated the day the cashbox was first opened. It counts as cash in and can be edited. |
| R-S1 | On stock in: new average cost = (old quantity × old average + purchase cost) ÷ (old quantity + purchase quantity). |
| R-S2 | Stock out removes quantity at the current average cost; the average does not change. |
| R-S3 | Product value = quantity in stock × average cost, rounded to the paisa. মোট স্টক মূল্য = sum of product values. |
| R-S4 | Editing, deleting or backdating a stock move recomputes that product's average cost and balances from its full history, in date order. |
| R-S5 | Quantities keep up to 3 decimal places, stored as whole thousandths (2.5 = 2500). |
| R-S6 | Stock can never go below zero on any date; a move that would cause it is blocked. |
| R-D1 | Entry dates use the phone's date. Future dates are not allowed. |
| R-D2 | Deletes are soft: items go to the recycle bin and are removed for good after 30 days. |
| R-D3 | Every edit keeps the earlier values with the time of change; the ledger marks the entry "এডিট করা". |
| R-L1 | Per entry up to ৳১০,০০,০০,০০০ (10 crore). Names up to 60 characters, notes up to 200. One photo per entry, compressed to 300 KB or less. |

## Edge cases and error states

Each case below needs a defined behaviour and a test. None may lose data or leave a total wrong.

| Case | Expected behaviour |
| --- | --- |
| Entry with both amounts empty or zero | Confirm button stays disabled |
| Backdated supplier payment makes a past day's cash negative | S12 checks the entry's own date only (R-C4); later days recompute quietly |
| Deleting an entry that triggered an automatic মালিক দিল | App asks whether to delete that মালিক দিল too |
| Editing a stock-in below what was sold after it | Blocked with the quantity already sold (R-S6) |
| Restoring a deleted party whose phone now belongs to another party | Restore allowed, with the duplicate-phone warning |
| Phone typed with +880, spaces, dashes or Bangla digits | Saved as 01XXXXXXXXX; anything else shows "সঠিক মোবাইল নম্বর দিন" |
| WhatsApp not installed | WhatsApp button opens the share sheet |
| Very long names | One line with an ellipsis in lists; full name on S06 and in PDFs |
| Phone date set earlier than the latest entry | One-time banner asking the owner to check the phone's date |
| App closed while filling a form | The draft is restored when the form opens again within 24 hours |
| Storage full while saving | Nothing half-saved (every write is a transaction); message "ফোনে জায়গা নেই" |
| Backup interrupted (network or battery) | Partial file discarded; the previous backup stays; retry later |
| Restore file damaged or not a Dokandar backup | Refused before any data changes, with a plain message |
| Cash lent to a customer (দিলাম paid in cash) | Not covered in the MVP: customer দিলাম never reduces cash. Owner records a মালিক নিল if needed. A cash/credit switch comes in Phase 2 |
| 10,000+ entries for one party | Ledger loads in pages and stays responsive |

## Design rules

The app uses the supplied 20-colour palette in light and dark, and Hind Siliguri for all text. The design system page holds the full specs and mockups; these rules are the requirements it must meet.

**Colour rule.** The gave side (দিলাম, পাবো) uses `negative`. The got side (পেলাম, দেবো) uses `primary`. This orange-and-teal pair replaces the red and green in the overview report and is easier to tell apart for colour-blind users. An amount's colour always comes with its word. Text on mintLight uses primaryDark, because primary there is only 3.9:1. guestDot is decoration only and always sits beside a word.

| Role | Light | Dark | Used for |
| --- | --- | --- | --- |
| primary | #04765F | #3CC4A6 | Main buttons, add button, active tab, got-side amounts |
| primaryDark | #035948 | #A6E3D7 | Pressed states, accents |
| onPrimary | #FFFFFF | #0C1A17 | Text and icons on primary |
| greenCard | #04765F | #0F5A4A | Totals cards; text on it is #FFFFFF (light) and #E6F4F0 (dark) |
| mint | #67BFB1 | #3E8F82 | Secondary accents, illustrations |
| mintLight | #A6E3D7 | #1E4A41 | Selected chips, avatar backgrounds |
| mintPale | #DDF5EF | #183129 | Tinted rows, info banners, input fill |
| heroFrom → heroTo | #C3F4EC → #E8FDF9 | #123D35 → #13261F | Header gradient on খাতা and ক্যাশবক্স |
| background | #F2FBF8 | #0C1A17 | Screen background |
| card | #FFFFFF | #13261F | Cards, sheets, lists |
| line | #E3EFEB | #22392F | Dividers and borders |
| ink | #0F1F1B | #E6F4F0 | Main text |
| muted | #4A6A66 | #93B3AC | Secondary text |
| gold / onGold | #F6DD82 / #4A3700 | same | Tips, warnings, "এডিট করা" tag, backup banner |
| guestDot | #E0A91B | same | Attention dots (backup overdue, stock finished) |
| negative | #A85808 | #F0A060 | Gave-side amounts and buttons, delete actions |
| off | #D3DDDA | #2C403A | Disabled buttons |
| offTrack | #C9D6D2 | #2C403A | Switch track when off |

**Type.** Hind Siliguri at 400, 500, 600 and 700, bundled in the app, for Bangla and Latin text. Its SIL Open Font License ships in the app's licences screen. Scale in sp: totals 28/600, screen titles 22/600, section titles 18/600, party names 16/500, body 16/400 and 14/400, labels 13/500, captions 12/400. Line height about 1.45 so Bangla vowel signs never clip.

**Shape.** 4 dp spacing grid; cards 16 dp radius, inputs 12, pill-shaped main buttons 52 dp tall, touch targets at least 48 dp. Flat surfaces separated by `line` borders rather than shadows.

**Own identity.** Original illustrations and icons only. Nothing from TallyKhata's look: no red-and-gold header, crown badge or their artwork.

## Copy and message templates

Write in polite, plain Bangla (আপনি form), in a few words per label. Every string lives in the app's string files, Bangla by default with English alongside.

**Key labels**

| Bangla | English |
| --- | --- |
| খাতা · ক্যাশবক্স · স্টক · মেন্যু | Ledger · Cashbox · Stock · Menu |
| দিলাম · পেলাম · পেলাম/কেনা | Gave · Got · Got/Bought |
| পাবো · দেবো · হিসাব মিটে গেছে | To get · To give · Settled |
| মোট পাবো · মোট দেবো | Total to get · Total to give |
| কাস্টমার · সাপ্লায়ার · শুরু | Customer · Supplier · Opening |
| তাগাদা · স্টেটমেন্ট · নিশ্চিত · আনডু | Remind · Statement · Confirm · Undo |
| ক্যাশে আছে · আজকের বেচা | Cash in hand · Today's sale |
| ক্যাশ বেচা · ক্যাশ কেনা · খরচ | Cash sale · Cash purchase · Expense |
| বাকি আদায় · পেমেন্ট দেয়া | Dues collected · Payments made |
| মালিক দিল · মালিক নিল | Owner added · Owner took |
| কেনা · বেচা · স্টক ব্যালেন্স | Stock in · Stock out · Stock left |

**Messages sent to parties.** These are written from the party's side, so the shop's দিলাম becomes the customer's "নিলেন". Lines with a zero amount are left out. Words in braces are filled in by the app.

Receipt to a customer (US-06):

```text
{shop}
{date}, {time}
{name}, আপনার হিসাব:
আগের বাকি: ৳{previous}
আজ নিলেন: ৳{gave}
আজ দিলেন: ৳{got}
বর্তমান বাকি: ৳{balance}
ধন্যবাদ।
```

If the customer has paid in advance, the last line reads "আপনার জমা: ৳{balance}". At zero it reads "আপনার হিসাব পরিশোধ হয়েছে".

Receipt to a supplier (US-06):

```text
{shop}
{date}, {time}
{name}, লেনদেনের হিসাব:
আগের পাওনা: ৳{previous}
মাল পেলাম: ৳{got}
টাকা দিলাম: ৳{gave}
আপনার বর্তমান পাওনা: ৳{balance}
```

Payment reminder (US-11):

```text
সম্মানিত {name}, {shop}-এ আপনার বাকি ৳{amount}। সুবিধামতো পরিশোধের অনুরোধ রইল।
বিকাশ/নগদ: {payment_number}
ধন্যবাদ।
```

The bKash/Nagad line appears only when the shop profile has a number. English versions follow the same structure.

## Non-functional requirements

The reference device for every target below is a 2 GB RAM phone on Android 8. Targets are checked on a real phone before each release stage.

| Area | Requirement |
| --- | --- |
| Speed | Cold start to a usable home screen in 2 seconds or less; an entry saves in 300 ms or less; tab switches feel instant |
| Scale | 1,000 parties, 50,000 entries and 500 products stay smooth |
| Offline | Every MVP feature works in airplane mode except Google Drive backup and restore |
| Download size | Release download of 15 MB or less |
| Devices | Android 7.0 and newer (minSdk 24), phones from 4.7 to 6.9 inches, portrait only |
| Data integrity | Every write is a database transaction; totals are computed, never stored alone; the report's worked examples run as automated tests |
| Security | PIN stored only as a salted hash; database encrypted at rest; database and photos in the app's private storage; backups go only to the owner's Drive app folder or a file they choose |
| Privacy | No analytics, advertising or tracking libraries. Customer data leaves the phone only in backups the owner turns on. A privacy policy page exists before the Play listing |
| Accessibility | Text scales to 130% without clipping; screen-reader labels on every icon button; text contrast at least 4.5:1 in both themes; touch targets at least 48 dp; colour never the only signal |
| Localisation | Bangla is the default language and English is complete; no hard-coded text |
| Reliability | Crash-free rate of 99.5% or more in Play Console vitals during closed testing |

## Release plan

The MVP ships in four stages; each starts only when the one before meets its exit criteria. The build milestones that lead up to stage 1 are in the tech spec.

| Stage | Who uses it | Exit criteria |
| --- | --- | --- |
| 1. Internal build | Developer, on two phones | Every Must story's checkboxes ticked; domain tests pass; no known data-loss bug |
| 2. Shop pilot, 2 weeks | One real shop, alongside its paper khata | Totals match the paper khata every day; a restore on a second phone matches; the owner records entries without help |
| 3. Closed test on Google Play, 14 days or more | At least 12 testers, mostly shopkeepers | Crash-free rate 99.5% or more; no data-loss reports; top usability issues fixed |
| 4. Public release | Anyone on Google Play | Store listing in Bangla and English, privacy policy live, app name and logo final |

Google Play currently requires new personal developer accounts to run a closed test with at least 12 testers for 14 days before public release. Check the rule in Play Console when the account is created; organisation accounts are treated differently.

## Open questions

The owner decided these on 16 Dec 2026. One question is still open.

- [x] Final app name: **Dokandar**. The logo is still to design.
- [ ] Play developer account: none yet. Create one before release stage 3. A personal account costs US$25 once and needs the 12-tester, 14-day closed test; an organisation account needs a D-U-N-S number.
- [x] Pilot shop: the owner's own mudi shop runs the 2-week pilot.
- [x] Database encryption: **in the MVP**.
- [x] Phase 2: a stock বেচা records a **customer due** (দিলাম on the chosen customer), not a cash sale.
- [x] Phase 2: add a cash/credit switch on party entries, for cash lent to customers: **yes**.

## Related documents

- [Dokandar app: overview and feature report](https://claude.ai/artifact/AoHpJJXWjxMtKr2B3E9Loi): screenshot analysis, worked examples, navigation map and roadmap.

* [Dokandar technical spec and build plan](https://claude.ai/artifact/TnSttiG2enrp69X9GcHtxA): architecture, modules, Room schema, rule code, theme, and 27 build tasks (M0.1–M7.4) for Claude Code sessions.

- [Dokandar design system and screens](https://claude.ai/artifact/GpryX3DmP6nw2z7VnWLy1o): colour tokens, type, components, and all 20 screens (S01–S20) in light and dark as a clickable prototype.
