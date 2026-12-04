"use strict";
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { setGlobalOptions } = require("firebase-functions/v2");
const { defineSecret } = require("firebase-functions/params");
const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const crypto = require("node:crypto");

admin.initializeApp();
// Same named database the Android app uses (see firebase.json / firebase_applet_config.xml).
const DATABASE_ID = "ai-studio-android-ostoradz-94d9161e-421d-471e-8869-877d615228cf";
const db = getFirestore(admin.app(), DATABASE_ID);

setGlobalOptions({ region: "europe-west1", maxInstances: 10 });
const DEVICE_HASH_SALT = defineSecret("DEVICE_HASH_SALT");

function hashSecret() {
  const key = DEVICE_HASH_SALT.value();
  if (!key) throw new HttpsError("failed-precondition", "DEVICE_HASH_SALT is not configured.");
  return key;
}

function pseudonym(purpose, value) {
  const key = hashSecret();
  return crypto.createHmac("sha256", key).update(`${purpose}:${value}`).digest("hex");
}

// Keep the original device document key format so existing device locks survive deployment.
function deviceDocumentId(deviceId) {
  const key = hashSecret();
  return crypto.createHash("sha256").update(`${key}:${deviceId}`).digest("hex");
}

// Older deployed functions could not access Secret Manager without binding the secret and
// therefore used the project ID fallback. Check that legacy key once to preserve old locks.
function legacyDeviceDocumentId(deviceId) {
  const key = process.env.GCLOUD_PROJECT || "ostoradz";
  return crypto.createHash("sha256").update(`${key}:${deviceId}`).digest("hex");
}

function requireAuth(request) {
  if (!request.auth) throw new HttpsError("unauthenticated", "Sign-in required.");
  return request.auth.uid;
}

async function updateAllMatching(query, updateData) {
  const snapshot = await query.get();
  for (let start = 0; start < snapshot.docs.length; start += 450) {
    const batch = db.batch();
    snapshot.docs.slice(start, start + 450).forEach((doc) => batch.update(doc.ref, updateData));
    await batch.commit();
  }
}

/**
 * Decides, once per account AND once per device, whether the free 7-day TRIAL may be granted.
 * Only this function can write trial_grants/{uid}; rules require that doc to create a TRIAL profile.
 * The device id is client-supplied and is an abuse signal, not proof of device identity.
 */
exports.claimTrial = onCall({ enforceAppCheck: true, secrets: [DEVICE_HASH_SALT] }, async (request) => {
  const uid = requireAuth(request);
  const deviceId = String(request.data?.deviceId || "").trim();
  if (deviceId.length < 8 || deviceId.length > 128) {
    throw new HttpsError("invalid-argument", "deviceId must be 8-128 characters.");
  }
  const accountKey = pseudonym("account", uid);
  const deviceKey = deviceDocumentId(deviceId);
  const legacyDeviceKey = legacyDeviceDocumentId(deviceId);

  const usedRef = db.collection("trial_used").doc(accountKey);
  const legacyUsedRef = db.collection("trial_used").doc(uid);
  const deviceRef = db.collection("trial_devices").doc(deviceKey);
  const legacyDeviceRef = db.collection("trial_devices").doc(legacyDeviceKey);
  const grantRef = db.collection("trial_grants").doc(uid);

  const granted = await db.runTransaction(async (tx) => {
    const [used, legacyUsed, device, legacyDevice, grant] = await Promise.all([
      tx.get(usedRef), tx.get(legacyUsedRef), tx.get(deviceRef), tx.get(legacyDeviceRef), tx.get(grantRef),
    ]);
    if (grant.exists) return true; // idempotent retry
    if (legacyUsed.exists) {
      // Migrate the old UID-keyed tombstone to a pseudonymous key.
      if (!used.exists) tx.set(usedRef, { at: legacyUsed.data()?.at || FieldValue.serverTimestamp() });
      tx.delete(legacyUsedRef);
      return false;
    }
    if (used.exists) return false;
    const matchedDeviceRef = device.exists ? deviceRef : legacyDeviceRef;
    const matchedDevice = device.exists ? device : legacyDevice;
    const priorAccountKey = matchedDevice.data()?.uid;
    if (matchedDevice.exists && priorAccountKey !== accountKey && priorAccountKey !== uid) {
      // Migrate an old raw-UID link to an unlinked tombstone when a different account reuses the device.
      tx.update(matchedDeviceRef, { uid: "__deleted__", at: FieldValue.serverTimestamp() });
      return false;
    }

    tx.set(usedRef, { at: FieldValue.serverTimestamp() });
    tx.set(deviceRef, { uid: accountKey, at: FieldValue.serverTimestamp() });
    if (legacyDevice.exists && legacyDeviceRef.path !== deviceRef.path) tx.delete(legacyDeviceRef);
    tx.set(grantRef, { at: FieldValue.serverTimestamp() });
    return true;
  });
  return { trial: granted };
});

