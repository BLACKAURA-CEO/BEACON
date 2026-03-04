import * as functions from "firebase-functions";
import * as admin from "firebase-admin";

if (!admin.apps.length) {
    admin.initializeApp();
}

const db = admin.firestore();
const fcm = admin.messaging();

// ---------------------------------------------------------------------------
// 1. SIGNAL TRIGGER
// ---------------------------------------------------------------------------
export const onSignalCreated = functions.firestore
    .document("signals/{docId}")
    .onCreate(async (snapshot, context) => {
        const data = snapshot.data();
        const userId = data.userId;
        const timestamp = data.timestamp;

        if (!userId) return null;

        console.log(`[Signal] Received from ${userId}`);

        try {
            await db.collection("users").doc(userId).set({
                lastSignalTimestamp: timestamp,
                status: "safe",
                lastUpdated: Date.now()
            }, { merge: true });
        } catch (e) {
            console.error(`Error updating user ${userId}:`, e);
        }

        return null;
    });

// ---------------------------------------------------------------------------
// 2. ESCALATION ENGINE (CRON JOB)
// ---------------------------------------------------------------------------
// Checks every 60 mins. Logic:
// - If "safe" & inactive > 24h -> Create Alert (Stage 1: Warn User)
// - If "alerted" & created > 2h ago -> Escalate (Stage 2: Notify Relatives)
export const checkDeadManSwitch = functions.pubsub
    .schedule("every 60 minutes")
    .onRun(async (context) => {
        const now = Date.now();
        const oneDayMillis = 24 * 60 * 60 * 1000;
        const gracePeriodMillis = 2 * 60 * 60 * 1000; // 2 hours wait after first alert

        console.log(`[EscalationEngine] Running check at ${new Date().toISOString()}`);

        const batch = db.batch();
        let opsCount = 0;

        // --- PART A: DETECT NEW DANGERS (Stage 0 -> Stage 1) ---
        const cutoffTime = now - oneDayMillis;
        const safeUsersSnapshot = await db.collection("users")
            .where("status", "==", "safe")
            .where("lastSignalTimestamp", "<", cutoffTime)
            .get();

        for (const doc of safeUsersSnapshot.docs) {
            const userId = doc.id;
            // Secondary Check: Did they log Calorie/Steps today?
            // (If they forgot the button but used the app, they are safe)
            const isActuallyActive = await checkRecentActivity(userId);

            if (!isActuallyActive) {
                console.log(`[Escalation] User ${userId} inactive > 24h. Triggering STAGE 1.`);

                // Create Alert
                const alertRef = db.collection("alerts").doc();
                batch.set(alertRef, {
                    userId: userId,
                    status: "created", // active
                    stage: 1,
                    createdAt: Date.now(),
                    reason: "inactivity_24h"
                });

                // Update User Status
                const userRef = db.collection("users").doc(userId);
                batch.update(userRef, { status: "alerted" });
                opsCount++;
            }
        }

        // --- PART B: ESCALATE EXISTING DANGERS (Stage 1 -> Stage 2) ---
        // Find alerts that are still 'active' (not acknowledged) and older than Grace Period
        // Note: In a real app, you'd filter by 'createdAt' in the query.
        const activeAlertsSnapshot = await db.collection("alerts")
            .where("status", "==", "created")
            .where("stage", "==", 1)
            .get();

        for (const doc of activeAlertsSnapshot.docs) {
            const data = doc.data();
            // Check if 2 hours passed
            const createdTime = data.createdAt.toDate().getTime();
            if (now - createdTime > gracePeriodMillis) {
                const userId = data.userId;
                console.log(`[Escalation] Alert ${doc.id} (User ${userId}) ignored for 2h. Triggering STAGE 2 (Relatives).`);

                // Mark as Esclated
                batch.update(doc.ref, {
                    stage: 2,
                    escalatedAt: Date.now()
                });

                // Trigger the notification function (could be done here, but triggers are cleaner)
                // We will rely on onAlertUpdated or just trigger it via a helper function if needed.
                // For now, let's update the doc, and have a trigger listen to changes.
                opsCount++;
            }
        }

        if (opsCount > 0) await batch.commit();
        return null;
    });

