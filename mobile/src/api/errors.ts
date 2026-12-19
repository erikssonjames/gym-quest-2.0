/**
 * A failed API call. `requestId` is what to quote when reporting it; it finds the backend log lines.
 * `code` says which failure it was (for example `email_taken`), for the few places that react to one.
 */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly requestId: string | undefined,
    readonly code?: string,
    /** Messages for single form fields, keyed by field name. Only on `validation_failed`. */
    readonly fieldErrors: Record<string, string> = {}
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

type Problem = {
  detail?: string;
  title?: string;
  requestId?: string;
  code?: string;
  errors?: { field?: string; message?: string }[];
};

// Failures that are about one input, and the form field they belong under.
const FIELD_OF_CODE: Record<string, string> = {
  email_taken: 'email',
  username_taken: 'username',
  invalid_code: 'code',
  wrong_password: 'currentPassword',
  consent_required: 'kg',
};

/** Turns the backend's problem document into an ApiError. */
export function toApiError(problem: unknown, response: Response): ApiError {
  const body = (problem ?? {}) as Problem;
  const fieldErrors: Record<string, string> = {};
  for (const error of body.errors ?? []) {
    if (error.field && error.message && !(error.field in fieldErrors)) {
      fieldErrors[error.field] = error.message;
    }
  }
  if (body.code && body.code in FIELD_OF_CODE && body.detail) {
    fieldErrors[FIELD_OF_CODE[body.code]] = body.detail;
  }
  return new ApiError(
    body.detail ?? body.title ?? `Request failed (${response.status})`,
    response.status,
    body.requestId ?? response.headers.get('X-Request-Id') ?? undefined,
    body.code,
    fieldErrors
  );
}

/** Returns the body of a successful call, or throws the backend's problem as an ApiError. */
export function unwrap<T>(result: { data?: T; error?: unknown; response: Response }): T {
  if (!result.response.ok) {
    throw toApiError(result.error, result.response);
  }
  return result.data as T;
}

/**
 * Whether asking again could end differently: the request never got an answer, or the backend
 * tripped over itself. An answer that says the request was wrong (4xx) stays the same.
 */
export function isTransient(error: unknown): boolean {
  return !(error instanceof ApiError) || error.status >= 500;
}

/** What to show a person when something failed: a sentence, and a reference if the backend gave one. */
export function describeError(error: unknown): { message: string; requestId?: string } {
  if (error instanceof ApiError) {
    return { message: error.message, requestId: error.requestId };
  }
  // fetch rejects with a TypeError when the request never got an answer.
  return { message: 'Could not reach HeroWeight. Check your connection and try again.' };
}

/** The backend's message for one form field, if the failure was about that field. */
export function fieldError(error: unknown, field: string): string | undefined {
  return error instanceof ApiError ? error.fieldErrors[field] : undefined;
}

/**
 * The failure to show for the form as a whole. Undefined when the backend's complaint was about
 * single fields, which show their own messages.
 */
export function formError(error: unknown): unknown {
  return error instanceof ApiError && Object.keys(error.fieldErrors).length > 0 ? undefined : error;
}
