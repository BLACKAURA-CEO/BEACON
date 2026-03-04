const admin = require('firebase-admin');

if (!admin.apps.length) {
    admin.initializeApp({
        projectId: 'beacon-f1364'
    });
}

const db = admin.firestore();

async function checkUserData() {
    console.log('\n=== USER DATA CHECK ===\n');

    const uid = "ScyGV0Hxg3MDfPVMqLIOAuY4sDm1";
    const userDoc = await db.collection('users').doc(uid).get();

    if (!userDoc.exists) {
        console.log('User not found!');
        return;
    }

    const userData = userDoc.data();
    const now = Date.now();

    console.log('User:', userData.fullName || userData.name);
    console.log('\nTelegram Data:');
    console.log('  telegramChatId:', userData.telegramChatId);
    console.log('  telegramUsername:', userData.telegramUsername);
    console.log('  telegramLinkedAt:', userData.telegramLinkedAt ? new Date(userData.telegramLinkedAt) : 'Not set');

    console.log('\nInterval Data:');
    console.log('  checkInIntervalMinutes:', userData.checkInIntervalMinutes || 'Not set (default 1440)');
    console.log('  lastCheckInTimestamp:', userData.lastCheckInTimestamp ? new Date(userData.lastCheckInTimestamp) : 'Not set');

    if (userData.lastCheckInTimestamp) {
        const timeDiffMinutes = (now - userData.lastCheckInTimestamp) / (1000 * 60);
        const intervalMinutes = userData.checkInIntervalMinutes || 1440;
        console.log('\nTime Analysis:');
        console.log('  Time since last check-in:', timeDiffMinutes.toFixed(2), 'minutes');
        console.log('  Configured interval:', intervalMinutes, 'minutes');
        console.log('  Should alert?', timeDiffMinutes >= intervalMinutes ? 'YES ✅' : 'NO ❌');
    }

    console.log('\n=== ALERTS CHECK ===\n');
    const alertsSnapshot = await db.collection('alerts')
        .where('uid', '==', uid)
        .orderBy('createdAt', 'desc')
        .limit(5)
        .get();

    console.log('Recent alerts:', alertsSnapshot.size);
    alertsSnapshot.forEach(doc => {
        const alert = doc.data();
        console.log(`  - ${doc.id}:`, {
            status: alert.status,
            createdAt: new Date(alert.createdAt),
            telegramSent: alert.telegramSent
        });
    });
}

checkUserData().catch(console.error);