// ---------------------------------------------------------------------------
// 3. NOTIFICATION HANDLER
// ---------------------------------------------------------------------------
export const onAlertChanged = functions.firestore
    .document("alerts/{alertId}")
    .onWrite(async (change) => {
        const newData = change.after.exists ? change.after.data() : null;
        const oldData = change.before.exists ? change.before.data() : null;

        if (!newData) return null; // Deleted

        const userId = newData.userId;
        const stage = newData.stage;
        const prevStage = oldData ? oldData.stage : 0;

        // NEW ALERT (Stage 1) -> Notify User
        if (stage === 1 && prevStage !== 1) {
            await notifyUser(userId, "Are you OK? ⚠️", "No activity detected for 24h. Please tap I'M OK.");
        }

        // ESCALATED ALERT (Stage 2) -> Notify Relatives
        if (stage === 2 && prevStage !== 2) {
            console.log(`[Notify] Escalating ${userId} to RELATIVES & EXTERNAL CONTACTS.`);
            await notifyRelativesAndExternal(userId);
        }

        return null;
    });

// --- HELPERS ---

async function checkRecentActivity(userId: string): Promise<boolean> {
    const today = new Date().toISOString().split('T')[0];

    // 1. Check Steps (steps/{userId}/daily/{today})
    const stepsDoc = await db.collection("steps").doc(userId).collection("daily").doc(today).get();
    if (stepsDoc.exists) {
        const steps = stepsDoc.data()?.steps || 0;
        if (steps > 100) {
            console.log(`[ActivityCheck] User ${userId} has walk activity today (${steps} steps). SAFE.`);
            return true;
        }
    }

    // 2. Check Calories (dailyStats/{userId}/dates/{today})
    const caloriesDoc = await db.collection("dailyStats").doc(userId).collection("dates").doc(today).get();
    if (caloriesDoc.exists) {
        const calories = caloriesDoc.data()?.caloriesIn || 0;
        if (calories > 0) {
            console.log(`[ActivityCheck] User ${userId} has calorie activity today (${calories} kcal). SAFE.`);
            return true;
        }
    }

    return false;
}

async function notifyUser(userId: string, title: string, body: string) {
    const userDoc = await db.collection("users").doc(userId).get();
    const token = userDoc.data()?.fcmToken;
    if (token) {
        await fcm.send({
            token: token,
            notification: { title, body }
        });
    }
}

// Note: Node.js 18+ has native fetch. If older, we'd need 'node-fetch'.
// We are on Node 22 (engines config), so fetch is available globally.

const TELEGRAM_TOKEN = "8597659264:AAExdI66hcHuWSt5QzJs8EdpoCdlmMDbnyM";

