import { getFirestore, Timestamp } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { validateStudySyncJson } from "./study-sync-validation.js";

const db = getFirestore();

function authenticatedUid(request: { auth?: { uid: string } | null }): string {
  if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Sign in to sync your study data.");
  return request.auth.uid;
}

export const saveStudyData = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = authenticatedUid(request);
    let payload: string;
    try {
      payload = validateStudySyncJson(request.data?.payload);
    } catch (error) {
      throw new HttpsError("invalid-argument", error instanceof Error ? error.message : "Invalid sync payload.");
    }
    await db.collection("user_study_data").doc(uid).set({
      payload,
      updatedAt: Timestamp.now(),
      formatVersion: 1
    });
    return { saved: true };
  }
);

export const loadStudyData = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = authenticatedUid(request);
    const snapshot = await db.collection("user_study_data").doc(uid).get();
    if (!snapshot.exists) return { payload: null, updatedAt: null };
    const payload = snapshot.get("payload");
    if (typeof payload !== "string") {
      throw new HttpsError("data-loss", "Saved study data is invalid.");
    }
    try {
      validateStudySyncJson(payload);
    } catch {
      throw new HttpsError("data-loss", "Saved study data failed validation.");
    }
    const updatedAt = snapshot.get("updatedAt");
    return {
      payload,
      updatedAt: updatedAt instanceof Timestamp ? updatedAt.toMillis() : null
    };
  }
);


export const deleteStudyData = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = authenticatedUid(request);
    await db.collection("user_study_data").doc(uid).delete();
    return { deleted: true };
  }
);
