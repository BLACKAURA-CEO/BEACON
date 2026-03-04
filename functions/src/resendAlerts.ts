import * as functions from "firebase-functions";
import * as admin from "firebase-admin";

if (!admin.apps.length) {
    admin.initializeApp();
}

const db = admin.firestore();

const TELEGRAM_TOKEN = "8597659264:AAExdI66hcHuWSt5QzJs8EdpoCdlmMDbnyM";

/**
 * Re-send unconfirmed guardian alerts every 5 minutes
 */
export const resendUnconfirmedAlerts = functions.pubsub
    .schedule("every 5 minutes")
    .onRun(async (context) => {
        const now = Date.now();
        const fiveMinutesAgo = now - 5 * 60 * 1000;

        console.log(`[Resend] Checking for unconfirmed alerts...`);

        try {
            // Query alerts that are still in "sent" status
            const alertsSnapshot = await db.collection("alerts")
                .where("status", "==", "sent")
                .get();

            console.log(`[Resend] Found ${alertsSnapshot.size} sent alerts`);

            for (const alertDoc of alertsSnapshot.docs) {
                const alertData = alertDoc.data();
                const guardianAlerts = alertData.guardianAlerts || {};

                // Check each guardian's confirmation status
                for (const [guardianUid, data] of Object.entries(guardianAlerts) as any) {
                    if (!data.confirmed && data.sentAt < fiveMinutesAgo) {
                        console.log(`[Resend] Guardian ${guardianUid} unconfirmed for alert ${alertDoc.id}`);

                        // Edit old message to remove button
                        await editOldMessage(
                            data.guardianTelegramChatId,
                            data.telegramMessageId
                        );

                        // Send new alert with button
                        const newMessageId = await resendGuardianAlert(
                            alertDoc.id,
                            guardianUid,
                            data.guardianTelegramChatId,
                            alertData
                        );

                        // Update tracking data
                        if (newMessageId) {
                            await db.collection("alerts").doc(alertDoc.id).update({
                                [`guardianAlerts.${guardianUid}.telegramMessageId`]: newMessageId,
                                [`guardianAlerts.${guardianUid}.sentAt`]: now,
                                [`guardianAlerts.${guardianUid}.resendCount`]: (data.resendCount || 0) + 1
                            });

                            console.log(`[Resend] Re-sent alert to guardian ${guardianUid}`);
                        }
                    }
                }
            }

            console.log(`[Resend] Check complete`);
        } catch (error) {
            console.error(`[Resend] Error:`, error);
        }

        return null;
    });

/**
 * Edit old Telegram message to indicate it was resent
 */
async function editOldMessage(chatId: number, messageId: number) {
    const url = `https://api.telegram.org/bot${TELEGRAM_TOKEN}/editMessageText`;

    try {
        await fetch(url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                chat_id: chatId,
                message_id: messageId,
                text: "⚠️ <b>QAYTA YUBORILDI</b>\n\nYangi xabar yuqorida ko'ring.",
                parse_mode: "HTML"
            })
        });
    } catch (error) {
        console.error(`[Resend] Edit error:`, error);
    }
}

/**
 * Re-send guardian alert with new message
 */
async function resendGuardianAlert(
    alertId: string,
    guardianUid: string,
    chatId: number,
    alertData: any
): Promise<number | null> {
    // Get user info
    const userId = alertData.uid;
    const userDoc = await db.collection("users").doc(userId).get();
    const userName = userDoc.data()?.fullName || userDoc.data()?.name || "User";

    const intervalMinutes = alertData.intervalMinutes || 1440;
    const stats = {
        steps: alertData.steps || 0,
        calories: alertData.calories || 0
    };

    // Format time
    const hours = Math.floor(intervalMinutes / 60);
    const minutes = intervalMinutes % 60;
    let timeText = "";

    if (hours > 0) {
        timeText = `${hours} soat`;
        if (minutes > 0) timeText += ` ${minutes} daqiqa`;
    } else {
        timeText = `${minutes} daqiqa`;
    }

    const message = `🔁 <b>QAYTA YUBORILGAN XABAR</b>\n\n⚠️ <b>BEACON — Xavfsizlik Tekshiruvi</b>\n\n🔔 <b>BEACON foydalanuvchisi ${userName}</b> <b>${timeText}</b> vaqt oralig'ida hech bir harakat qilmadi.\n\n📊 <b>Faollik ma'lumotlari:</b>\n   • <b>${stats.steps}</b> qadam\n   • <b>${stats.calories}</b> kaloriya\n   • BEACON bilan oxirgi aloqa: <b>${timeText}</b> oldin\n\n👤 <b>Siz ${userName} tomonidan yaqin odam sifatida belgilangansiz.</b>\n\n🚨 <b>O'z yaqiningiz bilan aloqaga chiqing! Tasdiqlanmadi!</b>`;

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
            console.error(`[Resend] Failed to send`);
            return null;
        }

        const result = await response.json();
        return result.result?.message_id || null;
    } catch (error) {
        console.error(`[Resend] Send error:`, error);
        return null;
    }
}