// ---------------------------------------------------------------------------
// 4. TELEGRAM BOT WEBHOOK
// ---------------------------------------------------------------------------
// URL to set: https://us-central1-<PROJECT-ID>.cloudfunctions.net/telegramWebhook
export const telegramWebhook = functions.https.onRequest(async (req, res) => {
    try {
        const update = req.body;
        console.log("TG Webhook received:", JSON.stringify(update));

        if (!update) {
            res.status(400).send("No body");
            return;
        }

        if (update.message) {
            const chatId = update.message.chat.id;
            const text = update.message.text || "";
            console.log(`[TG] Message from ${chatId}: ${text}`);

            if (text.startsWith("/start")) {
                const args = text.split(" ");
                if (args.length > 1) {
                    const linkCode = args[1];
                    console.log(`RECEIVED /start with linkCode: "${linkCode}"`);
                    await handleTelegramLink(chatId, linkCode, update.message.from);
                } else {
                    // SMART LOGIC: Check if user is ALREADY linked
                    console.log("[SMART LOGIC] Checking if user is linked...");
                    try {
                        const mappingDoc = await db.collection("tgMappings").doc(String(chatId)).get();

                        if (mappingDoc.exists) {
                            console.log("[SMART LOGIC] User found in mappings.");
                            // User is already linked - Show Dashboard
                            const userId = mappingDoc.data()?.userId;
                            const userDoc = await db.collection("users").doc(userId).get();
                            const userName = userDoc.data()?.fullName || "Foydalanuvchi";

                            const dashboardMsg = `📊 <b>BEACON — Status: Aktiv</b>\n\n👤 <b>Bog'langan:</b> ${userName}\n✅ <b>Xavfsizlik:</b> Nazorat ostida\n\nSizning Telegram hisobingiz BEACON tizimiga muvaffaqiyatli ulangan. Xavf aniqlanganda bot darhol signal beradi.`;
                            await sendTelegramMessage(chatId, dashboardMsg);
                        } else {
                            console.log("[SMART LOGIC] User NOT found. Sending promo.");
                            // Guest User - Show Promotion / Instructions
                            const promo = `🛡️ <b>BEACON — Xavfsizlik Tizimi</b>\n\nSizning Telegram hisobingiz hali BEACON ilovasiga bog'lanmagan.\n\n🔗 <b>Bog'lanish uchun:</b>\n1. BEACON ilovasini oching.\n2. <b>"Trusted Network" (Yaqinlar)</b> bo'limiga o'ting.\n3. <b>"Link My Telegram"</b> tugmasini bosing va hosil bo'lgan havolani tasdiqlang.\n\n<i>Agar bu xabarni ilovadan o'tganingizdan keyin ko'rayotgan bo'lsangiz, iltimos qaytadan urinib ko'ring yoki havolani nusxalab, shu yerga yuboring.</i>`;
                            await sendTelegramMessage(chatId, promo);
                        }
                    } catch (error) {
                        console.error("[SMART LOGIC] Error:", error);
                        await sendTelegramMessage(chatId, "⚠️ Tizimda vaqtincha xatolik. Iltimos, keyinroq urinib ko'ring.");
                    }
                }
            } else if (update.message.contact) {
                await handleTelegramContact(chatId, update.message.contact);
            }
        }

        // Handle callback queries (button presses)
        if (update.callback_query) {
            const callbackQuery = update.callback_query;
            const data = callbackQuery.data;
            const chatId = callbackQuery.message.chat.id;
            console.log(`[TG] Callback from ${chatId}: ${data}`);

            if (chatId && data) {
                // Check if it's a guardian confirmation callback
                if (data.startsWith("guardian_confirm_")) {
                    const parts = data.split("_");
                    if (parts.length === 4) {
                        const alertId = parts[2];
                        const guardianUid = parts[3];
                        await handleGuardianConfirmation(alertId, guardianUid, callbackQuery);
                    }
                }
                // Check if it's a check-in callback
                else if (data.startsWith("checkin_")) {
                    const parts = data.split("_");
                    if (parts.length === 3) {
                        const userId = parts[1];
                        const alertId = parts[2];
                        await handleCheckInCallback(userId, alertId, callbackQuery);
                    }
                } else {
                    // Existing callback handler
                    await handleCallbackQuery(chatId, data, callbackQuery);
                }
            }
        }

        res.sendStatus(200);
    } catch (error) {
        console.error("CRITICAL WEBHOOK ERROR:", error);
        res.status(500).send("Internal Server Error");
    }
});

