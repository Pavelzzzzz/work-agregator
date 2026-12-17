import { ref, type Ref } from "vue";

/**
 * Small helpers that remove the repeated
 * "loading = true / error = null / try-catch-finally" boilerplate
 * from the Pinia stores while keeping their observable behavior identical:
 * errors are swallowed into the store's `error` ref, never rethrown.
 */

export interface RequestState {
  loading: Ref<boolean>;
  error: Ref<string | null>;
}

export function createRequestState(): RequestState {
  return { loading: ref(false), error: ref(null) };
}

/** Extracts a human-readable message from an unknown rejection value. */
export function toErrorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback;
}

/**
 * Runs `action` with standard loading/error bookkeeping:
 * toggles `busy`, clears `error` on entry, stores a readable message on failure
 * and resolves to `undefined` instead of throwing.
 */
export async function runRequest<T>(
  busy: Ref<boolean>,
  error: Ref<string | null>,
  fallbackError: string,
  action: () => Promise<T>,
): Promise<T | undefined> {
  busy.value = true;
  error.value = null;
  try {
    return await action();
  } catch (e) {
    error.value = toErrorMessage(e, fallbackError);
    return undefined;
  } finally {
    busy.value = false;
  }
}
