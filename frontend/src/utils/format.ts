/**
 * Shared date/number formatting helpers used across components.
 * Previously each component carried its own private copy of these.
 */

/** Locale date for a valid timestamp; falls back to the raw string when unparseable. */
export function formatDate(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleDateString();
}

/** Locale time for a valid timestamp; empty string when unparseable. */
export function formatTime(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "";
  return date.toLocaleTimeString();
}

/**
 * Human-readable salary range: "1,000–5,000 USD", "from 2,000 EUR",
 * "up to 8,000 RUB", "3,000 USD" (min === max). Null when no salary info.
 */
export function formatSalary(
  min: number | null | undefined,
  max: number | null | undefined,
  currency?: string | null,
): string | null {
  if (min == null && max == null) return null;
  const fmt = (value: number) => value.toLocaleString();
  const suffix = currency ? ` ${currency}` : "";
  if (min != null && max != null) {
    if (min === max) return `${fmt(min)}${suffix}`;
    return `${fmt(min)}–${fmt(max)}${suffix}`;
  }
  if (min != null) return `from ${fmt(min)}${suffix}`;
  return `up to ${fmt(max as number)}${suffix}`;
}