/** Atomically reserves one AI generation for the authenticated user and current UTC day. */
exports.consumeAiQuota = onCall({ enforceAppCheck: true }, async (request) => {
  const uid = requireAuth(request);
  const day = new Date().toISOString().slice(0, 10);
  const profileRef = db.collection("users").doc(uid);
  const adminRef = db.collection("admins").doc(uid);
  const usageRef = profileRef.collection("ai_usage").doc(day);

  const result = await db.runTransaction(async (tx) => {
    const [profile, adminDoc, usage] = await Promise.all([
      tx.get(profileRef), tx.get(adminRef), tx.get(usageRef),
    ]);
    if (!profile.exists) throw new HttpsError("failed-precondition", "Profile is not initialized.");
    const isAdmin = adminDoc.exists;
    const isActive = profile.get("subscriptionStatus") === "ACTIVE";
    const limit = isAdmin ? 500 : (isActive ? 60 : 15);
    const count = Number(usage.get("count") || 0);
    if (count >= limit) return { allowed: false, count, limit };

    tx.set(usageRef, { count: count + 1, updatedAt: FieldValue.serverTimestamp() });
    return { allowed: true, count: count + 1, limit };
  });
  return result;
});

/**
 * Deletes the caller's app data and Auth account. Anti-abuse tombstones remain pseudonymous;
 * activation codes remain marked as redeemed but no longer retain the former user's identity.
 */
exports.deleteMyAccount = onCall({ enforceAppCheck: true, secrets: [DEVICE_HASH_SALT] }, async (request) => {
  const uid = requireAuth(request);
  const accountKey = pseudonym("account", uid);

  await db.recursiveDelete(db.collection("users").doc(uid));

  const reqs = await db.collection("subscription_requests").where("userId", "==", uid).get();
  for (let start = 0; start < reqs.docs.length; start += 450) {
    const batch = db.batch();
    reqs.docs.slice(start, start + 450).forEach((doc) => batch.delete(doc.ref));
    await batch.commit();
  }

  // Keep single-use codes consumed while removing personal identifiers.
  await updateAllMatching(
    db.collection("activation_codes").where("redeemedByUid", "==", uid),
    {
      redeemedByUid: "",
      redeemedByName: "",
      redeemedByEmail: "",
      updatedAt: FieldValue.serverTimestamp(),
    }
  );

  // Preserve the one-device limit without retaining the account UID.
  await updateAllMatching(
    db.collection("trial_devices").where("uid", "in", [uid, accountKey]),
    { uid: "__deleted__", at: FieldValue.serverTimestamp() }
  );

  // Keep only a purpose-separated keyed pseudonym so the same UID cannot reclaim a trial.
  const usedRef = db.collection("trial_used").doc(accountKey);
  const legacyUsedRef = db.collection("trial_used").doc(uid);
  const [used, legacyUsed] = await Promise.all([usedRef.get(), legacyUsedRef.get()]);
  if (!used.exists && legacyUsed.exists) {
    await usedRef.set({ at: legacyUsed.data()?.at || FieldValue.serverTimestamp() });
  }
  if (legacyUsed.exists) await legacyUsedRef.delete();

  await db.collection("trial_grants").doc(uid).delete().catch(() => {});
  await admin.auth().deleteUser(uid);
  return { deleted: true };
});
