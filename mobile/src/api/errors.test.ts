import { ApiError, describeError, fieldError, formError, toApiError } from './errors';

const problem = (body: object, status = 400) =>
  toApiError(body, new Response(null, { status, headers: { 'X-Request-Id': 'from-header' } }));

describe('toApiError', () => {
  it('keeps the message, the code and the request id of a problem document', () => {
    const error = problem(
      { detail: 'Wrong email or password.', code: 'invalid_credentials', requestId: 'req-1' },
      401
    );

    expect(error.message).toBe('Wrong email or password.');
    expect(error.status).toBe(401);
    expect(error.code).toBe('invalid_credentials');
    expect(describeError(error)).toEqual({ message: 'Wrong email or password.', requestId: 'req-1' });
    // Nothing about a single field, so the whole form shows it.
    expect(formError(error)).toBe(error);
  });

  it('falls back to the response header for the request id', () => {
    expect(problem({}).requestId).toBe('from-header');
  });

  it('files validation messages under their fields', () => {
    const error = problem({
      detail: 'Some fields are not valid.',
      code: 'validation_failed',
      errors: [
        { field: 'email', message: 'must be a well-formed email address' },
        { field: 'password', message: 'must be at least 8 characters' },
      ],
    });

    expect(fieldError(error, 'email')).toBe('must be a well-formed email address');
    expect(fieldError(error, 'password')).toBe('must be at least 8 characters');
    expect(fieldError(error, 'username')).toBeUndefined();
    expect(formError(error)).toBeUndefined();
  });

  it('files a failure about one input under that input', () => {
    const error = problem({ detail: 'That username is taken. Try another.', code: 'username_taken' }, 409);

    expect(fieldError(error, 'username')).toBe('That username is taken. Try another.');
    expect(formError(error)).toBeUndefined();
  });
});

describe('describeError', () => {
  it('explains a request that got no answer', () => {
    expect(describeError(new TypeError('Network request failed')).message).toMatch(/Could not reach/);
    expect(new ApiError('x', 500, undefined).fieldErrors).toEqual({});
  });
});
