import { FieldValue, getFirestore, Timestamp } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { validateGroupPostInput, validateGroupPostReference } from "./group-post-validation.js";

const db = getFirestore();

function uidFor(request: { auth?: { uid: string } | null }): string {
  if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Sign in to use the group study board.");
  return request.auth.uid;
}

export const createGroupPost = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = uidFor(request);
    let input: ReturnType<typeof validateGroupPostInput>;
    try {
      input = validateGroupPostInput(request.data);
    } catch (error) {
      throw new HttpsError("invalid-argument", error instanceof Error ? error.message : "Invalid post.");
    }

    const groupRef = db.collection("study_groups").doc(input.groupId);
    const memberRef = groupRef.collection("members").doc(uid);
    const rateRef = db.collection("group_post_limits").doc(uid);
    const postRef = groupRef.collection("posts").doc();
    const now = Timestamp.now();

    await db.runTransaction(async (transaction) => {
      const [group, member, rate] = await Promise.all([
        transaction.get(groupRef), transaction.get(memberRef), transaction.get(rateRef)
      ]);
      if (!group.exists || group.get("status") !== "active" || !member.exists) {
        throw new HttpsError("permission-denied", "Only active group members can post.");
      }
      if (input.kind === "announcement" && group.get("ownerUid") !== uid) {
        throw new HttpsError("permission-denied", "Only the group owner can post announcements.");
      }
      const previousAt = rate.get("windowStartedAt");
      const previousCount = Number(rate.get("count") ?? 0);
      const inWindow = previousAt instanceof Timestamp && now.toMillis() - previousAt.toMillis() < 60_000;
      if (inWindow && previousCount >= 5) {
        throw new HttpsError("resource-exhausted", "Please wait before posting again.");
      }
      transaction.create(postRef, {
        title: input.title,
        body: input.body,
        kind: input.kind,
        authorUid: uid,
        authorLabel: `Member-${uid.slice(-4)}`,
        createdAt: now
      });
      transaction.set(rateRef, {
        windowStartedAt: inWindow ? previousAt : now,
        count: inWindow ? previousCount + 1 : 1
      });
    });

    return { postId: postRef.id, createdAt: now.toMillis() };
  }
);

export const listGroupPosts = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = uidFor(request);
    const groupId = typeof request.data?.groupId === "string" ? request.data.groupId : "";
    if (!/^[A-Za-z0-9]{20}$/.test(groupId)) {
      throw new HttpsError("invalid-argument", "Invalid study group.");
    }
    const groupRef = db.collection("study_groups").doc(groupId);
    const [group, member] = await Promise.all([
      groupRef.get(), groupRef.collection("members").doc(uid).get()
    ]);
    if (!group.exists || group.get("status") !== "active" || !member.exists) {
      throw new HttpsError("permission-denied", "Only active group members can view posts.");
    }
    const snapshot = await groupRef.collection("posts").orderBy("createdAt", "desc").limit(50).get();
    return {
      posts: snapshot.docs.map((doc) => ({
        postId: doc.id,
        title: String(doc.get("title") ?? ""),
        body: String(doc.get("body") ?? ""),
        kind: doc.get("kind") === "announcement" ? "announcement" : "note",
        authorLabel: String(doc.get("authorLabel") ?? "Member"),
        own: doc.get("authorUid") === uid,
        createdAt: doc.get("createdAt") instanceof Timestamp
          ? (doc.get("createdAt") as Timestamp).toMillis() : 0
      }))
    };
  }
);

export const deleteGroupPost = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = uidFor(request);
    let reference: ReturnType<typeof validateGroupPostReference>;
    try {
      reference = validateGroupPostReference(request.data?.groupId, request.data?.postId);
    } catch (error) {
      throw new HttpsError("invalid-argument", error instanceof Error ? error.message : "Invalid post reference.");
    }
    const groupRef = db.collection("study_groups").doc(reference.groupId);
    const postRef = groupRef.collection("posts").doc(reference.postId);
    return db.runTransaction(async (transaction) => {
      const [group, member, post] = await Promise.all([
        transaction.get(groupRef),
        transaction.get(groupRef.collection("members").doc(uid)),
        transaction.get(postRef)
      ]);
      if (!group.exists || !member.exists || !post.exists) {
        throw new HttpsError("permission-denied", "You cannot delete this post.");
      }
      if (post.get("authorUid") !== uid && group.get("ownerUid") !== uid) {
        throw new HttpsError("permission-denied", "Only the author or group owner can delete this post.");
      }
      transaction.delete(postRef);
      transaction.update(groupRef, { updatedAt: FieldValue.serverTimestamp() });
      return { deleted: true };
    });
  }
);
