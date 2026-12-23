import { createHash, randomBytes } from "node:crypto";
import { FieldValue, getFirestore, Timestamp } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";

const db = getFirestore();
const MAX_GROUP_MEMBERS = 50;
const MAX_GROUPS_PER_USER = 20;

export function validateGroupName(value: unknown): string {
  if (typeof value !== "string") throw new HttpsError("invalid-argument", "Group name is required.");
  const name = value.replace(/[\u0000-\u001f\u007f]/g, "").trim();
  if (name.length < 3 || name.length > 60) {
    throw new HttpsError("invalid-argument", "Group name must contain 3 to 60 characters.");
  }
  return name;
}

export function validateGroupDescription(value: unknown): string {
  if (value === undefined || value === null) return "";
  if (typeof value !== "string") throw new HttpsError("invalid-argument", "Invalid group description.");
  const description = value.replace(/[\u0000-\u001f\u007f]/g, "").trim();
  if (description.length > 300) throw new HttpsError("invalid-argument", "Group description is too long.");
  return description;
}

export function normalizeInviteCode(value: unknown): string {
  if (typeof value !== "string") throw new HttpsError("invalid-argument", "Invite code is required.");
  const code = value.replace(/\s/g, "").toUpperCase();
  if (!/^[A-F0-9]{12}$/.test(code)) throw new HttpsError("invalid-argument", "Invalid invite code.");
  return code;
}

function inviteHash(code: string): string {
  return createHash("sha256").update(code, "utf8").digest("hex");
}

function requireUid(request: { auth?: { uid: string } | null }): string {
  if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Sign in to use study groups.");
  return request.auth.uid;
}

export const createStudyGroup = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = requireUid(request);
    const name = validateGroupName(request.data?.name);
    const description = validateGroupDescription(request.data?.description);
    const userGroups = db.collection("user_study_groups").doc(uid).collection("groups");
    const existing = await userGroups.limit(MAX_GROUPS_PER_USER + 1).get();
    if (existing.size >= MAX_GROUPS_PER_USER) {
      throw new HttpsError("resource-exhausted", "You have reached the study group limit.");
    }

    const code = randomBytes(6).toString("hex").toUpperCase();
    const groupRef = db.collection("study_groups").doc();
    const memberRef = groupRef.collection("members").doc(uid);
    const userGroupRef = userGroups.doc(groupRef.id);
    const now = Timestamp.now();

    await db.runTransaction(async (transaction) => {
      transaction.create(groupRef, {
        name,
        description,
        ownerUid: uid,
        inviteCodeHash: inviteHash(code),
        memberCount: 1,
        maxMembers: MAX_GROUP_MEMBERS,
        createdAt: now,
        updatedAt: now,
        status: "active"
      });
      transaction.create(memberRef, { uid, role: "owner", joinedAt: now });
      transaction.create(userGroupRef, { groupId: groupRef.id, joinedAt: now });
    });

    return { groupId: groupRef.id, inviteCode: code, name, memberCount: 1 };
  }
);

export const joinStudyGroup = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = requireUid(request);
    const code = normalizeInviteCode(request.data?.inviteCode);
    const userGroups = db.collection("user_study_groups").doc(uid).collection("groups");
    const currentGroups = await userGroups.limit(MAX_GROUPS_PER_USER + 1).get();
    if (currentGroups.size >= MAX_GROUPS_PER_USER) {
      throw new HttpsError("resource-exhausted", "You have reached the study group limit.");
    }

    const matches = await db.collection("study_groups")
      .where("inviteCodeHash", "==", inviteHash(code))
            .limit(1)
      .get();
    if (matches.empty) throw new HttpsError("not-found", "Study group not found. Check the invite code.");

    const groupRef = matches.docs[0].ref;
    const memberRef = groupRef.collection("members").doc(uid);
    const userGroupRef = userGroups.doc(groupRef.id);
    const joined = await db.runTransaction(async (transaction) => {
      const [groupSnapshot, memberSnapshot] = await Promise.all([
        transaction.get(groupRef),
        transaction.get(memberRef)
      ]);
      if (!groupSnapshot.exists || groupSnapshot.get("status") !== "active") {
        throw new HttpsError("not-found", "Study group is no longer available.");
      }
      if (memberSnapshot.exists) return false;
      const memberCount = Number(groupSnapshot.get("memberCount") ?? 0);
      const maxMembers = Number(groupSnapshot.get("maxMembers") ?? MAX_GROUP_MEMBERS);
      if (memberCount >= Math.min(maxMembers, MAX_GROUP_MEMBERS)) {
        throw new HttpsError("resource-exhausted", "This study group is full.");
      }
      const now = Timestamp.now();
      transaction.create(memberRef, { uid, role: "member", joinedAt: now });
      transaction.create(userGroupRef, { groupId: groupRef.id, joinedAt: now });
      transaction.update(groupRef, { memberCount: memberCount + 1, updatedAt: now });
      return true;
    });

    return { groupId: groupRef.id, joined };
  }
);