async function handleTelegramLink(chatId: number, linkCode: string, telegramUser: any = {}) {
    console.log(`[TG Link] Attempting link with code: ${linkCode}`);

    let linkType = "";
    let targetUserId = "";

    // 1. Check for Magic Link (L_XXXXXX format)
    if (linkCode.startsWith("L_")) {
        const shortCode = linkCode.substring(2);
        const codeDoc = await db.collection("linkCodes").doc(shortCode).get();

        if (!codeDoc.exists || (Date.now() - (codeDoc.data()?.createdAt?.toMillis() || 0) > 15 * 60 * 1000)) {
            await sendTelegramMessage(chatId, "❌ <b>Link muddati tugagan.</b>\n\nIltimos, BEACON ilovasidan yangi link oling.");
            return;
        }

        const codeData = codeDoc.data();
        linkType = codeData?.type || "SELF";
        targetUserId = codeData?.userId || "";

        // Cleanup code
        await db.collection("linkCodes").doc(shortCode).delete();
    } else {
        // Fallback to legacy format: "SELF_{userId}" or "GUARD_{protectedUserId}"
        // Robust extraction ensuring we get the full ID even if it contains underscores (though unlikely for Auth UIDs)
        const firstUnderscore = linkCode.indexOf('_');
        if (firstUnderscore > -1) {
            linkType = linkCode.substring(0, firstUnderscore);
            targetUserId = linkCode.substring(firstUnderscore + 1);
        } else {
            // Invalid format fallback
            console.error(`[TG Link] Invalid code format: ${linkCode}`);
            await sendTelegramMessage(chatId, "❌ Xatolik: Noto'g'ri link formati.");
            return;
        }
    }

    if (!targetUserId) {
        await sendTelegramMessage(chatId, "❌ Xatolik: Noto'g'ri link formati.");
        return;
    }

    // Resolve user details
    let userDoc = await db.collection("users").doc(targetUserId).get();
    if (!userDoc.exists) {
        try {
            const userRecord = await admin.auth().getUser(targetUserId);
            await db.collection("users").doc(targetUserId).set({
                fullName: userRecord.displayName || "BEACON User",
                email: userRecord.email || "",
                createdAt: Date.now()
            }, { merge: true });
            userDoc = await db.collection("users").doc(targetUserId).get();
        } catch (e) {
            await sendTelegramMessage(chatId, "❌ Xatolik: Foydalanuvchi topilmadi.");
            return;
        }
    }

    const userData = userDoc.data();
    const userName = userData?.fullName || userData?.name || "BEACON User";

    if (linkType === "SELF" || linkType === "L") {
        // User is linking their OWN Telegram account
        await handleSelfLink(chatId, targetUserId, userName, telegramUser);

        // WOW: Auto-sync all guardians when user links self
        await syncAllGuardians(targetUserId, chatId, telegramUser);
    } else if (linkType === "GUARD") {
        // User is being invited as a Guardian
        await handleGuardianRequest(chatId, targetUserId, userName, telegramUser);
    } else {
        await handleSelfLink(chatId, targetUserId, userName, telegramUser);
    }
}

async function syncAllGuardians(protectedUserId: string, chatId: number, tgUser: any) {
    console.log(`[WOW Sync] Updating all guardians for user: ${protectedUserId}`);
    try {
        // 1. Find everyone who has this user as "protected"
        const guardiansSnapshot = await db.collectionGroup("members")
            .where("uid", "==", protectedUserId)
            .get();

        const updates = guardiansSnapshot.docs.map(doc => {
            // doc is in relatives/{guardianId}/protected/members/{protectedUserId}
            return doc.ref.set({
                telegramUsername: tgUser.username || "",
                telegramFirstName: tgUser.first_name || "",
                telegramLinkedAt: Date.now()
            }, { merge: true });
        });

        await Promise.all(updates);
        console.log(`[WOW Sync] Successfully updated ${updates.length} guardians.`);
    } catch (e: any) {
        console.error("[WOW Sync] Error:", e.message);
    }
}

async function handleSelfLink(chatId: number, userId: string, userName: string, telegramUser: any) {
    // 1. Show Promotion & Confirmation Prompt
    const prompt = `🛡️ <b>BEACON — Xavfsizlikni Tasdiqlash</b>\n\nSiz o'z Telegram profilingizni <b>BEACON</b> ilovasidagi <b>${userName}</b> akkaunti bilan bog'lamoqchisiz.\n\n✅ <b>Bu nima beradi?</b>\n• Hisobingiz xavfsizligi bot orqali nazorat qilinadi\n• Yaqinlaringiz sizdan xavfsiz xabar olib turishadi\n• Favqulodda holatlarda bot sizga va yaqinlaringizga xabar beradi\n\n<b>Tasdiqlaysizmi?</b>`;

    // FIX: Use Firestore Auto ID to keep callback_data short (< 64 bytes)
    const requestRef = db.collection("selfLinkRequests").doc();
    const requestId = requestRef.id;

    await requestRef.set({
        userId,
        chatId: String(chatId),
        telegramUser: {
            username: telegramUser.username || "",
            firstName: telegramUser.first_name || "",
            lastName: telegramUser.last_name || ""
        },
        status: "pending",
        createdAt: Date.now()
    });

    await sendTelegramMessage(chatId, prompt, {
        parse_mode: "HTML",
        reply_markup: {
            inline_keyboard: [
                [
                    { text: "✅ Ha, bog'lansin", callback_data: `selfconfirm_${requestId}` },
                    { text: "❌ Bekor qilish", callback_data: `selfreject_${requestId}` }
                ]
            ]
        }
    });
}

