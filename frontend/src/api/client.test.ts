import { describe, expect, it, beforeEach } from 'vitest';
import { clearAccessToken, getAccessToken, setAccessToken } from './client';

describe('in-memory access token store', () => {
  beforeEach(() => {
    clearAccessToken();
  });

  it('stores access token strictly in memory without touching Web Storage', () => {
    setAccessToken('jwt-sample-token');
    expect(getAccessToken()).toBe('jwt-sample-token');

    if (typeof window !== 'undefined') {
      expect(window.localStorage.length).toBe(0);
      expect(window.sessionStorage.length).toBe(0);
    }

    clearAccessToken();
    expect(getAccessToken()).toBeNull();
  });
});
