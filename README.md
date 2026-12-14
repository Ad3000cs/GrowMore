# Grow More

## Student information

- **Student name:** Advait Mathur
- **Student ID:** 123104113
- **Module:** Mobile Applications Design (CS4415)
- **Programme:** BSc (Hons) Computer Science CK401
- **Submission date:** 14/12/2026

## App overview

Grow More is an Android app for **practising stock investing without risking real money**. A user adds simulated money to a wallet, buys and sells shares at live market prices, sets up monthly investment plans (SIPs) and follows how the portfolio performs.

**Who it is for:** students and first-time investors who want to learn how buying, selling, regular investing and profit and loss work before using real money.

**The need it addresses:** real trading apps involve real risk from the first tap. Grow More gives the same basic experience with mock payments, so mistakes cost nothing.

### Objectives

1. Show live prices and the current value of a user's portfolio.
2. Let the user buy and sell shares safely, with a confirmation step.
3. Support regular and step-up monthly investment plans that run automatically.
4. Keep each user's data private and available after reinstalling the app.
5. Follow Android architecture guidance: ViewModels, a repository and the Navigation component.

### Requirements

| Type | Requirement |
|---|---|
| Functional | Register, log in and log out with email and password |
| Functional | Add and withdraw simulated money |
| Functional | Buy and sell shares; never sell more than are owned or spend more than the wallet holds |
| Functional | Create, run and stop SIPs with a chosen duration |
| Functional | Show holdings by stock and by purchase date, with profit and loss |
| Non-functional | Stay usable when market data is unavailable |
| Non-functional | Keep state across screen rotation |
| Non-functional | Never show API keys or technical error details to the user |

## Main features implemented

- **Feature 1 – Accounts:** register, log in, stay signed in, change password, log out.
- **Feature 2 – Dashboard:** total portfolio value, today's change, wallet balance, total invested, four popular stocks (AAPL, MSFT, NVDA, AMZN) and a greeting that follows the time of day.
- **Feature 3 – Buy and sell:** live price lookup, then a confirmation dialog that stands in for payment. Sales take the oldest shares first.
- **Feature 4 – SIPs:** regular or step-up plans for a set number of months or years. The first installment is bought immediately; later ones are bought automatically.
- **Feature 5 – Portfolio:** one expandable card per stock showing every purchase, with cost, current value and profit or loss.
- **Feature 6 – Wallet:** add or withdraw simulated money, with quick-amount buttons.
- **Feature 7 – Settings:** display name, display currency (USD, INR, EUR, GBP), hide balances, change password, reset demo data, disclaimer, privacy and terms.
- **Feature 8 – Navigation:** a menu on every signed-in screen, with the phone's back button retracing the screens visited.

## Technologies, libraries and frameworks

| Area | Technology | Version |
|---|---|---|
| Language | Kotlin (with coroutines) | 2.2.10 |
| Build | Gradle / Android Gradle Plugin | 9.6.0 / 9.4.1 |
| UI | XML layouts, Material Components | 1.10.0 |
| Lists | RecyclerView with ListAdapter | 1.4.0 |
| Navigation | Jetpack Navigation (Fragments) | 2.10.2 |
| State | ViewModel and LiveData | from AndroidX |
| Background work | WorkManager | 2.11.2 |
| Accounts and database | Supabase (supabase-kt: Auth, Postgrest), PostgreSQL | 3.4.1 |
| HTTP engine for Supabase | Ktor Android client | 3.4.0 |
| Market data | Twelve Data REST API (`HttpURLConnection`, `org.json`) | – |
| Testing | JUnit 4, Espresso, AndroidX Test | 4.13.2 / 3.7.0 / 1.3.0 |

## Installation, configuration and running

### What you need