async function handleGuardianRequest(chatId: number, protectedUserId: string, protectedUserName: string, telegramUser: any) {
    // Someone is asking this Telegram user to be their Guardian
    // FIX: Use Firestore Auto ID
    const requestRef = db.collection("guardianRequests").doc();
    const requestId = requestRef.id;

    // Store pending request
    await requestRef.set({
        protectedUserId,
        protectedUserName,
        guardianChatId: chatId,
        guardianTelegramUser: {
            username: telegramUser.username || "",
            firstName: telegramUser.first_name || "",
            lastName: telegramUser.last_name || ""
        },
        status: "pending",
        createdAt: Date.now()
    });

    const message = `🛡️ <b>Yangi Himoyachi Taklifi!</b>\n\n👤 <b>${protectedUserName}</b> sizni BEACON ilovasida o'ziga <b>Guardian (Himoyachi)</b> sifatida tanladi.\n\n✨ <b>Bu nima degani?</b>\nAgar ${protectedUserName} 24 soat davomida harakatsiz qolsa yoki xavf aniqlansa, biz sizga bot va ilova orqali darhol xabar beramiz. Siz uning kunlik qadamlari va kaloriyalarini kuzatish orqali undan xabardor bo'lib turasiz.\n\n🤝 <b>Uni himoya qilishga va holatidan xabardor bo'lishga tayyormisiz?</b>`;

    await sendTelegramMessage(chatId, message, {
        parse_mode: "HTML",
        reply_markup: {
            inline_keyboard: [
                [
                    { text: "✅ Tasdiqlash", callback_data: `approve_${requestId}` },
                    { text: "❌ Rad etish", callback_data: `reject_${requestId}` }
                ]
            ]
        }
    });
}

async function handleCallbackQuery(chatId: number, data: string, callbackQuery: any) {
    const action = data.split("_")[0];
    const requestId = data.substring(action.length + 1);

    if (action === "approve") {
        await approveGuardianRequest(chatId, requestId, callbackQuery);
    } else if (action === "reject") {
        await rejectGuardianRequest(chatId, requestId, callbackQuery);
    } else if (action === "selfconfirm") {
        await confirmSelfLink(chatId, requestId, callbackQuery);
    } else if (action === "selfreject") {
        await editMessageText(chatId, callbackQuery.message.message_id, "❌ Bog'lanish bekor qilindi.");
    }
}

async function confirmSelfLink(chatId: number, requestId: string, callbackQuery: any) {
    console.log(`[ConfirmSelfLink] Started for requestId: ${requestId}, chatId: ${chatId}`);

    const requestDoc = await db.collection("selfLinkRequests").doc(requestId).get();
    if (!requestDoc.exists) {
        console.error(`[ConfirmSelfLink] Request NOT found: ${requestId}`);
        await answerCallbackQuery(callbackQuery.id, "So'rov topilmadi.");
        return;
    }

    const { userId, telegramUser } = requestDoc.data()!;
    console.log(`[ConfirmSelfLink] Found request. Mapping to userId: ${userId}`);

    // Create mapping
    await db.collection("tgMappings").doc(String(chatId)).set({
        userId,
        linkedAt: Date.now(), // FIX: Use Long (ms) instead of Timestamp for Kotlin compatibility
        linkType: "self"
    });

    // Update user profile
    console.log(`[ConfirmSelfLink] Updating user profile for: ${userId}`);
    await db.collection("users").doc(userId).set({
        telegramChatId: chatId,
        telegramUsername: telegramUser.username || "",
        telegramFirstName: telegramUser.firstName || "",
        telegramLastName: telegramUser.lastName || "",
        telegramLinkedAt: Date.now(),
        telegramLastActive: Date.now(),
        appLastActive: Date.now()
    }, { merge: true });

    // Auto-sync guardians
    console.log(`[ConfirmSelfLink] Syncing guardians for: ${userId}`);
    await syncAllGuardians(userId, chatId, {
        username: telegramUser.username,
        first_name: telegramUser.first_name || telegramUser.firstName
    });

    await editMessageText(chatId, callbackQuery.message.message_id, `✅ <b>Muvaffaqiyatli bog'landi!</b>\n\nEndi BEACON ilovasi va botingiz birgalikda ishlaydi. Yaqinlaringiz uchun sizning xavfsizligingiz endi yanada barqaror.`, { parse_mode: "HTML" });
    await answerCallbackQuery(callbackQuery.id, "Muvaffaqiyatli bog'landi!");
    console.log(`[ConfirmSelfLink] SUCCESS for userId: ${userId}`);
}

