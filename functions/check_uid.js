const admin = require('firebase-admin');

if (!admin.apps.length) {
    admin.initializeApp({
        projectId: 'beacon-f1364'
    });
}

const db = admin.firestore();

async function checkIds(uidToCheck) {
    console.log(`Checking UID: ${uidToCheck}`);
    const userDoc = await db.collection('users').doc(uidToCheck).get();
    if (userDoc.exists) {
        console.log("MATCH FOUND for document ID:", userDoc.id);
        const tgContacts = await db.collection('users').doc(userDoc.id).collection('telegramContacts').get();
        console.log(`Contacts in subcollection: ${tgContacts.size}`);
        tgContacts.forEach(doc => {
            console.log(` - Contact ${doc.id}:`, doc.data());
        });
    } else {
        console.log("NO DOCUMENT FOUND with that exact ID.");

        // Try listing all users to find similar ones
        const allUsers = await db.collection('users').get();
        console.log("Listing all user IDs to check for case issues:");
        allUsers.forEach(doc => {
            console.log(`- ${doc.id}`);
            if (doc.id.toLowerCase() === uidToCheck.toLowerCase()) {
                console.log(`  ^^ SIMILAR ID (Case Differs) Found!`);
            }
        });
    }
}

const uid = process.argv[2] || "ScyGV0Hxg3MDfPVMqLIOAuY4sDm1";
checkIds(uid).catch(console.error);
