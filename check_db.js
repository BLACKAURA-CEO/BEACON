const admin = require('firebase-admin');
const serviceAccount = require('./serviceAccountKey.json'); // I'll need to find where this is or use default

if (!admin.apps.length) {
    admin.initializeApp({
        credential: admin.credential.applicationDefault(), // This works if they are logged in via firebase cli
        projectId: 'beacon-f1364'
    });
}

const db = admin.firestore();

async function checkUser(uid) {
    console.log(`Checking user: ${uid}`);
    const userDoc = await db.collection('users').doc(uid).get();
    if (!userDoc.exists) {
        console.log("User not found!");
        return;
    }
    console.log("User Data:", userDoc.data());

    const tgContacts = await db.collection('users').doc(uid).collection('telegramContacts').get();
    console.log(`Telegram Contacts Count: ${tgContacts.size}`);
    tgContacts.forEach(doc => {
        console.log(`Contact ${doc.id}:`, doc.data());
    });
}

async function listAll() {
    const users = await db.collection('users').get();
    console.log(`Total users: ${users.size}`);
    for (const doc of users.docs) {
        const contacts = await db.collection('users').doc(doc.id).collection('telegramContacts').get();
        console.log(`User ${doc.id}: ${contacts.size} contacts`);
    }
}

const uid = process.argv[2];
if (uid) {
    checkUser(uid).catch(console.error);
} else {
    listAll().catch(console.error);
}