async function approveGuardianRequest(chatId: number, requestId: string, callbackQuery: any) {
    console.log(`[ApproveGuardian] Started for requestId: ${requestId}, chatId: ${chatId}`);

    const requestDoc = await db.collection("guardianRequests").doc(requestId).get();
    if (!requestDoc.exists) {
        console.error(`[ApproveGuardian] Request NOT found: ${requestId}`);
        await answerCallbackQuery(callbackQuery.id, "So'rov topilmadi.");
        return;
    }

    const requestData = requestDoc.data();
    const protectedUserId = requestData?.protectedUserId;
    const protectedUserName = requestData?.protectedUserName;
    const tgUser = requestData?.guardianTelegramUser;

    console.log(`[ApproveGuardian] Found request. Protected: ${protectedUserName} (${protectedUserId})`);

    // Check if Guardian has a BEACON account (Moved up to fix scope)
    const mappingDoc = await db.collection("tgMappings").doc(String(chatId)).get();
    let guardianUserId = mappingDoc.data()?.userId;
    console.log(`[ApproveGuardian] Guardian mapping check: ${guardianUserId || "NO APP"}`);

    // Always ensure the Protected user sees this Telegram Guardian in their contacts
    await db.collection("users").doc(protectedUserId).collection("telegramContacts").doc(String(chatId)).set({
        chatId: String(chatId),
        username: tgUser?.username || "",
        firstName: tgUser?.firstName || "",
        lastName: tgUser?.lastName || "",
        status: "active",
        linkedAt: Date.now(),
        lastActive: Date.now(),
        appLastActive: guardianUserId ? Date.now() : null
    }, { merge: true });

    if (!guardianUserId) {
        // Guardian doesn't have BEACON app yet
        const msg = `✅ <b>Tasdiqlandi!</b>\n\nRahmat! Siz endi <b>${protectedUserName}</b> uchun Guardian (Himoyachi)siz.\n\n⚠️ <b>Diqqat:</b> Uning holatini (qadamlari, kaloriyasi va xavfsizligi) to'liq real-vaqtda kuzatish uchun BEACON ilovasini yuklab olishingizni tavsiya qilamiz:\n\n<a href=\"https://beacon.app\">📥 BEACON Ilovasini Yuklab Olish</a>`;
        await editMessageText(chatId, callbackQuery.message.message_id, msg, { parse_mode: "HTML" });

        await db.collection("guardianRequests").doc(requestId).update({
            status: "approved_no_app",
            approvedAt: Date.now()
        });

        await answerCallbackQuery(callbackQuery.id, "Muvaffaqiyatli tasdiqlandi!");
        return;
    }

    // Guardian has BEACON - create the relationship
    console.log(`[ApproveGuardian] Creating relationship between ${guardianUserId} and ${protectedUserId}`);
    const protectedUserDoc = await db.collection("users").doc(protectedUserId).get();
    const protectedData = protectedUserDoc.data();

    // 1. Add to Guardian's 'protected' collection
    await db.collection("protected").doc(guardianUserId)
        .collection("members").doc(protectedUserId)
        .set({
            uid: protectedUserId,
            email: protectedData?.email || "unknown",
            fullName: protectedUserName,
            telegramUsername: protectedData?.telegramUsername || "",
            telegramFirstName: protectedData?.telegramFirstName || "",
            telegramLastActive: Date.now(),
            lastSignalTimestamp: protectedData?.lastSignalTimestamp || 0,
            lastUpdated: Date.now(),
            addedAt: Date.now(),
            via: "telegram_guardian_request"
        }, { merge: true });

    // 2. Add to Protected User's 'relatives' collection
    const guardianUserDoc = await db.collection("users").doc(guardianUserId).get();
    const guardianData = guardianUserDoc.data();

    await db.collection("relatives").doc(protectedUserId)
        .collection("trusted").doc(guardianUserId)
        .set({
            uid: guardianUserId,
            email: guardianData?.email || "",
            fullName: guardianData?.fullName || "Guardian",
            status: "accepted",
            via: "telegram_guardian_request",
            telegramUsername: tgUser?.username || "",
            telegramFirstName: tgUser?.firstName || "",
            telegramLinkedAt: Date.now()
        }, { merge: true });

    // Update request status
    await db.collection("guardianRequests").doc(requestId).update({
        status: "approved",
        guardianUserId,
        approvedAt: Date.now()
    });

    await editMessageText(chatId, callbackQuery.message.message_id,
        `✅ <b>Tasdiqlandi!</b>\n\nSiz endi <b>${protectedUserName}</b> uchun Guardian siz. BEACON ilovasining Protected bo'limida uning ma'lumotlarini ko'rishingiz mumkin.`,
        { parse_mode: "HTML" }
    );

    console.log(`[ApproveGuardian] SUCCESS for guardian: ${guardianUserId}`);
    await answerCallbackQuery(callbackQuery.id, "Muvaffaqiyatli tasdiqlandi!");
}

