/**
 * AutoCare Hub - OPTIONAL scheduled reminder notifications (Cloud Functions for Firebase).
 *
 * What it does:
 *   Once a day at 09:00 (Asia/Karachi) it finds reminders that are not completed and are
 *   overdue or due within 7 days, updates their stored status, and sends ONE push
 *   notification per user through Firebase Cloud Messaging (FCM) to the token saved in
 *   users/{uid}.fcmToken by the Android app.
 *
 * Important:
 *   - Deploying Cloud Functions requires the Firebase Blaze (pay-as-you-go) plan.
 *   - Without this function the app still works: the Android app's WorkManager
 *     ReminderWorker checks reminders locally about every 12 hours.
 *   - This code runs on Google's servers with Admin privileges. Service-account
 *     credentials are provided automatically by Firebase - never put them in the app.
 *
 * Deploy:  cd functions && npm install && cd .. && firebase deploy --only functions
 */
const { onSchedule } = require("firebase-functions/v2/scheduler");
const logger = require("firebase-functions/logger");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

const DUE_SOON_DAYS = 7;
const DAY_MS = 24 * 60 * 60 * 1000;
const TIME_ZONE = "Asia/Karachi";

/** Midnight "today" in Pakistan time, as a JS Date (UTC+5, no daylight saving). */
function startOfTodayKarachi(now = new Date()) {
  const offsetMs = 5 * 60 * 60 * 1000;
  const local = new Date(now.getTime() + offsetMs);
  local.setUTCHours(0, 0, 0, 0);
  return new Date(local.getTime() - offsetMs);
}

/** Same rule as ReminderStatus.evaluate() in the Android app. */
function statusFor(dueDate, today) {
  const days = Math.floor((dueDate.getTime() - today.getTime()) / DAY_MS);
  if (days < 0) return { status: "overdue", days };
  if (days <= DUE_SOON_DAYS) return { status: "due", days };
  return { status: "upcoming", days };
}

exports.sendDueReminders = onSchedule(
  { schedule: "every day 09:00", timeZone: TIME_ZONE, region: "asia-south1" },
  async () => {
    const db = getFirestore();
    const today = startOfTodayKarachi();
    const horizon = Timestamp.fromDate(new Date(today.getTime() + (DUE_SOON_DAYS + 1) * DAY_MS));

    // Single-field range query: no composite index needed.
    const snapshot = await db.collection("reminders").where("dueDate", "<", horizon).get();

    const perUser = new Map(); // uid -> [{ title, status, days, id }]
    const batch = db.batch();
    let statusUpdates = 0;

    snapshot.forEach((doc) => {
      const r = doc.data();
      if (r.status === "completed" || !r.dueDate) return;
      const { status, days } = statusFor(r.dueDate.toDate(), today);
      if (status !== r.status) {
        batch.update(doc.ref, { status });
        statusUpdates++;
      }
      if (status === "upcoming") return;
      const list = perUser.get(r.userId) || [];
      list.push({ id: doc.id, title: r.title, status, days });
      perUser.set(r.userId, list);
    });

    if (statusUpdates > 0) await batch.commit();

    let sent = 0;
    for (const [uid, items] of perUser) {
      const user = await db.collection("users").doc(uid).get();
      const token = user.exists ? user.get("fcmToken") : null;
      if (!token) continue;

      const overdue = items.filter((i) => i.status === "overdue").length;
      const first = items[0];
      const title = overdue > 0
        ? `${overdue} overdue maintenance reminder${overdue > 1 ? "s" : ""}`
        : `${items.length} reminder${items.length > 1 ? "s" : ""} due soon`;
      const body = items.length === 1
        ? `${first.title} - ${first.days < 0 ? `overdue by ${-first.days} day(s)` : `due in ${first.days} day(s)`}`
        : items.slice(0, 3).map((i) => i.title).join(", ");

      try {
        await getMessaging().send({
          token,
          // "data" lets the app build the notification itself and open the reminder on tap.
          data: { title, body, reminderId: items.length === 1 ? first.id : "" },
          android: { priority: "high" },
        });
        sent++;
      } catch (error) {
        // Remove tokens that are no longer valid (app uninstalled, user logged out).
        if (error.code === "messaging/registration-token-not-registered" ||
            error.code === "messaging/invalid-registration-token") {
          await user.ref.update({ fcmToken: null });
        }
        logger.warn("FCM send failed", { uid, code: error.code });
      }
    }

    logger.info("Reminder check finished", {
      checked: snapshot.size, statusUpdates, usersNotified: sent,
    });
  },
);
