# BEACON ("I'm OK") — VERSION 1.0

## FULL ENTERPRISE PRODUCT SPECIFICATION (FINAL – AUTH & LANGUAGE EXTENDED)

---

## 1. Product Vision (Final)

**Beacon** — bu xavfsizlik, sog‘liq va ijtimoiy ishonchni birlashtirgan global **Life‑Signal Platforma**. Ilova foydalanuvchi jim bo‘lsa, harakat qilmasa yoki sog‘liq signallari pasaysa, avtomatik tarzda yaqinlarni va tizimlarni ogohlantiradi.

> Asosiy tamoyil: **"Signal yo‘q — xavf bor"**

Beacon 1.0 — MVP emas, balki to‘liq funksional, production‑ready mahsulot.

---

## 2. Asosiy Ilova Tili va Ko‘p Tillilik (i18n / l10n)

### Asosiy til (default)

* 🇺🇸 **English**

### To‘liq qo‘llab‑quvvatlanadigan tillar (UI + onboarding + xabarlar)

* 🇨🇳 Chinese (Simplified)
* 🇯🇵 Japanese
* 🇰🇷 Korean
* 🇮🇳 Hindi
* 🇷🇺 Russian
* 🇺🇿 Uzbek

### Lokalizatsiya tamoyillari

* Barcha matnlar serverdan boshqariladi
* Barcha matnlar serverdan boshqariladi
* Push, Email va Messenger xabarlari ham tanlangan tilda
* Fallback tili — English

---

## 3. Texnologik Stack (Final qaror)

### Frontend (Flutter EMAS)

**Kotlin Multiplatform (KMP)**

* Android: Jetpack Compose
* iOS: SwiftUI

### Backend (Firebase‑only)

* Firebase Authentication
* Cloud Firestore
* Firebase Cloud Functions (TypeScript)
* Firebase Cloud Messaging
* Firebase Dynamic Links

---

## 4. Ro‘yxatdan O‘tish (Registration) — TO‘LIQ LOGIKA

Foydalanuvchi quyidagi usullardan istalganini tanlay oladi:

### 4.1 Email orqali

* Ism (required)
* Email
* Parol

### 4.2 Telefon raqam orqali

* Ism (required)
* Telefon raqam
* SMS tasdiqlash (OTP)
* Parol

### 4.3 Google Account (Android / iOS)

* Google Sign‑In
* Ism va email avtomatik olinadi

### 4.4 Apple ID (iOS majburiy)

* Sign in with Apple
* Email (private relay ham qo‘llab‑quvvatlanadi)

❗ Har bir foydalanuvchi uchun **unique Beacon ID** yaratiladi

---

## 5. Tizimga Kirish (Login) Variantlari

* Email + Parol
* Telefon + OTP
* Telefon + Parol
* Google Account
* Apple ID

Security:

* Device binding
* Suspicious login alert

---

## 6. Birinchi Kirishdagi Majburiy Yo‘naltiruvchi (Smart Onboarding)

Ilova foydalanuvchini **qadam‑baqadam majburiy tarzda** sozlab oladi:

1️⃣ Profil (yosh, jins, bo‘y, vazn)
2️⃣ Maqsad (ozish, semirish, sog‘lom)
3️⃣ Check‑in vaqt(lar)i
4️⃣ Sensorlarga ruxsat
5️⃣ Signal kanallari
6️⃣ Yaqinlar qo‘shish

> Ushbu bosqichlar tugamaguncha asosiy ekran ochilmaydi

---

## 7. Kaloriya va Ovqat Moduli (Final)

### 7.1 Surat asosida aniqlash

* Kamera yoki galereya
* Surat RAM’da ishlanadi
* Hech qayerda saqlanmaydi

### 7.2 Tasdiqlash

AI natijadan keyin:

❓ *"Bu ovqat iste’mol qilindimi?"*

* ✅ Ha → balansga qo‘shiladi
* ❌ Yo‘q → faqat log

---

## 8. Sensorlar va Qadamlar

* Accelerometer
* Gyroscope
* Pedometer

Kunlik hisob:

* Qadamlar
* Masofa
* Sarflangan kaloriya

---

## 9. Signal Kanallari — Batafsil Funksional Mantiq

1️⃣ Push Notification — birinchi signal (Grace Period)
2️⃣ Critical Alert — javobsiz qolsa
3️⃣ Email — rasmiy bildirishnoma
4️⃣ Messenger — Telegram / WhatsApp bot
5️⃣ Relatives — oxirgi chora (Parallel eskalatsiya)

**Qoida:** SMS ishlatilmaydi (xarajatni optimallashtirish). Dead Man's Switch — Server tomonda ishlaydi.

---

## 10. Yaqinlarim Moduli — Ikki Tomonlama Tasdiqlash

1. Taklif yuboriladi
2. Qabul qiluvchi bildirishnoma oladi
3. Ilovada tasdiqlaydi
4. Aloqa faollashadi

Ko‘rinadigan ma’lumotlar:

* Status
* Qadamlar
* Kaloriya balansi

---

## 11. Yangiliklar va Fikr Bildirish

* System News (push + in‑app)
* Feedback (text + rating)

---

## 12. Tariflar va Obuna

* 1 oy
* 3 oy
* 6 oy
* 12 oy

Har birida:

* Amal qilish muddati
* Auto‑renew
* History

---

## 13. Referral (Taklif Havolalari)

* Firebase Dynamic Link
* Har foydalanuvchiga unique link

Ko‘rinadi:

* Profil → Takliflar
* Nechta foydalanuvchi qo‘shilgan

---

## 14. Privacy & Security

* GDPR ready
* No image storage
* GDPR ready
* No image storage
* Minimal data

### ⚖️ HUQUQIY JAVOBGARLIK (DISCLAIMER)

**"BEACON — tibbiy yoki qutqaruv xizmati emas. Biz faqat axborot yetkazuvchi vositamiz. Texnik nosozliklar, internet yo'qligi yoki boshqa sabablar tufayli xabar yetib bormasligi uchun javobgar emasmiz."**
(Bu matn ro'yxatdan o'tishda katta harflar bilan ko'rsatiladi).

---

## 15. Beacon 1.0 Yakuniy Ta’rif

**Beacon — bu jimlikni xavf deb biladigan, harakatni hayot deb tushunadigan va yaqinlarni o‘z vaqtida ogohlantiradigan global raqamli platforma.**
