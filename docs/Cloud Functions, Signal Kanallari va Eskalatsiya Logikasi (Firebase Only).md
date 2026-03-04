# 🚀 BEACON APP — 2-BOSQICH

## Cloud Functions, Signal Kanallari va Eskalatsiya Logikasi (Firebase Only)

---

## 1️⃣ TEXNOLOGIK STACK (BACKEND)

* **Firebase Cloud Functions** — Node.js + TypeScript
* **Firebase Firestore** — real‑time data
* **Firebase Auth** — identifikatsiya
* **Firebase Cloud Messaging (FCM)** — push notification
* **Firebase Cloud Functions** — Node.js + TypeScript
* **Firebase Firestore** — real‑time data
* **Firebase Auth** — identifikatsiya
* **Firebase Cloud Messaging (FCM)** — push notification (Asosiy)
* **Email (SendGrid)** — email xabarlar (Ikkinchi darajali)
* **Telegram Bot API / WhatsApp Business API** — messenjerdagi signal

> ❗ Hech qanday server yo‘q. Faqat Firebase.

---

## 2️⃣ SIGNAL KANALLARI — TO‘LIQ LOGIKA

### 🔔 1. PUSH NOTIFICATION (FCM)

**Qachon ishlaydi:**

* App ochiq
* App background
* App yopiq (installed bo‘lsa)

**Logika:**

* Alert yaratiladi → `alerts.status = created`
* FCM yuboriladi
* 30 soniya ichida `acknowledged` bo‘lmasa → keyingi bosqich

---

### 📩 2. EMAIL (SMS O'RNIGA)

**Qachon:**

* Push javobsiz qolsa (Grace period tugagach)

**Logika:**

* Foydalanuvchi emailiga "Are you OK?" xabari boradi
* "I am OK" tugmasi bosilsa, alert yopiladi
* Xarajat: Juda arzon

---

### 📧 3. EMAIL

**Qachon:**

* Push + SMS javobsiz

**Logika:**

* Emailda foydalanuvchi holati
* "I am OK" va "Need help" tugmalari

---

### 💬 4. TELEGRAM / WHATSAPP

**Qachon:**

* 90 soniya javob bo‘lmasa

**Logika:**

* Telegram bot orqali xabar
* Inline tugmalar

---

### 👨‍👩‍👧 5. YAQINLARIM (RELATIVES)

**Qachon:**

* 120 soniya ichida foydalanuvchi javob bermasa

**Kimlarga:**

* `relatives.status == accepted`

**Yuboriladi:**

* Oxirgi lokatsiya
* Oxirgi kaloriya
* Qadamlar

---

## 3️⃣ CLOUD FUNCTION — ESKALATSIYA ALGORITMI

onCreateAlert(alert) {
  // 1. Grace Period (Soft Push)
  sendSoftPush();
  wait(2 hours); // Grace period
  
  if (ack) return;

  // 2. Critical Alert
  sendCriticalPush();
  wait(30 mins);

  if (!ack) sendEmail();
  wait(30 mins);

  // 3. Escalation
  if (!ack) sendTelegramOrWhatsApp();
  wait(30 mins);
  
  if (!ack) notifyRelatives();
}

