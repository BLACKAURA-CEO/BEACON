# 🚀 BEACON APP — 2-BOSQICH

## Cloud Functions, Signal Kanallari va Eskalatsiya Logikasi (Firebase Only)

---

## 1️⃣ TEXNOLOGIK STACK (BACKEND)

* **Firebase Cloud Functions** — Node.js + TypeScript
* **Firebase Firestore** — real‑time data
* **Firebase Auth** — identifikatsiya
* **Firebase Cloud Messaging (FCM)** — push notification
* **Twilio** — SMS
* **Telegram Bot API** — messenjerdagi signal
* **Email (SendGrid)** — email xabarlar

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

### 📩 2. SMS (Twilio)

**Qachon:**

* Push javobsiz qolsa

**Logika:**

* Telefon raqam `users.phone`
* SMS ichida **SOS link + code**
* 30 soniya javob kutish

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

```ts
onCreateAlert(alert) {
  sendPush();
  wait(30s);
  if (!ack) sendSMS();
  wait(30s);
  if (!ack) sendEmail();
  wait(30s);
  if (!ack) sendTelegram();
  wait(30s);
  if (!ack) notifyRelatives();
}
```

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
