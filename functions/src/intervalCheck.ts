import * as functions from "firebase-functions";
import * as admin from "firebase-admin";

if (!admin.apps.length) {
    admin.initializeApp();
}

const db = admin.firestore();
const fcm = admin.messaging();

const TELEGRAM_TOKEN = "8597659264:AAExdI66hcHuWSt5QzJs8EdpoCdlmMDbnyM";

/**
 * Scheduled function that runs every 1 minute to check user check-in intervals
 * and send Telegram alerts when intervals expire
 */
export const checkUserIntervals = functions.pubsub
    .schedule("every 1 minutes")
    .onRun(async (context) => {
        const now = Date.now();
        console.log(`[IntervalCheck] [START] at ${new Date().toISOString()}`);

        try {
            // Get all users (Consider adding a limit or pagination if users > 500)
            const usersSnapshot = await db.collection("users").get();

            console.log(`[IntervalCheck] Checking ${usersSnapshot.size} total users`);

            const alertPromises = usersSnapshot.docs.map(async (userDoc) => {
                try {
                    const userId = userDoc.id;
                    const userData = userDoc.data();

                    const lastCheckIn = userData.lastCheckInTimestamp || userData.lastSignalTimestamp || 0;
                    const intervalMinutes = userData.checkInIntervalMinutes || 1440; // Default 24 hours
                    const userName = userData.fullName || userData.name || "BEACON User";

                    // Calculate time difference in minutes
                    const timeDiffMinutes = (now - lastCheckIn) / (1000 * 60);

                    // Check if interval expired
                    if (timeDiffMinutes >= intervalMinutes) {
                        console.log(`[IntervalCheck] [EXPIRED] User ${userId} (${userName}): ${timeDiffMinutes.toFixed(1)} min > ${intervalMinutes} min`);

                        // 1. Check if we already sent an alert RECENTLY (spam prevention)
                        // We check if there's an active alert created in the last 'intervalMinutes'
                        const recentAlertsSnapshot = await db.collection("alerts")
                            .where("uid", "==", userId)
                            .where("status", "==", "sent")
                            .where("createdAt", ">", now - (intervalMinutes * 60 * 1000))
                            .limit(1)
                            .get();

                        if (!recentAlertsSnapshot.empty) {
                            console.log(`[IntervalCheck] [SKIP] Alert already active for ${userId}`);
                            return;
                        }

                        // Get activity stats
                        const stats = await getActivityStats(userId);

                        // Create alert record
                        const alertRef = db.collection("alerts").doc();
                        await alertRef.set({
                            uid: userId,
                            status: "sent",
                            createdAt: now,
                            sentAt: now,
                            intervalMinutes: intervalMinutes,
                            telegramSent: false,
                            fcmSent: false,
                            steps: stats.steps,
                            calories: stats.calories,
                            guardianAlerts: {} // Track guardian confirmations
                        });

                        // 2. Send SELF alert to user's Telegram (if linked)
                        if (userData.telegramChatId) {
                            await sendSelfAlert(
                                userData.telegramChatId,
                                userName,
                                intervalMinutes,
                                userId,
                                alertRef.id
                            );
                            console.log(`[IntervalCheck] [TG_SELF] Sent to ${userId}`);
                        }

                        // 3. Send GUARDIAN alerts
                        await notifyGuardians(userId, userName, intervalMinutes, stats, alertRef.id);

                        // 4. Send FCM push notification to app
                        if (userData.fcmToken) {
                            await sendPushNotification(userData.fcmToken, userName, intervalMinutes);
                            await alertRef.update({ fcmSent: true });
                        }

                        // Update alert status
                        await alertRef.update({
                            telegramSent: true
                        });

                        console.log(`[IntervalCheck] [SUCCESS] All alerts triggered for ${userId}`);
                    }
                } catch (userError) {
                    console.error(`[IntervalCheck] [ERROR_USER] Processing ${userDoc.id}:`, userError);
                }
            });

            await Promise.all(alertPromises);
            console.log(`[IntervalCheck] [COMPLETE] at ${new Date().toISOString()}`);
        } catch (error) {
            console.error(`[IntervalCheck] [CRITICAL_ERROR]:`, error);
        }

        return null;
    });


/**
 * Get activity stats for a user
 */
