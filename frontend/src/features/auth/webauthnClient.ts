import type { PasskeyAuthenticationOptions, PasskeyRegistrationOptions } from '../../api/types';

export function isWebAuthnSupported(): boolean {
  return (
    typeof window !== 'undefined' &&
    window.isSecureContext &&
    typeof window.PublicKeyCredential !== 'undefined' &&
    typeof navigator !== 'undefined' &&
    Boolean(navigator.credentials)
  );
}

function assertWebAuthnReady(): void {
  if (typeof window !== 'undefined' && !window.isSecureContext) {
    throw new Error(
      'Passkeys require a secure HTTPS connection (or localhost). Open GarageOS over HTTPS on mobile.',
    );
  }
  if (!isWebAuthnSupported()) {
    throw new Error(
      'WebAuthn passkeys are not supported in this mobile browser. Use Password or Mobile OTP instead.',
    );
  }
}

function normalizeWebAuthnError(err: unknown, fallback: string): Error {
  if (err instanceof DOMException) {
    if (err.name === 'NotAllowedError' || err.name === 'AbortError') {
      return new Error(
        'Passkey prompt was cancelled or timed out. Make sure Face ID, fingerprint, or device screen lock is enabled.',
      );
    }
    if (err.name === 'SecurityError') {
      return new Error('Passkey domain mismatch or insecure connection. Verify you are on the configured HTTPS host.');
    }
  }
  return err instanceof Error ? err : new Error(fallback);
}

function base64UrlToUint8Array(base64Url: string): Uint8Array<ArrayBuffer> {
  const normalized = base64Url.replace(/-/g, '+').replace(/_/g, '/');
  const padding = '='.repeat((4 - (normalized.length % 4)) % 4);
  const raw = atob(normalized + padding);
  const buffer = new ArrayBuffer(raw.length);
  const bytes = new Uint8Array(buffer);
  for (let i = 0; i < raw.length; i++) {
    bytes[i] = raw.charCodeAt(i);
  }
  return bytes;
}

function bufferToBase64Url(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let binary = '';
  for (let i = 0; i < bytes.byteLength; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export async function startPasskeyCreation(options: PasskeyRegistrationOptions): Promise<string> {
  assertWebAuthnReady();

  const publicKey: PublicKeyCredentialCreationOptions = {
    challenge: base64UrlToUint8Array(options.challenge),
    rp: options.rp,
    user: {
      id: base64UrlToUint8Array(options.user.id),
      name: options.user.name,
      displayName: options.user.displayName,
    },
    pubKeyCredParams: options.pubKeyCredParams,
    timeout: options.timeout,
    excludeCredentials: options.excludeCredentials.map((cred) => ({
      type: cred.type,
      id: base64UrlToUint8Array(cred.id),
      transports: cred.transports as AuthenticatorTransport[] | undefined,
    })),
    authenticatorSelection: {
      residentKey: (options.authenticatorSelection.residentKey as ResidentKeyRequirement) || 'preferred',
      userVerification:
        (options.authenticatorSelection.userVerification as UserVerificationRequirement) || 'preferred',
    },
    attestation: (options.attestation as AttestationConveyancePreference) || 'none',
  };

  let credential: PublicKeyCredential | null;
  try {
    credential = (await navigator.credentials.create({ publicKey })) as PublicKeyCredential | null;
  } catch (err) {
    throw normalizeWebAuthnError(err, 'Passkey registration failed.');
  }
  if (!credential) {
    throw new Error('Passkey registration was cancelled.');
  }

  const response = credential.response as AuthenticatorAttestationResponse & {
    getTransports?: () => string[];
  };

  const payload = {
    id: credential.id,
    rawId: bufferToBase64Url(credential.rawId),
    type: credential.type,
    authenticatorAttachment: credential.authenticatorAttachment ?? null,
    response: {
      clientDataJSON: bufferToBase64Url(response.clientDataJSON),
      attestationObject: bufferToBase64Url(response.attestationObject),
      transports: typeof response.getTransports === 'function' ? response.getTransports() : [],
    },
    clientExtensionResults: credential.getClientExtensionResults(),
  };

  return JSON.stringify(payload);
}

export async function startPasskeyAssertion(options: PasskeyAuthenticationOptions): Promise<string> {
  assertWebAuthnReady();

  const publicKey: PublicKeyCredentialRequestOptions = {
    challenge: base64UrlToUint8Array(options.challenge),
    timeout: options.timeout,
    rpId: options.rpId,
    allowCredentials:
      options.allowCredentials.length > 0
        ? options.allowCredentials.map((cred) => ({
            type: cred.type,
            id: base64UrlToUint8Array(cred.id),
            transports: cred.transports as AuthenticatorTransport[] | undefined,
          }))
        : undefined,
    userVerification: (options.userVerification as UserVerificationRequirement) || 'preferred',
  };

  let credential: PublicKeyCredential | null;
  try {
    credential = (await navigator.credentials.get({ publicKey })) as PublicKeyCredential | null;
  } catch (err) {
    throw normalizeWebAuthnError(err, 'Passkey verification failed.');
  }
  if (!credential) {
    throw new Error('Passkey verification was cancelled.');
  }

  const response = credential.response as AuthenticatorAssertionResponse;
  const payload = {
    id: credential.id,
    rawId: bufferToBase64Url(credential.rawId),
    type: credential.type,
    authenticatorAttachment: credential.authenticatorAttachment ?? null,
    response: {
      clientDataJSON: bufferToBase64Url(response.clientDataJSON),
      authenticatorData: bufferToBase64Url(response.authenticatorData),
      signature: bufferToBase64Url(response.signature),
      userHandle: response.userHandle ? bufferToBase64Url(response.userHandle) : null,
    },
    clientExtensionResults: credential.getClientExtensionResults(),
  };

  return JSON.stringify(payload);
}
