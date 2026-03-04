const admin = require('firebase-admin');

// We use the project ID from the user info
const projectId = 'beacon-f1364';

if (!admin.apps.length) {
    admin.initializeApp({
        projectId: projectId
    });
}

const db = admin.firestore();

async function scan() {
    console.log("--- Scanning Users Collection ---");
    const users = await db.collection('users').get();
    users.forEach(doc => {
        console.log(`User ID: ${doc.id}`);
    });

    console.log("\n--- Scanning TG Mappings ---");
    const mappings = await db.collection('tgMappings').get();
    mappings.forEach(doc => {
        console.log(`Mapping ${doc.id} -> ${doc.data().userId}`);
    });
}

scan().catch(e => {
    console.error("Error during scan:", e.message);
    process.exit(1);
});
