# Google Play Store Game Publishing Guide

This guide details the complete end-to-end process for publishing an Android game to the **Google Play Store**, covering account setup, technical builds, store assets, legal policies, testing tracks, review, and ongoing maintenance.

---

## Quick Navigation
1. [Phase 1: Developer Account & Identity Verification](#phase-1-developer-account--identity-verification)
2. [Phase 2: Technical Build & Keystore Configuration](#phase-2-technical-build--keystore-configuration)
3. [Phase 3: Store Presence & Creative Assets](#phase-3-store-presence--creative-assets)
4. [Phase 4: App Content, Ratings & Legal Policies](#phase-4-app-content-ratings--legal-policies)
5. [Phase 5: Testing Tracks & 20-Tester Requirement](#phase-5-testing-tracks--20-tester-requirement)
6. [Phase 6: Submission, Review & Staged Rollout](#phase-6-submission-review--staged-rollout)
7. [Phase 7: Post-Launch & Account Maintenance](#phase-7-post-launch--account-maintenance)
8. [Publishing Checklist](#publishing-checklist)

---

## Phase 1: Developer Account & Identity Verification

### 1.1 Account Registration
1. Navigate to the [Google Play Console](https://play.google.com/console).
2. Sign in with the primary Google account you plan to use for business/development.
3. Pay the one-time **$25 registration fee**.

### 1.2 Account Type & Verification
* **Personal Account:**
  * Requires a government-issued photo ID (passport, national ID, driver's license).
  * Proof of address (utility bill, bank statement matching the name).
  * Phone number and email verification.
* **Organization Account:**
  * Requires a **D-U-N-S number** (Dun & Bradstreet) matching official company records.
  * Corporate legal documents, registered business address, and website domain.
  * Official corporate email and contact phone.

### 1.3 Merchant Account (Optional)
* Required if you plan to sell the game upfront or offer in-app purchases (IAP) / subscriptions.
* Linked through **Settings > Developer account > Payment profile**.

---

## Phase 2: Technical Build & Keystore Configuration

### 2.1 Android App Bundle (`.aab`)
Google Play strictly requires the **Android App Bundle (`.aab`)** publishing format rather than raw `.apk` files. Google uses `.aab` to generate optimized, device-specific APKs (Dynamic Delivery) for each user.

### 2.2 Play App Signing
1. Enable **Play App Signing** in the Google Play Console under **Release > Setup > App Integrity**.
2. Google holds the master app signing key in secure infrastructure.
3. You generate an **Upload Keystore** locally to sign your bundles prior to uploading:
   ```bash
   keytool -genkey -v -keystore release-upload-key.jks \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -alias upload
   ```
   > [!CAUTION]
   > Back up your `release-upload-key.jks` and credentials securely. While Google Play support can reset upload keys if lost, master app keys can never be recovered if compromised.

### 2.3 Technical Requirements
* **Unique Package Name:** Must be unique on the store (e.g., `com.mycompany.gamename`) and cannot be changed after creation.
* **Target API Level:** Must target the latest required Android API level (Google updates this annually, typically requiring the latest major Android version).
* **64-bit Compliance:** Native libraries (`.so`) must include 64-bit architectures (`arm64-v8a`, `x86_64`) alongside 32-bit.
* **App Size:**
  * Maximum base `.aab` download size: **200 MB**.
  * Games exceeding 200 MB must use **Play Asset Delivery (PAD)** (`install-time`, `fast-follow`, or `on-demand` packs).

---

## Phase 3: Store Presence & Creative Assets

### 3.1 Metadata
* **App Name / Title:** Up to 30 characters.
* **Short Description:** Up to 80 characters (displayed on search cards and quick views).
* **Full Description:** Up to 4,000 characters (details features, gameplay, controls, and updates).

### 3.2 Visual Asset Specifications

| Asset | Dimensions | Format | Notes |
|---|---|---|---|
| **App Icon** | 512 × 512 px | 32-bit PNG (with alpha) | Max 1 MB. Clean, non-misleading visual. |
| **Feature Graphic** | 1024 × 500 px | JPEG or 24-bit PNG | Displayed at top of store page and promotional placements. No text overlays of ratings or download numbers. |
| **Phone Screenshots** | Min 2, Max 8 per form | JPEG or 24-bit PNG | Aspect ratio 16:9 or 9:16 (min 1080px on shortest side). Must showcase actual gameplay. |
| **7-inch & 10-inch Tablet Screenshots** | Min 1 each | JPEG or 24-bit PNG | Required to qualify for tablet featuring and proper tablet store layout. |
| **Promo Video (Optional)** | YouTube URL | Public / Unlisted video | Landscape orientation recommended; autoplay muted on listing page. |

---

## Phase 4: App Content, Ratings & Legal Policies

All forms in the **App Content** dashboard must be completed before submission:

### 4.1 Privacy Policy URL
* Must be a live, accessible web URL.
* Explains what data the game collects, third-party SDKs used (analytics, crash reporting, ads), and user deletion rights.

### 4.2 Data Safety Section
* Declare whether data is collected, shared, encrypted in transit, and deletable upon user request.
* Common categories: Device IDs, crash logs, game progress/state, diagnostics.

### 4.3 IARC Content Rating
* Complete the International Age Rating Coalition (IARC) questionnaire.
* Covers violence, crude humor, language, gambling, user interactions, and location sharing.
* Generates localized ratings automatically: ESRB (US), PEGI (Europe), USK (Germany), ClassInd (Brazil), etc.

### 4.4 Target Audience & Families Policy
* **General Audience:** Ages 13+.
* **Children / Families Policy (Under 13):**
  * If your game targets children, it must strictly comply with **Designed for Families** requirements.
  * Ads must use **Google Play Certified Ad SDKs** configured for COPPA compliance (no behavioral targeting, interest-based ads, or remarketing).
  * Must feature a neutral age screen if targeting mixed age groups.

### 4.5 Ads & Financial Disclosures
* Disclose whether your game contains advertisements.
* Disclose any paid random item mechanics (loot boxes) with visible drop rates.

---

## Phase 5: Testing Tracks & 20-Tester Requirement

```mermaid
flowchart LR
    A["Internal Testing (Up to 100 testers, immediate)"] --> B["Closed Testing (Min 20 testers for 14 days)"]
    B --> C["Apply for Production Access"]
    C --> D["Production Release (Public Store)"]
```

### 5.1 The 20-Tester Rule for Personal Accounts
> [!IMPORTANT]
> For **personal developer accounts created after November 13, 2023**, Google mandates:
> * You must recruit at least **20 testers**.
> * All 20 testers must remain **continuously opted-in for at least 14 consecutive days** on a **Closed Testing** track.
> * Testers must actively open and interact with the game during this period.

### 5.2 Testing Track Types
1. **Internal Testing:**
   * Rapid distribution (available within seconds/minutes).
   * Up to 100 email addresses.
   * Useful for internal QA and debugging builds.
2. **Closed Testing:**
   * Managed via Google Group or uploaded email list.
   * Required to satisfy the 20-tester requirement.
   * Testers install via a dedicated Play Store opt-in link.
3. **Open Testing (Optional):**
   * Anyone on Google Play can join without an invitation link.
   * Has a public store listing with early access badge.

---

## Phase 6: Submission, Review & Staged Rollout

### 6.1 Pre-Launch Report (Robo Test)
* When you upload a build to any testing or production track, Google's automated Firebase Test Lab runs your game on various physical devices.
* Check the **Pre-launch report** in Play Console for:
  * Application crashes and ANRs (Application Not Responding).
  * Display and layout issues across different aspect ratios and screen cutouts.
  * Security vulnerabilities in bundled third-party libraries.

### 6.2 Review Process
1. Click **Review release**, confirm notes, and click **Start rollout to Production** (or **Send for review**).
2. **Review Timelines:**
   * Standard updates: **a few hours to 2 days**.
   * New developer accounts / first game submission: **3 to 7 days**.
   * Apps under Families Policy: may take longer due to manual safety inspection.

### 6.3 Staged Rollouts
* Avoid releasing to 100% of users immediately.
* Configure a staged rollout (e.g., 10% → 25% → 50% → 100%) over 3–5 days:
  * Catch unforeseen device-specific crashes early.
  * Halt or update the release if critical bugs are discovered before affecting all players.

---

## Phase 7: Post-Launch & Account Maintenance

### 7.1 Android Vitals Monitoring
Keep your metrics below Google's **Bad Behavior Thresholds** under **Quality > Android vitals**:
* **User-perceived Crash Rate:** Must stay below **1.09%** (across all devices) and **8%** (per phone model).
* **User-perceived ANR Rate:** Must stay below **0.47%**.
* Exceeding these limits reduces store discovery and algorithmic recommendations.

### 7.2 Inactivity & Dormancy Prevention
* Google automatically flags and closes developer accounts that have no active apps or Console activity for over **180–365 days**.
* To keep your account healthy:
  * Sign in to Google Play Console periodically.
  * Keep contact email and phone numbers verified.
  * Maintain at least one active app or ongoing testing track build.

---

## Publishing Checklist

- [ ] **Account:** Paid \$25, verified identity documents and phone number.
- [ ] **Keystore:** Release keystore created and safely backed up.
- [ ] **Build:** Android App Bundle (`.aab`) targeting latest API, 64-bit enabled.
- [ ] **Assets:** 512×512 Icon, 1024×500 Feature Graphic, phone and tablet screenshots ready.
- [ ] **Content Forms:** Privacy policy URL live, Data Safety completed, IARC rating questionnaire answered.
- [ ] **Target Audience:** Families policy complied with if targeting children.
- [ ] **Testing Track:** 20 testers enrolled for 14 continuous days (for new personal accounts).
- [ ] **Pre-Launch Report:** Inspected Robo test results for crashes and ANRs.
- [ ] **Release:** Staged rollout initiated, Android Vitals monitored post-launch.
