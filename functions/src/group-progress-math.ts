export interface GroupProgressState {
  points: number;
  streak: number;
  lastActivityDay: string;
}

export interface GroupProgressResult extends GroupProgressState {
  awarded: boolean;
}

function previousUtcDay(day: string): string {
  const date = new Date(day + "T00:00:00.000Z");
  if (!Number.isFinite(date.getTime())) throw new Error("Invalid activity day.");
  date.setUTCDate(date.getUTCDate() - 1);
  return date.toISOString().slice(0, 10);
}

export function nextGroupProgress(
  current: GroupProgressState | null,
  today: string
): GroupProgressResult {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(today) ||
      !Number.isFinite(new Date(today + "T00:00:00.000Z").getTime())) {
    throw new Error("Invalid activity day.");
  }
  const points = Math.max(0, current?.points ?? 0);
  const streak = Math.max(0, current?.streak ?? 0);
  const lastActivityDay = current?.lastActivityDay ?? "";

  if (lastActivityDay === today) {
    return { points, streak, lastActivityDay, awarded: false };
  }
  const nextStreak = lastActivityDay === previousUtcDay(today) ? streak + 1 : 1;
  return {
    points: points + 10,
    streak: nextStreak,
    lastActivityDay: today,
    awarded: true
  };
}
