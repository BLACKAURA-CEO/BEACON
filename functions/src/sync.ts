import * as functions from "firebase-functions";
import * as admin from "firebase-admin";

// Ensure admin is initialized (it might be in index.ts, but re-init is safe if checked)
if (!admin.apps.length) {
    admin.initializeApp();
}

const db = admin.firestore();

// ---------------------------------------------------------------------------
// 5. PROTECTED PEOPLE SYNC (Guardian triggers this)
// ---------------------------------------------------------------------------
export const syncProtectedByTelegram = functions.https.onCall(async (data, context) => {
    // 1. Authenticate Guardian
    const guardianUid = context.auth?.uid;
    const guardianEmail = context.auth?.token.email || "";

    if (!guardianUid) {
        throw new functions.https.HttpsError(
            "unauthenticated",
            "You must be logged in to sync."
        );
    }

    console.log(`[Sync] Starting sync for Guardian: ${guardianUid}`);

    // 2. Resolve Guardian's Telegram Chat ID from "tgMappings"
    // Guardian must have linked their OWN account for us to know their Chat ID.
    const mappingsSnapshot = await db.collection("tgMappings")
        .where("userId", "==", guardianUid)
        .limit(1)
        .get();

    if (mappingsSnapshot.empty) {
        console.log(`[Sync] ERROR: No tgMappings found for Guardian ${guardianUid}`);
        return {
            success: false,
            message: "Link your Telegram first! Tap 'Link Telegram Bot' button."
        };
    }

    const guardianChatId = mappingsSnapshot.docs[0].id; // Doc ID is the Chat ID
    console.log(`[Sync] Guardian Chat ID: ${guardianChatId} (as number: ${Number(guardianChatId)})`);

    // 3. Find Protected People
    // Search ALL users who have this Guardian's Chat ID in their contacts.
    // We try both Number and String types for legacy compatibility.
    console.log(`[Sync] Searching collectionGroup for chatId=${guardianChatId}...`);

    const matchesNumeric = await db.collectionGroup("telegramContacts")
        .where("chatId", "==", Number(guardianChatId))
        .get();

    const matchesString = await db.collectionGroup("telegramContacts")
        .where("chatId", "==", String(guardianChatId))
        .get();

    console.log(`[Sync] Found ${matchesNumeric.docs.length} numeric matches, ${matchesString.docs.length} string matches`);

    const allMatches = [...matchesNumeric.docs, ...matchesString.docs];
    console.log(`[Sync] Total matches: ${allMatches.length}`);

    // Deduplicate parents (protected users)
    const uniqueParents = new Set<string>();
    let addedCount = 0;

    for (const doc of allMatches) {
        // Path: users/{protectedUid}/telegramContacts/{contactId}
        console.log(`[Sync] Processing match: ${doc.ref.path}`);
        const protectedRef = doc.ref.parent.parent;
        if (!protectedRef) {
            console.log(`[Sync] SKIP: No parent ref for ${doc.ref.path}`);
            continue;
        }

        const protectedUid = protectedRef.id;
        console.log(`[Sync] Extracted protectedUid: ${protectedUid}`);

        // Validation
        if (protectedUid === guardianUid) {
            console.log(`[Sync] SKIP: Self-reference (${protectedUid})`);
            continue; // Skip self
        }
        if (uniqueParents.has(protectedUid)) {
            console.log(`[Sync] SKIP: Duplicate (${protectedUid})`);
            continue;
        }
        uniqueParents.add(protectedUid);

        // Fetch Protected User Details
        const pDoc = await protectedRef.get();
        const pData = pDoc.data();
        if (!pData) {
            console.log(`[Sync] SKIP: No data for user ${protectedUid}`);
            continue;
        }

        console.log(`[Sync] Found Protected: ${protectedUid} (${pData.email || pData.fullName})`);

        // Fetch Guardian Details for the Trusted side
        const gDoc = await db.collection("users").doc(guardianUid).get();
        const gData = gDoc.data();

        // 4. Update Database (Two-Way Link)

        const memberData = {
            uid: protectedUid,
            email: pData.email || "unknown",
            fullName: pData.fullName || pData.name || "Protected Person",
            telegramUsername: pData.telegramUsername || "",
            telegramFirstName: pData.telegramFirstName || "",
            telegramLastActive: pData.telegramLastActive || null,
            lastSignalTimestamp: pData.lastSignalTimestamp || 0,
            addedAt: Date.now(),
            via: "telegram_sync"
        };

        console.log(`[Sync] Writing to protected/${guardianUid}/members/${protectedUid}:`, memberData);

        // A. Add to Guardian's "Protected" List
        await db.collection("protected").doc(guardianUid)
            .collection("members").doc(protectedUid)
            .set(memberData, { merge: true });

        // B. Add Guardian to Protected's "Trusted" List
        await db.collection("relatives").doc(protectedUid)
            .collection("trusted").doc(guardianUid)
            .set({
                uid: guardianUid,
                email: guardianEmail,
                fullName: gData?.fullName || gData?.name || "Guardian",
                status: "accepted",
                via: "telegram_sync",
                telegramUsername: gData?.telegramUsername || "",
                telegramFirstName: gData?.telegramFirstName || "",
                telegramLastActive: gData?.telegramLastActive || null,
                telegramLinkedAt: gData?.telegramLinkedAt || null
            }, { merge: true });

        console.log(`[Sync] Successfully added ${protectedUid} to protected list`);
        addedCount++;
    }

    console.log(`[Sync] Sync complete. Added ${addedCount} protected people.`);

    if (addedCount === 0) {
        return {
            success: true,
            count: 0,
            message: "No protected signals found yet."
        };
    }

    return {
        success: true,
        count: addedCount,
        message: `Synced ${addedCount} protected signals.`
    };
});