- Android Studio 2026.2.1 or newer, with Android SDK 37
- An emulator or phone running Android 8.0 (API 26) or newer, with internet access
- A free [Supabase](https://supabase.com) account and a free [Twelve Data](https://twelvedata.com) account

### Steps

1. **Get the code.** Clone the repository and open the project folder in Android Studio.
2. **Create a Supabase project.** In its **SQL Editor**, run these files from the `supabase/` folder, one at a time and in this order:
   1. `schema.sql`
   2. `settings.sql`
   3. `sip_duration.sql`
   4. `sip_run.sql`
3. **Set up sign-in.** Under **Authentication**, keep the **Email** provider on. For easier testing you can turn off email confirmation.
4. **Get a Twelve Data API key** from your Twelve Data dashboard.
5. **Add your keys** to `local.properties` in the project root (keep the `sdk.dir` line that is already there):
   ```properties
   SUPABASE_URL=https://<your-project-ref>.supabase.co
   SUPABASE_ANON_KEY=<your-anon-or-publishable-key>
   TWELVE_DATA_API_KEY=<your-twelve-data-key>
   ```
   This file is ignored by Git. **Never commit real keys.**
6. **Sync and run.** Choose **File → Sync Project with Gradle Files**, then **Run**.
7. **First use.** Register, log in, open **Add money to wallet**, then buy a stock under **Invest**.
8. If creation of [Supabase](https://supabase.com) and [Twelve Data](https://twelvedata.com) account is not possible, kindly contact the student at 123104113@umail.ucc.ie.

## Permissions, accounts, API keys and external services

**Permissions** (none needs a runtime prompt):

| Permission | Why |
|---|---|
| `INTERNET` | Supabase and market data |
| `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` | Added by the WorkManager library to schedule background SIPs |

**Accounts and keys:** a Supabase project URL and anon key, and a Twelve Data API key, entered as above. App users create their own account with an email address and password.

**External services:**

- **Supabase** – authentication, the database and the SQL functions that carry out trades.
- **Twelve Data** – `/quote` for share prices and `/exchange_rate` for currency conversion. The free plan allows 8 requests per minute and 800 per day.

## App structure

The app has one activity, `MainActivity`, which hosts a navigation graph (`res/navigation/nav_graph.xml`) and the shared menu. Each screen is a Fragment with its own ViewModel.

```
Login ──(signed in)──► Dashboard
                          │
   ☰ menu on every signed-in screen:
   Home · Invest · Portfolio · Add money to wallet · Settings · Logout
```

- A returning user with a saved session skips Login.
- The phone's back button retraces the screens visited; **Home** clears that history.
- The menu cannot be opened on the Login screen.

### Architecture

```
MainActivity (navigation graph + menu)
 └─ Fragments ................ draw the screen, pass on taps
     └─ ViewModels + LiveData ... hold state, check input, run actions
          ├─ PortfolioRepository ──► Supabase (Auth, tables, SQL functions)
          ├─ MarketDataApi ────────► Twelve Data
          └─ PortfolioCalculator / Formatting  (plain Kotlin, unit tested)

SipWorker (WorkManager, daily) ──► SipRunner ──► repository + market data
```

## Data handling

Each purchase is stored as its own row, so dates and prices are never lost. Values that change with the market (current value, profit and loss) are **calculated, never stored**.

- **Main data classes:** `Holding`, `Wallet`, `Sip`, `UserSettings` (database rows); `StockQuote` (market data); `Position` and `ValueToday` (calculations); `DashboardState`, `InvestState`, `PortfolioItem` (screen state).
- **Data source used:** other – a Supabase PostgreSQL database, exchanged as **JSON** over HTTPS, plus JSON from the Twelve Data API.
- **Where data files are stored:** user data is in the Supabase cloud database. The login session is kept in the app's private preferences by the Supabase library. Interface text is in `res/values/strings.xml`.
- **How data is loaded into the app:** ViewModels call `PortfolioRepository` inside coroutines; rows are decoded into data classes with Kotlin serialization and published to the screen through LiveData.

### Data model

| Table | Columns |
|---|---|
| `holdings` | id, user_id, user_name, purchase_date, stock_symbol, stock_name, quantity, purchase_price |
| `wallets` | user_id, balance |
| `sips` | id, user_id, stock_symbol, stock_name, monthly_amount, step_up_percent, duration_months, start_date, next_run_date, installments_done, status, created_at |
| `user_settings` | user_id, display_name, currency, hide_balances |

**Database functions:** `buy_stock`, `sell_stock`, `deposit_money`, `withdraw_money`, `run_sip_installment`, `reset_demo_data`. Row Level Security on every table limits each user to their own rows.

## Technical implementation

- **Kotlin classes/functions used:** data classes for all records; sealed classes for list rows and text (`PortfolioItem`, `UiText`, `LoginEvent`); `object`s for shared services (`PortfolioRepository`, `MarketDataApi`, `AppPreferences`, `SipRunner`); suspend functions for all network work.
- **Navigation approach:** single activity, Fragments and the Navigation component, with a shared navigation drawer.
- **RecyclerView/ListView/custom list approach:** `ListAdapter` with `DiffUtil` for top stocks, portfolio and SIPs. The portfolio list uses two view types: a totals header and expandable stock cards.
- **Persistence or external/web information approach:** Supabase for persistence; Twelve Data for live prices; WorkManager for scheduled SIPs.
- **Any architecture choices such as ViewModel/repository:** MVVM with ViewModel, LiveData and a repository. ViewModels hold no `Context`; they send a `UiText` value that the screen turns into words. Screens that show live figures reload when the user returns to them, but not on rotation.

### Key design decisions

| Decision | Reason | Trade-off |
|---|---|---|
| Supabase instead of a local Room database | Accounts, and data that survives reinstalling | Needs a network connection and setup |
| Trades as SQL functions | A trade changes the wallet and holdings together, or not at all | Logic lives in two places |
| One row per purchase, sold oldest first | Keeps purchase dates and prices | Selling may update several rows |
| Calculate values instead of storing them | Stored prices would be out of date | Needs market data to show value |
| Mock payments | Safe for learning; no payment provider or card data | Not a real trading app |
| Menu on every screen, back retraces history | Jump anywhere, or step backwards | Longer back history |

## Main technical challenges

1. **Keeping trades consistent.** Updating holdings and the wallet separately could leave them out of step. Each trade became one database function that locks the wallet row.
2. **A strict API limit.** At 8 requests per minute, the app asks for one price per distinct stock and, when prices are unavailable, shows holdings at purchase cost instead of failing.
3. **Restructuring a growing app.** A 1,300-line activity that swapped layouts was split into Fragments, ViewModels and adapters, one screen at a time.
4. **Back button stopped working.** Changing screens while the menu was closing left the menu's back handler active. Moving the menu into the activity, and managing its back handling there, solved it.
5. **Running SIPs exactly once.** The app and the background worker can both try at the same moment. The database function locks the plan and checks its date before buying.
6. **Session loading in the background.** On Android, the Supabase library reports ready only once the app is on screen. This froze an instrumented test and the background worker until both were changed to load the saved session directly.
7. **Fractional shares.** Adding decimals such as 0.7 and 0.1 gave 0.7999999999999999, which blocked selling everything; share totals are now rounded to four places.

## UI and design decisions

- **Layout approach:** XML layouts using `LinearLayout`, scroll views, Material cards and RecyclerView, with a consistent header (menu button and title) across screens.
- **Colours/typography/style:** Material 3 light theme aiming for a calm, premium look. Deep emerald `#0F5C4A` for actions, with an emerald gradient on the main balance cards (portfolio value, wallet); flat white cards with 20 dp corners and no outlines on a warm off-white `#F5F3EE` background; dark ink `#14201D` for text. Gains use green `#1A7F55` and losses a muted red `#B8433D`. Each stock in a list has a small circle with its first letter. Typography uses the system sans-serif font, with large medium-weight figures and small all-caps labels on the balance cards.
- **Accessibility/readability considerations:** text sizes in `sp`; large touch targets (56 dp menu button); content descriptions on icon buttons; gains and losses never rely on colour alone, since amounts carry a `+` or `−` sign and percentages and today's change carry a ▲ or ▼ arrow.
- **Usability considerations:** inline error messages, confirmation before money moves, loading indicators, typed input kept on rotation, an option to hide balances, and clear messages when data is unavailable.

## Testing

### Environment

- **Android Studio version:** 2026.2.1
- **Gradle version:** 9.6.0 (Android Gradle Plugin 9.4.1, Kotlin 2.2.10)
- **Target AVD/device:** Pixel 7 emulator (AVD `Pixel_7`)
- **API level:** 37 (target); minimum supported 26

### Tests performed

| Test | What it covers | Result |
|---|---|---|
| `PortfolioCalculatorTest` (8 unit tests) | Grouping purchases, missing prices, today's change, fractional shares, SIP step-up | All pass |
| `FormattingTest` (6 unit tests) | Share counts, dates, signs, zero values, greeting, hide balances | All pass |
| `LoginScreenTest` (5 Espresso tests) | Empty and badly formed email, missing password, mismatched passwords, sign-up link | All pass on Pixel 7 |

Run the unit tests with `./gradlew testDebugUnitTest`. Run the UI tests with `./gradlew connectedDebugAndroidTest`; note that they sign the test device out and may uninstall the app.

### Manual test plan

| Area | Steps | Expected result | Pass? |
|---|---|---|------|
| Account | Register, log in, close and reopen the app | Opens on the Dashboard | Yes  |
| Wallet | Add $500; try withdrawing more than the balance | Balance rises; withdrawal is refused | Yes  |
| Buy | Buy 2 AAPL and confirm | Wallet falls; Portfolio shows the purchase | Yes  |
| Sell | Sell more than owned, then exactly what is owned | First refused; second removes the stock | Yes  |
| SIP | Create a 3-month SIP | "bought 1 of 3"; wallet falls | Yes  |
| SIP, later installment | Set `next_run_date` to today in Supabase; return to Dashboard | Second installment bought | Yes  |
| Settings | Change currency and hide balances | Values convert and are masked | Yes  |
| Navigation | Visit several screens; press back; tap Home | Back retraces; Home clears history | Yes  |
| Rotation | Type in a form and rotate | Screen and typed text remain | Yes     |
| No prices | Exceed the request limit | Message shown; holdings shown at cost | Yes    |

### Known issues found

Problems found during testing and since fixed:

| Problem | Fix |
|---|---|
| Rotating returned the user to Login | Navigation component restores the screen and session |
| Headers drawn under the status bar | Window padding applied in one place |
| Dashboard value ignored stocks outside the top four | All holdings are now priced |
| Balances showed placeholders when market data failed | Database data loads first, independently |
| Error message displayed the API key | Only short, safe messages are shown |
| System back stopped working after using the menu | Menu back handling rewritten |
| "Sign up" link did nothing | Corrected the view IDs |
| UI test and background SIP job could hang | Saved session loaded directly |
| Invest page showed only the first two SIPs | Page scrolls with `NestedScrollView` so the SIP list resizes |

### Evaluation

All five objectives are implemented: live portfolio values, confirmed buying and selling, automatic regular and step-up SIPs, private per-user data in the cloud, and a ViewModel, repository and Navigation structure. The main weaknesses are the Twelve Data API limits and the fact that there are no written tests for the ViewModels or database functions yet.

## Limitations and future improvements

### Known bugs and incomplete features

- Wallet, Settings and SIP confirmation dialogs close if the phone is rotated (the buy/sell dialog stays).
- Only email and password sign-in: there is no password reset or Google sign-in.
- There is no transaction history, and profit from shares already sold is not tracked.
- SIPs use UTC dates, so a due date can change a few hours earlier or later than local midnight.
- Completed SIPs disappear from the list.

### Limitations

- **Limitation 1:** Market data depends on Twelve Data's free limits; beyond them, current values are unavailable. Testing used US-listed stocks only.
- **Limitation 2:** All money is simulated. Trades use the price sent by the app, and database rules would let a technical user edit their own balance, which a real trading service could not allow.
- **Limitation 3:** Background SIPs run when Android allows, not at an exact time, with no notification. Missed installments are bought at the current price.
- **Limitation 4:** Currency choice changes display only; trades, deposits and SIPs are in US dollars.
- **Limitation 5:** No offline mode, no dark theme, and English only.
- **Limitation 6:** The Twelve Data key is built into the app and could be extracted from the APK.
- **Limitation 7:** Supabase pauses free projects after 7 days without activity. A daily GitHub Actions job (`.github/workflows/keep-supabase-awake.yml`, using the repository secrets `SUPABASE_URL` and `SUPABASE_ANON_KEY`) queries the database to prevent this. In a public repository, GitHub disables scheduled jobs after 60 days without commits; the project can then pause and must be restored from the Supabase dashboard.

### Future improvements

- **Future improvement 1:** A transaction history with realised profit and loss.
- **Future improvement 2:** Price caching (for example with Room) to work within API limits and offline.
- **Future improvement 3:** Fetch prices and validate trades on the server, so keys and prices are never controlled by the app.
- **Future improvement 4:** Notifications for SIP installments and price alerts.
- **Future improvement 5:** AI-assisted portfolio suggestions, stock search with detail pages and price charts, and Google sign-in.

## References and resources used

- **Resource 1:** CS4415 lecture slides.
- **Resource 2:** Android Developers documentation – Navigation, ViewModel and LiveData, RecyclerView, WorkManager, edge-to-edge.
- **Resource 3:** Kotlin documentation – https://kotlinlang.org/docs
- **Resource 4:** Supabase documentation and supabase-kt – https://supabase.com/docs
- **Resource 5:** Twelve Data API documentation – https://twelvedata.com/docs
- **Resource 6:** Material Design and Material Components for Android; menu and arrow icons from Material Icons (Apache 2.0).
- **Resource 7:** AI assistance – Claude (Anthropic) was used during application planning, debugging assistance and documentation improvements. 

No external images or datasets are bundled with the app.

## Screen structure table

| Screen | Purpose | Main layout/file |
|---|---|---|
| Login screen | Register or log in | `fragment_login.xml`, `LoginFragment.kt` |
| Main screen (Dashboard) | Portfolio summary and top stocks | `dashboard.xml`, `item_stock.xml`, `DashboardFragment.kt` |
| Detail screen (Portfolio) | Each holding and its purchases | `portfolio.xml`, `item_holding.xml`, `item_lot.xml`, `PortfolioFragment.kt` |
| Extended information screen (Invest) | Buy, sell and manage SIPs | `invest.xml`, `item_sip.xml`, `InvestFragment.kt` |
| Wallet screen | Add and withdraw simulated money | `wallet.xml`, `WalletFragment.kt` |
| Web/about screen (Settings) | Preferences, account and app information | `settings.xml`, `SettingsFragment.kt` |
| Shared frame | Hosts the screens and the menu | `activity_main.xml`, `dashboard_menu.xml`, `MainActivity.kt` |
