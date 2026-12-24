import { createHash, randomBytes } from "node:crypto";
import { getFirestore, Timestamp } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { normalizeAmbassadorCode } from "./ambassador-validation.js";

const db = getFirestore();

function requireUid(request: { auth?: { uid: string } | null }): string {
  if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Sign in to manage student invitations.");
  return request.auth.uid;
}

function codeHash(code: string): string {
  return createHash("sha256").update(code, "utf8").digest("hex");
}

export const createAmbassadorInvite = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = requireUid(request);
    const inviteRef = db.collection("ambassador_invites").doc(uid);
    const existing = await inviteRef.get();
    if (existing.exists) {
      return {
        code: String(existing.get("code") ?? ""),
        referrals: Math.max(0, Number(existing.get("referrals") ?? 0))
      };
    }

    const code = randomBytes(5).toString("hex").toUpperCase();
    const hash = codeHash(code);
    const codeRef = db.collection("ambassador_invite_codes").doc(hash);
    const now = Timestamp.now();
    await db.runTransaction(async (transaction) => {
      const current = await transaction.get(inviteRef);
      if (current.exists) return;
      transaction.create(inviteRef, { code, codeHash: hash, referrals: 0, createdAt: now, active: true });
      transaction.create(codeRef, { ownerUid: uid, active: true, referrals: 0, createdAt: now });
    });
    const saved = await inviteRef.get();
    return {
      code: String(saved.get("code") ?? code),
      referrals: Math.max(0, Number(saved.get("referrals") ?? 0))
    };
  }
);

export const redeemAmbassadorInvite = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = requireUid(request);
    let code: string;
    try {
      code = normalizeAmbassadorCode(request.data?.code);
    } catch (error) {
      throw new HttpsError("invalid-argument", error instanceof Error ? error.message : "Invalid invitation code.");
    }
    const codeRef = db.collection("ambassador_invite_codes").doc(codeHash(code));
    const redemptionRef = db.collection("ambassador_referrals").doc(uid);
    await db.runTransaction(async (transaction) => {
      const [invite, redemption] = await Promise.all([
        transaction.get(codeRef), transaction.get(redemptionRef)
      ]);
      if (!invite.exists || invite.get("active") !== true) {
        throw new HttpsError("not-found", "Invitation code was not found or is inactive.");
      }
      const ownerUid = invite.get("ownerUid");
      if (ownerUid === uid) throw new HttpsError("failed-precondition", "You cannot redeem your own invitation.");
      if (redemption.exists) throw new HttpsError("already-exists", "An invitation has already been applied to this account.");
      transaction.create(redemptionRef, { ownerUid, createdAt: Timestamp.now() });
      transaction.update(codeRef, { referrals: Number(invite.get("referrals") ?? 0) + 1 });
      transaction.update(db.collection("ambassador_invites").doc(String(ownerUid)), {
        referrals: Number(invite.get("referrals") ?? 0) + 1
      });
    });
    return { redeemed: true };
  }
);

export const getAmbassadorInviteStats = onCall(
  { region: "us-central1", enforceAppCheck: true, maxInstances: 5 },
  async (request) => {
    const uid = requireUid(request);
    const invite = await db.collection("ambassador_invites").doc(uid).get();
    if (!invite.exists) return { code: null, referrals: 0 };
    return {
      code: String(invite.get("code") ?? ""),
      referrals: Math.max(0, Number(invite.get("referrals") ?? 0))
    };
  }
);
