const admin = require('firebase-admin');

if (!admin.apps.length) {
    admin.initializeApp({
        projectId: 'beacon-f1364'
    });
}

const db = admin.firestore();
// Use the exact UID seen in logs/screenshots: ScyGV0Hxg3MDfPVMqLiOAuY4sDm1
const protectorUid = "ScyGV0Hxg3MDfPVMqLiOAuY4sDm1";

async function addDummyProtected() {
    const dummyUid = "DUMMY_USER_123";

    console.log(`Adding dummy protected person for: ${protectorUid}`);

    // 1. Add mapping
    // "protected/{userId}/members/{memberUid}"
    await db.collection("protected").doc(protectorUid)
        .collection("members").doc(dummyUid).set({
            uid: dummyUid,
            email: "dummy@family.com",
            fullName: "Arsland (Junior)",
            addedAt: Date.now()
        });

    console.log(" - Added to protected/members");

    // 2. Add fake health data for TODAY
    const now = new Date();
    // Format YYYY-MM-DD
    const today = now.toISOString().split('T')[0];

    console.log(` - Seeding data for date: ${today}`);

    await db.collection("steps").doc(dummyUid)
        .collection("daily").doc(today).set({
            steps: 8420,
            lastUpdated: Date.now()
        });

    console.log(" - Added steps");

    await db.collection("dailyStats").doc(dummyUid)
        .collection("dates").doc(today).set({
            caloriesIn: 1250,
            caloriesOut: 450,
            netCalories: 800,
            date: today
        });

    console.log(" - Added calories");

    console.log("Dummy protected person added successfully.");
}

addDummyProtected().catch(console.error);
