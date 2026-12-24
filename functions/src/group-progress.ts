import { getFirestore, Timestamp } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { nextGroupProgress } from "./group-progress-math.js";

const db = getFirestore();

function requireUid(request: { auth?: { uid: string } | null }): string {
  if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Sign in to view group progress.");
  return request.auth.uid;
}

function groupDocumentId(value: unknown): string {
  if (typeof value !== "string" || !/^[A-Za-z0-9]{20}$/.test(value)) {
    throw new HttpsError("invalid-argument", "Invalid study group.");
  }
  return value;
}

export const recordGroupActivity = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = requireUid(request);
    const groupId = groupDocumentId(request.data?.groupId);
    const activityType = request.data?.activityType;
    const allowedActivities = new Set(["quiz", "flashcard", "focus", "note", "planner", "lecture"]);
    if (typeof activityType !== "string" || !allowedActivities.has(activityType)) {
      throw new HttpsError("invalid-argument", "Choose a supported study activity.");
    }

    const groupRef = db.collection("study_groups").doc(groupId);
    const memberRef = groupRef.collection("members").doc(uid);
    const progressRef = groupRef.collection("leaderboard").doc(uid);
    const today = new Date().toISOString().slice(0, 10);

    return db.runTransaction(async (transaction) => {
      const [group, member, progress] = await Promise.all([
        transaction.get(groupRef),
        transaction.get(memberRef),
        transaction.get(progressRef)
      ]);
      if (!group.exists || group.get("status") !== "active" || !member.exists) {
        throw new HttpsError("permission-denied", "Only active group members can record progress.");
      }

      const data = progress.data();
      const next = nextGroupProgress(data ? {
        points: Number(data.points ?? 0),
        streak: Number(data.streak ?? 0),
        lastActivityDay: typeof data.lastActivityDay === "string" ? data.lastActivityDay : ""
      } : null, today);

      if (next.awarded) {
        transaction.set(progressRef, {
          displayName: typeof data?.displayName === "string"
            ? data.displayName
            : `Student-${uid.slice(-4)}`,
          points: next.points,
          streak: next.streak,
          lastActivityDay: next.lastActivityDay,
          lastActivityType: activityType,
          updatedAt: Timestamp.now()
        }, { merge: true });
      }
      return {
        awarded: next.awarded,
        points: next.points,
        streak: next.streak,
        message: next.awarded ? "Daily group progress recorded." : "Today's progress is already recorded."
      };
    });
  }
);

export const getGroupLeaderboard = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = requireUid(request);
    const groupId = groupDocumentId(request.data?.groupId);
    const groupRef = db.collection("study_groups").doc(groupId);
    const member = await groupRef.collection("members").doc(uid).get();
    const group = await groupRef.get();
    if (!group.exists || group.get("status") !== "active" || !member.exists) {
      throw new HttpsError("permission-denied", "Only active group members can view this leaderboard.");
    }

    const snapshot = await groupRef.collection("leaderboard")
      .orderBy("points", "desc").limit(50).get();
    return {
      entries: snapshot.docs.map((doc, index) => ({
        rank: index + 1,
        displayName: String(doc.get("displayName") ?? "Student"),
        points: Math.max(0, Number(doc.get("points") ?? 0)),
        streak: Math.max(0, Number(doc.get("streak") ?? 0))
      }))
    };
  }
);
