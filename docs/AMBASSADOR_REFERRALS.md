# Ambassador and invite codes

Mozakra supports a simple referral flow for authenticated users.

## User flow

- In Profile, a user can create an invite code and share it through Android's share sheet.
- The invite owner sees the count of successfully redeemed referrals.
- A new user can enter a friend's 12-character hexadecimal code.
- Each account can redeem one invite only.
- Self-referrals and invalid/inactive codes are rejected.

## Security model

- The Edge Function requires a valid Supabase JWT and derives the user ID from the verified token.
- The client never supplies an owner ID or referred-user ID.
- Invite codes are generated with the Web Crypto secure random generator.
- Only SHA-256 hashes are used for lookup/redemption; raw invite codes are returned only to the owner.
- Referral mutations run through `SECURITY DEFINER` RPC functions granted only to `service_role`.
- The referral table's primary key on `referred_user_id` prevents duplicate redemptions.
- The owner row is locked during redemption so referral counts are incremented atomically.

## Current scope

This feature tracks invite attribution and referral counts. It does not issue cash, discounts, premium access, or other rewards. Any reward program requires a separate reviewed policy and abuse-prevention rules.
