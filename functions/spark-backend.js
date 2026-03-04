/**
 * BEACON SPARK BACKEND (v1.0)
 * ---------------------------
 * This script replaces Firebase Cloud Functions to allow
 * the BEACON app to run on the FREE Spark plan.
 * 
 * Features:
 * 1. Telegram Long Polling (No Webhook required)
 * 2. Periodic Inactivity Check (Replaces Cron/Scheduled functions)
 * 3. Real-time Notification Dispatch (Replaces Triggers)
 */

const admin = require("firebase-admin");
const fetch = require("node-fetch"); // Use 'import' if Node 18+

// 1. INITIALIZE FIREBASE
// You MUST download serviceAccountKey.json from Firebase Console:
// Project Settings -> Service Accounts -> Generate New Private Key
const serviceAccount = require("./serviceAccountKey.json");

admin.initializeApp({
    credential: admin.credential.cert(serviceAccount)
});

const db = admin.firestore();
const fcm = admin.messaging();
const TELEGRAM_TOKEN = "8597659264:AAExdI66hcHuWSt5QzJs8EdpoCdlmMDbnyM";

console.log("🚀 BEACON Spark Backend is starting...");

// ---------------------------------------------------------------------------
// A. INACTIVITY WATCHER (Checks every 15 minutes)
// ---------------------------------------------------------------------------
async function runEscalationCheck() {
    console.log(`[Watcher] Running check at ${new Date().toISOString()}`);
    const now = Date.now();
    const oneDayMillis = 24 * 60 * 60 * 1000;
    const gracePeriodMillis = 2 * 60 * 60 * 1000;

    try {
        // 1. Detect Inactive Users (Stage 0 -> 1)
        const cutoffTime = now - oneDayMillis;
        const usersSnapshot = await db.collection("users")
            .where("status", "==", "safe")
            .where("lastSignalTimestamp", "<", cutoffTime)
            .get();

        for (const doc of usersSnapshot.docs) {
            const userId = doc.id;
            const userData = doc.data();
            const interval = userData.checkInIntervalMinutes * 60 * 1000 || oneDayMillis;

            if (now - userData.lastSignalTimestamp > interval) {
                console.log(`[Escalation] User ${userId} (${userData.fullName}) inactive. Creating alert.`);

                const alertRef = db.collection("alerts").doc();
                await alertRef.set({
                    uid: userId,
                    status: "sent",
                    stage: 1,
                    createdAt: now,
                    sentAt: now,
                    intervalMinutes: userData.checkInIntervalMinutes || 1440
                });

                await db.collection("users").doc(userId).update({ status: "alerted" });
            }
        }

        // 2. Escalate Ignored Alerts (Stage 1 -> 2)
        const alertsSnapshot = await db.collection("alerts")
            .where("status", "==", "sent")
            .where("createdAt", "<", now - gracePeriodMillis)
            .get();

        for (const doc of alertsSnapshot.docs) {
            const alertData = doc.data();
            if (alertData.stage === 1) {
                console.log(`[Escalation] Alert ${doc.id} ignored. Escalating to Relatives.`);
                await doc.ref.update({ stage: 2, escalatedAt: now });
            }
        }
    } catch (e) {
        console.error("[Watcher] Error:", e);
    }
}

// Start the watcher loop
setInterval(runEscalationCheck, 15 * 60 * 1000); // 15 mins
runEscalationCheck(); // Run once on start

// ---------------------------------------------------------------------------
// B. NOTIFICATION DISPATCHER (Real-time Listener)
// ---------------------------------------------------------------------------
db.collection("alerts").onSnapshot(snapshot => {
    snapshot.docChanges().forEach(async (change) => {
        if (change.type === "added" || change.type === "modified") {
            const alertData = change.doc.data();
            const alertId = change.doc.id;

            if (alertData.status === "sent" && !alertData.notified) {
                await dispatchNotifications(alertId, alertData);
                await change.doc.ref.update({ notified: true });
            }
        }
    });
});

async function dispatchNotifications(alertId, data) {
    const userId = data.uid;
    const stage = data.stage;

    const userDoc = await db.collection("users").doc(userId).get();
    const userData = userDoc.data();
    if (!userData) return;

    const message = stage === 1
        ? `⚠️ Are you OK? No activity for ${data.intervalMinutes} mins.`
        : `🚨 EMERGENCY: ${userData.fullName} has not checked in!`;

    // 1. FCM Push
    if (userData.fcmToken) {
        try {
            await fcm.send({ token: userData.fcmToken, notification: { title: "BEACON Alert", body: message } });
        } catch (e) { }
    }

    // 2. Telegram SELF
    if (userData.telegramChatId) {
        await sendTelegram(userData.telegramChatId, message);
    }

    // 3. Telegram RELATIVES (Stage 2)
    if (stage === 2) {
        const relatives = await db.collection("relatives").doc(userId).collection("trusted").get();
        relatives.forEach(async rel => {
            const relDoc = await db.collection("users").doc(rel.id).get();
            const relData = relDoc.data();
            if (relData && relData.telegramChatId) {
                await sendTelegram(relData.telegramChatId, `🚨 EMERGENCY: Your relative ${userData.fullName} needs help!`);
            }
        });
    }
}

// ---------------------------------------------------------------------------
// C. TELEGRAM LONG POLLING BOT
// ---------------------------------------------------------------------------
let lastUpdateId = 0;

async function pollTelegram() {
    const url = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/getUpdates?offset=${lastUpdateId + 1}&timeout=30`;
    try {
        const response = await fetch(url);
        const data = await response.json();

        if (data.ok && data.result.length > 0) {
            for (const update of data.result) {
                lastUpdateId = update.update_id;
                await handleUpdate(update);
            }
        }
    } catch (e) {
        console.error("[TG] Polling Error:", e.message);
    }
    setTimeout(pollTelegram, 1000); // Poll again
}

async function handleUpdate(update) {
    if (!update.message) return;
    const chatId = update.message.chat.id;
    const text = update.message.text || "";

    console.log(`[TG] Message from ${chatId}: ${text}`);

    if (text.startsWith("/start")) {
        // Simplified Logic: Show Status
        const mapping = await db.collection("tgMappings").doc(String(chatId)).get();
        if (mapping.exists) {
            await sendTelegram(chatId, "✅ Your BEACON account is linked and monitored.");
        } else {
            await sendTelegram(chatId, "🛡️ Welcome to BEACON. Please link your account within the app.");
        }
    }
    // Add more command handlers here (linking, etc.)
}

async function sendTelegram(chatId, text) {
    const url = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/sendMessage`;
    try {
        await fetch(url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ chat_id: chatId, text, parse_mode: "HTML" })
        });
    } catch (e) { }
}

pollTelegram();