```

### ⏳ SERVER-SIDE "DEAD MAN'S SWITCH"
**Muammo:** Telefon o'chsa yoki buzilsa, client-side timer ishlamaydi.
**Yechim:** Serverda (Cloud Scheduler) har kuni tekshiruv.

* **10:00 (Foydalanuvchi vaqti):** "Morning Check"
* **Check-in bo'lmasa:** Server avtomatik Alert yaratadi (Device irrelevant).

---

## 4️⃣ TELEFON DATCHIKLARI (SENSORS)

### 📱 STEP COUNTER

* Android Sensor API
* iOS Core Motion

**Saqlash:**

```json
steps/{uid}/{date} {
  steps: number,
  distanceKm: number,
  caloriesBurned: number
}
```

**Kun yakuni:**

* 00:00 da reset
* Summary yoziladi

---

## 5️⃣ KALORIYA HISOBLASH (AI)

### 🔍 AI FLOW

1. Kamera / Gallery
2. Image → AI (GROQ)
3. Calories aniqlanadi
4. Savol: **Consumed? (Yes / No)**

### 📊 Kunlik balans

```json
dailyStats/{uid}/{date} {
  caloriesIn: number,
  caloriesOut: number,
  netCalories: number
}
```

---

## 6️⃣ YAQINLARNI TASDIQLASH LOGIKASI

1. User A invite yuboradi
2. User B notification oladi
3. Accept → `status=accepted`
4. Reject → delete

> ❗ Ikki tomon ham ko‘rmasdan turib signal yuborilmaydi

---

## 7️⃣ SYSTEM NEWS MODULE

* Admin Firestore orqali yozadi
* User app ichida ko‘radi
* Push bilan xabar qilinadi

---

## 8️⃣ FEEDBACK MODULE

* Rating + matn
* Admin panelga tushadi

---

## 9️⃣ ONBOARDING (BOSQICHMA-BOSQICH)

1. Profil maʼlumotlari
2. Maqsad
3. Sensor ruxsatlari
4. Notification ruxsatlari
5. Yaqinlar taklifi

---

## 10️⃣ XAVFSIZLIK

* Image saqlanmaydi
* Sensor data private
* GDPR ready

---

## ✅ NATIJA

Bu bosqichdan keyin:

* Backend to‘liq ishlaydi
* Signal tizimi mukammal
* Health logic tayyor

---

👉 Keyingi bosqich: **Frontend Architecture + Japanese WOW Design System**

---

# 🚀 BEACON APP — 3–7 BOSQICHLAR (YAGONA HUJJAT)

## 3️⃣ FRONTEND ARCHITECTURE (FLUTTER EMAS)

### ✅ TANLANGAN TEXNOLOGIYA: **KOTLIN MULTIPLATFORM (KMP) + SWIFTUI + JETPACK COMPOSE**

**Sabablar:**

* **Native performance** (health + sensorlar uchun juda muhim)
* Apple HealthKit / Google Health Connect bilan to‘liq integratsiya
* Uzoq muddatli product (5–10 yil)
* Flutter/WebView cheklovlari yo‘q

### Arxitektura

* **Shared logic:** Kotlin Multiplatform
* **iOS UI:** SwiftUI
* **Android UI:** Jetpack Compose
* **State management:** MVI (Unidirectional Data Flow)
* **Offline-first:** Firestore local cache

---

## 4️⃣ WOW JAPANESE DESIGN SYSTEM (UI / UX)

### 🎌 Dizayn falsafasi: *Ma* + *Kanso* + *Shibui*

**Asosiy tamoyillar:**

* Minimal, sokin, ishonch beruvchi
* Stresssiz ranglar
* Animatsiya — sekin va mazmunli

### 🎨 Ranglar

* Primary: #0F172A (Deep Indigo)
* Accent: #22C55E (Safe Green)
* Warning: #F97316
* Emergency: #DC2626
* Background: #F9FAFB

### ✨ Animatsiyalar

* Button press: haptic + soft scale
* Alert: pulsating halo
* Daily OK: zen-style fade

### 🧩 Asosiy ekranlar

* Home (Men yaxshiman)
* Health (Calories + Steps)
* Yaqinlarim
* Signal History
* News
* Profile

---

## 5️⃣ FIRESTORE DATABASE SCHEMA

### users/{uid}

```json
{
  name: string,
  email: string,
  phone: string,
  language: "en",
  createdAt: timestamp,
  subscription: {
    plan: "monthly | 3m | 6m | 12m",
    expiresAt: timestamp
  },
  referralCode: string
}
```

### dailyStats/{uid}/{date}

```json
{
  caloriesIn: number,
  caloriesOut: number,
  steps: number,
  distanceKm: number,
  netCalories: number
}
```

### alerts/{alertId}

```json
{
  uid: string,
  status: "created | ack | escalated",
  createdAt: timestamp
}
```

### relatives/{uid}/{relativeUid}

```json
{
  status: "pending | accepted | rejected"
}
```

### referrals/{code}

```json
{
  ownerUid: string,
  installs: number
}
```

### subscriptions/{uid}

```json
{
  plan: string,
  startAt: timestamp,
  endAt: timestamp,
  autoRenew: boolean
}
```

---

## 6️⃣ SUBSCRIPTION & REFERRAL LOGIC

### 💳 Tariflar

* Monthly — 1$
* 3 months — 2.7$
* 6 months — 5$
* 12 months — 9$

### Logika

* StoreKit (iOS)
* Google Play Billing
* Subscription Firestore’da mirror qilinadi

### 🔗 Referral

* Har user uchun unique link
* Link → Store → Install → referralCode saqlanadi
* Profile’da ko‘rinadi:

  * Nechta install
  * Nechta aktiv user

---

## 7️⃣ MULTI-LANGUAGE (i18n) ARXITEKTURA

### Asosiy til: 🇺🇸 English

### Qo‘llab-quvvatlanadi

* 🇨🇳 Chinese
* 🇯🇵 Japanese
* 🇰🇷 Korean
* 🇮🇳 Hindi
* 🇷🇺 Russian
* 🇺🇿 Uzbek

### Texnik yechim

* JSON based translations
* Key-based system
* Dynamic language switch
* Default → EN

```json
{
  "home.ok": "I'm OK",
  "alert.missed": "User did not respond"
}
```

---

## ✅ YAKUNIY HOLAT

Bu hujjat bilan:

* Backend ✔️
* Frontend ✔️
* Design ✔️
* DB ✔️
* Subscription ✔️
* Referral ✔️
* i18n ✔️

📌 **Beacon — MVP emas, real global product.**

Keyingi qadam: **Investor pitch / App Store material / Security audit**

---

# 🚀 BEACON APP — 8–12 BOSQICHLAR (SECURITY, FLOW, AI, INVESTOR, ADMIN)

## 8️⃣ SECURITY RULES (FIRESTORE + AUTH) — BANK DARAJASI

### 🔐 Asosiy tamoyillar

* Zero Trust
* Default deny
* User = only own data
* Audit log majburiy

### 🔑 Auth

* Email + Password
* Phone + OTP
* Google Sign-In
* Apple Sign-In (iOS majburiy)

### 📜 Firestore Rules (conceptual)

```js
rules_version = '2';
service cloud.firestore {
 match /databases/{db}/documents {
  match /users/{uid} {
   allow read, write: if request.auth.uid == uid;
  }
  match /dailyStats/{uid}/{date} {
   allow read, write: if request.auth.uid == uid;
  }
  match /relatives/{uid}/{rid} {
   allow read: if request.auth.uid == uid || request.auth.uid == rid;
   allow write: if request.auth.uid == uid;
  }
  match /admin/{doc} {
   allow read, write: if request.auth.token.admin == true;
  }
 }
}
```

### 🛡 Qo‘shimcha himoya

* Rate limiting (Cloud Functions)
* Anti-spam referral
* Encryption at rest (Firebase default)
* GDPR / Privacy by design

---

## 9️⃣ USER FLOW DIAGRAM (TO‘LIQ HAYOTIY SIKL)

### 🧭 ONBOARDING FLOW

1. Til tanlash
2. Register / Login
3. Profil (yosh, bo‘y, vazn)
4. Maqsad tanlash
5. Sensor ruxsatlari
6. Notification ruxsatlari
7. Yaqinlarim taklif

> ❗ Barchasi tugamasdan Home ochilmaydi

### 🔁 DAILY USE FLOW

* Push: "Are you OK?"
* Button: "I'm OK"
* Steps & calories auto sync
* Food photo → Yes/No consumed

### 🚨 EMERGENCY FLOW

* Javob yo‘q
* Push → SMS → Email → Telegram
* Yaqinlarga signal

---

## 🔟 AI LOGIC (GROQ AI)

### 🍱 CALORIE AI PIPELINE

1. Image capture
2. Preprocess (client-side)
3. Send to GROQ
4. Detect food + portion
5. Return calories
6. Ask: consumed? yes/no

### 🧠 GROQ PROMPT (SAMPLE)

```text
You are a nutrition expert.
Analyze the food image.
Return JSON only:
{
 foodName,
 calories,
 confidence
}
```

### 🎯 Accuracy strategiyasi

* Confidence < 0.7 → user confirmation
* Age + goal + weight context
* No image storage

---

## 1️⃣1️⃣ ADMIN PANEL (FIREBASE-BASED)

### 🖥 Texnologiya

* Web app (React + Firebase SDK)
* Firebase Hosting

### 🎛 Admin imkoniyatlari

* Users list
* Alerts history
* Subscription monitoring
* News publish
* Feedback review
* Referral analytics

---

## 1️⃣2️⃣ INVESTOR PITCH DECK (10–12 SLIDE)

### 📊 SLIDE STRUCTURE

1. Problem (Kodokushi)
2. Solution (Beacon)
3. Market size
4. Product demo
5. Technology
6. Business model
7. Traction (expected)
8. Competitive advantage
9. Roadmap
10. Team
11. Financials
12. Ask

---

## 🏁 YAKUNIY NATIJA

Beacon — bu:

* Health + Safety
* AI + Firebase
* Subscription SaaS
* Global market-ready

📌 **Barcha texnik va biznes hujjatlar tayyor.**
