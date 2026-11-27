import { api } from './client';
import { clientSessionId } from './context';

jest.mock('expo-crypto', () => ({
  randomUUID: () => jest.requireActual('node:crypto').randomUUID(),
}));

describe('api client', () => {
  it('sends the ids the backend logs on every request', async () => {
    const sent: Headers[] = [];
    const fetch = async (request: Request) => {
      sent.push(request.headers);
      return Response.json({ version: '0.1.0', commit: 'abc1234', minAppVersion: '0.1.0' });
    };

    await api.GET('/api/v1/meta', { fetch });
    await api.GET('/api/v1/meta', { fetch });

    const [first, second] = sent;
    expect(first.get('X-Client-Session-Id')).toBe(clientSessionId);
    expect(second.get('X-Client-Session-Id')).toBe(clientSessionId);
    expect(first.get('X-App-Version')).toMatch(/^\d+\.\d+\.\d+/);
    expect(first.get('X-Platform')).toBeTruthy();
    expect(first.get('X-Request-Id')).toMatch(/^[0-9a-f-]{36}$/);
    expect(second.get('X-Request-Id')).not.toBe(first.get('X-Request-Id'));
  });
});
