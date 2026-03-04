🔐 BEACON APP
Firebase Firestore + Auth — Backend Architecture (V1)
1️⃣ AUTHENTICATION (Firebase Auth)
Qo‘llab-quvvatlanadi:

Email + Parol

Telefon raqam + OTP

Google Sign-In

Apple Sign-In (iOS majburiy)

User UID

Firebase avtomatik uid beradi → barcha tizim shunga bog‘lanadi

2️⃣ FIRESTORE COLLECTION STRUCTURE
🔹 users (asosiy foydalanuvchi)
users/{uid} {
  uid: string,
  fullName: string,
  email: string,
  phone: string,
  authProviders: ["email", "google", "apple", "phone"],

  language: "en", // default
  country: "UZ",
  timezone: "Asia/Tashkent",

  createdAt: timestamp,
  lastLoginAt: timestamp,

  onboardingCompleted: boolean,
  status: "active | suspended | deleted"
}

🔹 profiles (sog‘liq & shaxsiy sozlamalar)
profiles/{uid} {
  gender: "male | female | other",
  birthDate: date,
  heightCm: number,
  weightKg: number,

  emergencyMode: boolean,
  autoSOS: boolean,

  caloriesTarget: number,
  dailyCalories: number,

  updatedAt: timestamp
}

🔹 relatives (yaqinlar tizimi)
relatives/{docId} {
  ownerUid: string,
  relativeUid: string,
  relation: "father | mother | spouse | friend",
  status: "pending | accepted | rejected",

  inviteSentAt: timestamp,
  confirmedAt: timestamp
}

🧠 LOGIKA:

Owner → invite yuboradi

Relative → notification oladi

Relative → ACCEPT / REJECT

status=accepted bo‘lmaguncha signal yuborilmaydi

3️⃣ ALERT & SIGNAL SYSTEM (ENG MUHIM QISM)
🔹 alerts (barcha hodisalar)
alerts/{alertId} {
  uid: string,
  type: "health | sos | inactivity | calorie",
  trigger: "manual | auto | ai",

  severity: 1, // 1–5
  message: {
    en: string,
    ru: string,
    uz: string,
    ja: string,
    zh: string,
    ko: string,
    hi: string
  },

  status: "created | sent | acknowledged | resolved",

  createdAt: timestamp
}

🔹 Eskalatsiya ketma-ketligi (Cloud Function)
Bosqich Kanal Holat
1 Push Notification App ochiq/yopiq
2 Critical Push Grace period tugagach
3 Email Javob yo'q
4 Telegram / WhatsApp Eskalatsiya
5 Relatives Oxirgi chora

**Qoida:** SMS butunlay o'chirildi. Scheduled Cloud Functions (Server-side) orqali tekshirish.

⛔ Agar foydalanuvchi javob bermasa → avtomatik SOS

4️⃣ KALORIYA AI FLOW
🔹 foodLogs
foodLogs/{logId} {
  uid: string,
  imageUrl: string,
  detectedCalories: number,

  consumed: "yes | no | pending",
  confirmedAt: timestamp,

  createdAt: timestamp
}

🧠 LOGIKA:

User rasm oladi

AI kaloriya aniqlaydi

App so‘raydi: “Consumed?” → Yes / No

Yes → dailyCalories++

No → log bekor

5️⃣ SUBSCRIPTION & TARIFLAR
🔹 subscriptions
subscriptions/{uid} {
  plan: "monthly | 3m | 6m | yearly",
  startDate: timestamp,
  endDate: timestamp,
  autoRenew: boolean,
  status: "active | expired | canceled"
}

🧠 Cloud Function:

Har login → endDate tekshiriladi

Expired → premium feature o‘chadi

6️⃣ REFERRAL SYSTEM (TAKRORLANMAS HAVOLA)
🔹 referrals
referrals/{code} {
  ownerUid: string,
  createdAt: timestamp,
  totalInstalls: number
}

🔹 referralInstalls
referralInstalls/{installId} {
  referralCode: string,
  newUserUid: string,
  installedAt: timestamp
}

📍 QAYERDA KO‘RINADI?

Profile → “My Referral”

Analytics → installs count

7️⃣ SYSTEM NEWS & FEEDBACK
🔹 systemNews
systemNews/{newsId} {
  title: map(language),
  content: map(language),
  publishedAt: timestamp
}

🔹 feedback
feedback/{id} {
  uid: string,
  rating: 1-5,
  message: string,
  createdAt: timestamp
}

8️⃣ SECURITY RULES (QISQA)
match /users/{uid} {
  allow read, write: if request.auth.uid == uid;
}

Relatives → ikki tomonli tekshiruv

Alerts → faqat system yozadi

Referrals → read only

9️⃣ FRONTEND TEXNOLOGIYA (Flutter EMAS ❌)
🔥 Tavsiya:

**Kotlin Multiplatform (KMP)**

**Sabablar:**

* Native performance
* HealthKit / Health Connect integratsiyasi
* Uzoq muddatli barqarorlik