export const listMyStudyGroups = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = requireUid(request);
    const memberships = await db.collection("user_study_groups").doc(uid)
      .collection("groups").limit(MAX_GROUPS_PER_USER).get();
    const groups = await Promise.all(memberships.docs.map(async (membership) => {
      const group = await db.collection("study_groups").doc(membership.id).get();
      if (!group.exists || group.get("status") !== "active") return null;
      const data = group.data() ?? {};
      return {
        groupId: group.id,
        name: String(data.name ?? ""),
        description: String(data.description ?? ""),
        owner: data.ownerUid === uid,
        memberCount: Number(data.memberCount ?? 0),
        joinedAt: membership.get("joinedAt") instanceof Timestamp
          ? (membership.get("joinedAt") as Timestamp).toMillis()
          : 0
      };
    }));
    return { groups: groups.filter((group) => group !== null) };
  }
);

export const leaveStudyGroup = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = requireUid(request);
    const groupId = typeof request.data?.groupId === "string" ? request.data.groupId : "";
    if (!/^[A-Za-z0-9]{20}$/.test(groupId)) {
      throw new HttpsError("invalid-argument", "Invalid study group.");
    }

    const groupRef = db.collection("study_groups").doc(groupId);
    const memberRef = groupRef.collection("members").doc(uid);
    const userGroupRef = db.collection("user_study_groups").doc(uid).collection("groups").doc(groupId);

    const left = await db.runTransaction(async (transaction) => {
      const [groupSnapshot, memberSnapshot] = await Promise.all([
        transaction.get(groupRef),
        transaction.get(memberRef)
      ]);
      if (!groupSnapshot.exists || !memberSnapshot.exists) return false;
      if (groupSnapshot.get("ownerUid") === uid) {
        throw new HttpsError("failed-precondition", "The group owner must transfer ownership or close the group before leaving.");
      }
      const memberCount = Number(groupSnapshot.get("memberCount") ?? 1);
      transaction.delete(memberRef);
      transaction.delete(userGroupRef);
      transaction.update(groupRef, {
        memberCount: Math.max(1, memberCount - 1),
        updatedAt: FieldValue.serverTimestamp()
      });
      return true;
    });
    return { left };
  }
);

export const closeStudyGroup = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = requireUid(request);
    const groupId = typeof request.data?.groupId === "string" ? request.data.groupId : "";
    if (!/^[A-Za-z0-9]{20}$/.test(groupId)) {
      throw new HttpsError("invalid-argument", "Invalid study group.");
    }
    const groupRef = db.collection("study_groups").doc(groupId);
    const membersRef = groupRef.collection("members");
    await db.runTransaction(async (transaction) => {
      const groupSnapshot = await transaction.get(groupRef);
      if (!groupSnapshot.exists) throw new HttpsError("not-found", "Study group not found.");
      if (groupSnapshot.get("ownerUid") !== uid) {
        throw new HttpsError("permission-denied", "Only the group owner can close this group.");
      }
      const members = await transaction.get(membersRef);
      if (members.size > MAX_GROUP_MEMBERS) {
        throw new HttpsError("failed-precondition", "Group membership is inconsistent.");
      }
      for (const member of members.docs) {
        transaction.delete(member.ref);
        transaction.delete(db.collection("user_study_groups").doc(member.id)
          .collection("groups").doc(groupId));
      }
      transaction.delete(groupRef);
    });
    return { closed: true };
  }
);