async function rejectGuardianRequest(chatId: number, requestId: string, callbackQuery: any) {
    await db.collection("guardianRequests").doc(requestId).update({
        status: "rejected",
        rejectedAt: Date.now()
    });

    await editMessageText(chatId, callbackQuery.message.message_id,
        `❌ <b>Rad etildi</b>\n\nSo'rov rad etildi.`,
        { parse_mode: "HTML" }
    );

    await answerCallbackQuery(callbackQuery.id, "Rad etildi.");
}

async function handleTelegramContact(chatId: number, contact: any) {
    const mappingDoc = await db.collection("tgMappings").doc(String(chatId)).get();
    if (mappingDoc.exists) {
        const userId = mappingDoc.data()?.userId;
        if (userId) {
            await db.collection("users").doc(userId).set({
                phoneNumber: contact.phone_number,
                phoneUpdatedAt: Date.now()
            }, { merge: true });

            await sendTelegramMessage(chatId, `✅ <b>Rahmat!</b> Telefon raqamingiz saqlandi.`, {
                parse_mode: "HTML",
                reply_markup: { remove_keyboard: true }
            });
        }
    }
}

async function sendTelegramMessage(chatId: number | string, text: string, extra: any = {}) {
    const url = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/sendMessage`;
    try {
        await fetch(url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ chat_id: chatId, text, parse_mode: "HTML", ...extra })
        });
    } catch (e) {
        console.error("TG Send Error:", e);
    }
}

async function editMessageText(chatId: number, messageId: number, text: string, extra: any = {}) {
    const url = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/editMessageText`;
    try {
        await fetch(url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                chat_id: chatId,
                message_id: messageId,
                text,
                parse_mode: "HTML",
                ...extra
            })
        });
    } catch (e) {
        console.error("TG Edit Error:", e);
    }
}