async function getActivityStats(userId: string): Promise<{ steps: number; calories: number }> {
    const today = new Date().toISOString().split('T')[0];

    try {
        const stepsDoc = await db.collection("steps").doc(userId).collection("daily").doc(today).get();
        const caloriesDoc = await db.collection("dailyStats").doc(userId).collection("dates").doc(today).get();

        const steps = stepsDoc.exists ? (stepsDoc.data()?.steps || 0) : 0;
        const calories = caloriesDoc.exists ? (caloriesDoc.data()?.caloriesIn || 0) : 0;

        return { steps, calories };
    } catch (error) {
        console.error(`[Stats] Error fetching stats for ${userId}:`, error);
        return { steps: 0, calories: 0 };
    }
}

/**
 * Send Telegram alert to USER (self)
 */
async function sendSelfAlert(
    chatId: string | number,
    userName: string,
    intervalMinutes: number,
    userId: string,
    alertId: string
) {
    const hours = Math.floor(intervalMinutes / 60);
    const minutes = intervalMinutes % 60;
    let timeText = "";

    if (hours > 0) {
        timeText = `${hours} soat`;
        if (minutes > 0) timeText += ` ${minutes} daqiqa`;
    } else {
        timeText = `${minutes} daqiqa`;
    }

    const message = `⚠️ <b>BEACON — Xavfsizlik Tekshiruvi</b>\n\n👤 <b>${userName}</b>, sizning belgilangan vaqtingiz (<b>${timeText}</b>) tugadi.\n\n✅ <b>Agar hammasi yaxshi bo'lsa, quyidagi tugmani bosing:</b>`;

    const url = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/sendMessage`;

    try {
        const response = await fetch(url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                chat_id: chatId,
                text: message,
                parse_mode: "HTML",
                reply_markup: {
                    inline_keyboard: [
                        [
                            {
                                text: "✅ Men yaxshiman / I'm OK",
                                callback_data: `checkin_${userId}_${alertId}`
                            }
                        ]
                    ]
                }
            })
        });

        if (!response.ok) {
            const errorText = await response.text();
            console.error(`[TG Self Alert] Failed to send: ${errorText}`);
        }
    } catch (error) {
        console.error(`[TG Self Alert] Error:`, error);
    }
}

/**
 * Notify all guardians of a user
 */
async function notifyGuardians(
    userId: string,
    userName: string,
    intervalMinutes: number,
    stats: { steps: number; calories: number },
    alertId: string
) {
    try {
        // Get all guardians from relatives collection
        const guardiansSnapshot = await db.collection("relatives")
            .doc(userId)
            .collection("trusted")
            .where("status", "==", "accepted")
            .get();

        if (guardiansSnapshot.empty) {
            console.log(`[Guardians] No guardians found for ${userId}`);
            return;
        }

        console.log(`[Guardians] Found ${guardiansSnapshot.size} guardians for ${userId}`);

        const guardianPromises = guardiansSnapshot.docs.map(async (guardianDoc) => {
            const guardianData = guardianDoc.data();
            const guardianUid = guardianData.uid;

            if (!guardianUid) return;

            // Get guardian's user profile to get their Telegram
            const guardianUserDoc = await db.collection("users").doc(guardianUid).get();
            if (!guardianUserDoc.exists) return;

            const guardianUser = guardianUserDoc.data();
            const guardianChatId = guardianUser?.telegramChatId;
            const guardianName = guardianUser?.fullName || guardianUser?.name || "Guardian";

            if (!guardianChatId) {
                console.log(`[Guardians] Guardian ${guardianUid} has no Telegram`);
                return;
            }

            // Send guardian alert and get messageId
            const messageId = await sendGuardianAlert(
                guardianChatId,
                guardianName,
                userName,
                intervalMinutes,
                stats,
                alertId,
                guardianUid
            );

            // Store guardian alert tracking data
            if (messageId) {
                await db.collection("alerts").doc(alertId).update({
                    [`guardianAlerts.${guardianUid}`]: {
                        guardianUid,
                        guardianTelegramChatId: guardianChatId,
                        telegramMessageId: messageId,
                        confirmed: false,
                        sentAt: Date.now(),
                        resendCount: 0
                    }
                });
            }

            console.log(`[Guardians] Alert sent to guardian ${guardianName} (${guardianUid})`);
        });

        await Promise.all(guardianPromises);
    } catch (error) {
        console.error(`[Guardians] Error:`, error);
    }
}

/**
 * Send Telegram alert to GUARDIAN with confirmation button
 */
async function sendGuardianAlert(
    chatId: string | number,
    guardianName: string,
    protectedUserName: string,
    intervalMinutes: number,
    stats: { steps: number; calories: number },
    alertId: string,
    guardianUid: string
): Promise<number | null> {
    const hours = Math.floor(intervalMinutes / 60);
    const minutes = intervalMinutes % 60;
    let timeText = "";

    if (hours > 0) {
        timeText = `${hours} soat`;
        if (minutes > 0) timeText += ` ${minutes} daqiqa`;
    } else {
        timeText = `${minutes} daqiqa`;
    }

    const message = `⚠️ <b>BEACON — Xavfsizlik Tekshiruvi</b>\n\n🔔 <b>BEACON foydalanuvchisi ${protectedUserName}</b> <b>${timeText}</b> vaqt oralig'ida hech bir harakat qilmadi.\n\n📊 <b>Faollik ma'lumotlari:</b>\n   • <b>${stats.steps}</b> qadam\n   • <b>${stats.calories}</b> kaloriya\n   • BEACON bilan oxirgi aloqa: <b>${timeText}</b> oldin\n\n👤 <b>Siz ${protectedUserName} tomonidan yaqin odam sifatida belgilangansiz.</b>\n\n🚨 <b>O'z yaqiningiz bilan aloqaga chiqing! E'tiborsiz bo'lmang!</b>`;

    const url = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/sendMessage`;

    try {
        const response = await fetch(url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                chat_id: chatId,
                text: message,
                parse_mode: "HTML",
                reply_markup: {
                    inline_keyboard: [[
                        {
                            text: "✅ Xabarnomani Tasdiqladim",
                            callback_data: `guardian_confirm_${alertId}_${guardianUid}`
                        }
                    ]]
                }
            })
        });

        if (!response.ok) {
            const errorText = await response.text();
            console.error(`[TG Guardian Alert] Failed to send: ${errorText}`);
            return null;
        }

        const result = await response.json();
        return result.result?.message_id || null;
    } catch (error) {
        console.error(`[TG Guardian Alert] Error:`, error);
        return null;
    }
}

/**
 * Send push notification to BEACON app
 */
async function sendPushNotification(
    fcmToken: string,
    userName: string,
    intervalMinutes: number
) {
    const hours = Math.floor(intervalMinutes / 60);
    const minutes = intervalMinutes % 60;
    let timeText = "";

    if (hours > 0) {
        timeText = `${hours} soat`;
        if (minutes > 0) timeText += ` ${minutes} daqiqa`;
    } else {
        timeText = `${minutes} daqiqa`;
    }

    try {
        await fcm.send({
            token: fcmToken,
            notification: {
                title: "⚠️ Xavfsizlik Tekshiruvi",
                body: `${userName}, vaqtingiz (${timeText}) tugadi. IMO OK bosing!`
            },
            data: {
                type: "interval_expired",
                action: "open_home"
            }
        });
        console.log(`[FCM] Push notification sent`);
    } catch (error) {
        console.error(`[FCM] Error:`, error);
    }
}

/**
 * Handle "I'm OK" button press
 */
export async function handleCheckInCallback(
    userId: string,
    alertId: string,
    callbackQuery: any
) {
    const chatId = callbackQuery.message?.chat.id;

    if (!chatId) return;

    try {
        // Update user's lastCheckInTimestamp
        await db.collection("users").doc(userId).update({
            lastCheckInTimestamp: Date.now(),
            telegramLastActive: Date.now()
        });

        // Update alert status
        await db.collection("alerts").doc(alertId).update({
            status: "acknowledged",
            acknowledgedAt: Date.now()
        });

        // Edit message to show acknowledgment
        const editUrl = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/editMessageText`;
        await fetch(editUrl, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                chat_id: chatId,
                message_id: callbackQuery.message.message_id,
                text: `✅ <b>Tasdiqlandi!</b>\n\nRahmat! Xavfsizlik signali qabul qilindi.\n\n<i>Vaqt: ${new Date().toLocaleString('uz-UZ', { timeZone: 'Asia/Tashkent' })}</i>`,
                parse_mode: "HTML"
            })
        });

        // Answer callback query
        const answerUrl = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/answerCallbackQuery`;
        await fetch(answerUrl, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                callback_query_id: callbackQuery.id,
                text: "✅ Signal qabul qilindi!"
            })
        });

        console.log(`[CheckIn] User ${userId} acknowledged alert ${alertId}`);
    } catch (error) {
        console.error(`[CheckIn] Error:`, error);
    }
}
