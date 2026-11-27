/**
 * Checks a form runs before asking the backend. Each returns the message to show, or undefined.
 * The backend applies the same rules and has the last word.
 */

export function validateEmail(value: string): string | undefined {
  return /^\S+@\S+\.\S+$/.test(value.trim()) ? undefined : 'Enter your email address';
}

export function validateNewPassword(value: string): string | undefined {
  return value.length >= 8 ? undefined : 'Use at least 8 characters';
}

export function validateRequired(value: string): string | undefined {
  return value.length > 0 ? undefined : 'Required';
}

export function validateCode(value: string): string | undefined {
  return /^\d{6}$/.test(value.trim()) ? undefined : 'Enter the 6 digits from the email';
}

export function validateUsername(value: string): string | undefined {
  return /^[A-Za-z0-9_]{3,20}$/.test(value.trim())
    ? undefined
    : 'Use 3 to 20 letters, digits or underscores';
}

export function validateDisplayName(value: string): string | undefined {
  return value.trim().length <= 40 ? undefined : 'Use at most 40 characters';
}