async function answerCallbackQuery(callbackQueryId: string, text: string) {
    const url = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/answerCallbackQuery`;
    try {
        await fetch(url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ callback_query_id: callbackQueryId, text })
        });
    } catch (e) {
        console.error("TG Answer Callback Error:", e);
    }
}



async function notifyRelativesAndExternal(userId: string) {
    const userDoc = await db.collection("users").doc(userId).get();
    const userData = userDoc.data();
    if (!userData) return;

    const name = userData.name || "Beacon User";
    const phone = userData.phone || "Unknown";

    // Message
    const alertMessage = `🚨 <b>SOS: XAVF ANIQLANDI!</b>\n\n<b>${name}</b> (${phone}) 24 soatdan beri aloqaga chiqmadi va bugun hech qanday harakat (qadamlar) aniqlanmadi.\n\nIltimos, zudlik bilan xabar oling!`;

    // 1. Notify App Relatives (Push)
    const relativesSnapshot = await db.collection("relatives").doc(userId).collection("list")
        .where("status", "==", "accepted")
        .get();

    const tokens: string[] = [];
    relativesSnapshot.forEach(doc => {
        // In real app, you'd fetch the relative's User doc to get THEIR fcm token
        // For MVP, assuming relative doc contains 'fcmToken' copy or we fetch it.
        const relativeData = doc.data();
        if (relativeData.fcmToken) tokens.push(relativeData.fcmToken);
    });

    if (tokens.length > 0) {
        await fcm.sendMulticast({
            tokens: tokens,
            notification: {
                title: "🚨 EMERGENCY ALERT",
                body: alertMessage
            }
        });
        console.log(`[Notify] Sent push to ${tokens.length} relatives.`);
    }

    // 2. Notify Telegram Contacts
    const tgSnapshot = await db.collection("users").doc(userId).collection("telegramContacts").get();
    tgSnapshot.forEach(doc => {
        const contact = doc.data();
        if (contact.chatId) {
            sendTelegramMessage(contact.chatId, alertMessage);
        }
    });

    console.log(`[Notify] Telegram alerts sent to ${tgSnapshot.size} contacts.`);

    // 4. Send Email (SendGrid Placeholder)
    // const email = userData.externalEmail; 
    // if (email) sendEmail(email, alertMessage);

    // 5. Log External Contacts (Telegram/Insta) for Bot Worker 
    // This logs the action so a separate "Bot Worker" can pick it up and execute API calls
    console.log(`[EXTERNAL_ACTION] SEND_TELEGRAM: ${userData.telegramHandle} -> ${alertMessage}`);
    console.log(`[EXTERNAL_ACTION] SEND_WHATSAPP: ${userData.phone} -> ${alertMessage}`);
}

/**
 * Handle guardian confirmation callback
 */
async function handleGuardianConfirmation(
    alertId: string,
    guardianUid: string,
    callbackQuery: any
) {
    try {
        console.log(`[Guardian Confirm] Alert: ${alertId}, Guardian: ${guardianUid}`);

        const alertRef = db.collection("alerts").doc(alertId);
        const alertDoc = await alertRef.get();

        if (!alertDoc.exists) {
            console.error(`[Guardian Confirm] Alert ${alertId} not found`);
            return;
        }

        const alertData = alertDoc.data();
        const userAcknowledged = alertData?.status === "acknowledged";

        // Get user name
        const userId = alertData?.uid;
        let userName = "User";
        if (userId) {
            const userDoc = await db.collection("users").doc(userId).get();
            userName = userDoc.data()?.fullName || userDoc.data()?.name || "User";
        }

        // Update guardian confirmation status
        await alertRef.update({
            [`guardianAlerts.${guardianUid}.confirmed`]: true,
            [`guardianAlerts.${guardianUid}.confirmedAt`]: Date.now()
        });

        const messageId = callbackQuery.message.message_id;
        const chatId = callbackQuery.message.chat.id;

        if (userAcknowledged) {
            // User has already pressed I'M OK in the app
            const newMessage = `✅ <b>Tasdiqlandi!</b>\n\n${userName} ham ilovada I'M OK tugmasini bosdi.\n\n✅ Hammasi yaxshi!`;
            await editTelegramMessage(chatId, messageId, newMessage);
        } else {
            // User has NOT pressed I'M OK yet
            const newMessage = `⚠️ <b>Siz tasdiqladingiz</b>\n\nLekin ${userName} hali ilovada <b>I'M OK</b> tugmasini bosmadi!\n\n🚨 <b>Yaqiningizdan xabar oling!</b>`;
            await editTelegramMessage(chatId, messageId, newMessage);
        }

        console.log(`[Guardian Confirm] Updated for guardian ${guardianUid}`);
    } catch (error) {
        console.error(`[Guardian Confirm] Error:`, error);
    }
}

/**
 * Edit a Telegram message
 */
async function editTelegramMessage(
    chatId: number,
    messageId: number,
    newText: string
) {
    const url = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/editMessageText`;

    try {
        const response = await fetch(url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                chat_id: chatId,
                message_id: messageId,
                text: newText,
                parse_mode: "HTML"
            })
        });

        if (!response.ok) {
            const errorText = await response.text();
            console.error(`[TG Edit] Failed: ${errorText}`);
        }
    } catch (error) {
        console.error(`[TG Edit] Error:`, error);
    }
}

// ---------------------------------------------------------------------------
// 5. SYNC EXPORT
// ---------------------------------------------------------------------------
export { syncProtectedByTelegram } from "./sync";

// ---------------------------------------------------------------------------
// 6. INTERVAL CHECK & ALERTS
// ---------------------------------------------------------------------------
export { checkUserIntervals } from "./intervalCheck";
import { handleCheckInCallback } from "./intervalCheck";

// ---------------------------------------------------------------------------
// 7. RE-SEND UNCONFIRMED GUARDIAN ALERTS
// ---------------------------------------------------------------------------
export { resendUnconfirmedAlerts } from "./resendAlerts";
