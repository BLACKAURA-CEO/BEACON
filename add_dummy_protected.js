const admin = require("firebase-admin");
const serviceAccount = require("./functions/serviceAccountKey.json");

admin.initializeApp({
    credential: admin.credential.cert(serviceAccount)
});

const db = admin.firestore();
const protectorUid = "ScyGV0Hxg3MDfPVMqLiOAuY4sDm1"; // App UID

async function addDummyProtected() {
    const dummyUid = "DUMMY_USER_123";

    // 1. Add mapping
    await db.collection("protected").document(protectorUid)
        .collection("members").document(dummyUid).set({
            uid: dummyUid,
            email: "dummy@family.com",
            fullName: "Arslan Xan (Junior)",
            addedAt: Date.now()
        });

    // 2. Add fake health data for today
    const today = new Date().toISOString().split('T')[0];

    await db.collection("steps").document(dummyUid)
        .collection("daily").document(today).set({
            steps: 8420,
            lastUpdated: Date.now()
        });

    await db.collection("dailyStats").document(dummyUid)
        .collection("dates").document(today).set({
            caloriesIn: 1250,
            date: today
        });

    console.log("Dummy protected person added for monitoring.");
}

addDummyProtected();
