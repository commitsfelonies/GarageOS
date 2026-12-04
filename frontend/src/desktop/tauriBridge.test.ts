import { describe, expect, it } from 'vitest';
import { normalizeBackendBaseUrl } from '../api/client';
import { isTauriDesktop, validateExternalHttpUrl } from './tauriBridge';

describe('Tauri desktop bridge & URL guards', () => {
  it('defaults to web mode outside Tauri desktop container', () => {
    expect(isTauriDesktop()).toBe(false);
  });

  it('allows valid http and https external URLs while rejecting dangerous protocols', () => {
    expect(validateExternalHttpUrl('https://garageos.example.com/doc.pdf')).toBe(
      'https://garageos.example.com/doc.pdf',
    );
    expect(validateExternalHttpUrl('http://localhost:9000/bucket/file.png')).toBe(
      'http://localhost:9000/bucket/file.png',
    );
    expect(() => validateExternalHttpUrl('javascript:alert(1)')).toThrow(/Blocked unsafe external URL/);
    expect(() => validateExternalHttpUrl('file:///C:/Windows/System32/cmd.exe')).toThrow(
      /Blocked unsafe external URL/,
    );
  });

  it('normalizes configurable desktop backend URLs safely', () => {
    expect(normalizeBackendBaseUrl('http://localhost:8080///')).toBe('http://localhost:8080');
    expect(normalizeBackendBaseUrl('https://api.garageos.example:8443/')).toBe(
      'https://api.garageos.example:8443',
    );
    expect(() => normalizeBackendBaseUrl('ftp://invalid.host')).toThrow(
      /Backend URL must start with http:\/\/ or https:\/\//,
    );
  });
});
