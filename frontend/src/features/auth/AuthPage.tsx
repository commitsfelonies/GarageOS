import { useEffect, useState, type FormEvent } from 'react';
import { Fingerprint, KeyRound, MailCheck, ShieldCheck, Smartphone } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { authApi } from '../../api/endpoints';
import { useAuth } from './authContextValue';
import { isWebAuthnSupported, startPasskeyAssertion } from './webauthnClient';
import { BackendConnectionBar } from '../../desktop/BackendConnectionBar';

type AuthChannel = 'email' | 'mobile' | 'passkey' | 'recovery';

export function AuthPage() {
  const { login, register, completeAuthSession } = useAuth();
  const [channel, setChannel] = useState<AuthChannel>('email');
  const [mode, setMode] = useState<'login' | 'register'>('login');

  // Email / password state
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [fullName, setFullName] = useState('');
  const [phone, setPhone] = useState('');

  // Mobile OTP & controlled registration state
  const [mobileInput, setMobileInput] = useState('');
  const [otpInput, setOtpInput] = useState('');
  const [mobileStep, setMobileStep] = useState<'phone' | 'otp' | 'complete_reg'>('phone');
  const [registrationToken, setRegistrationToken] = useState<string | null>(null);
  const [regName, setRegName] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [emailCodeSent, setEmailCodeSent] = useState(false);
  const [emailCode, setEmailCode] = useState('');
  const [otpCooldown, setOtpCooldown] = useState(0);
  const [otpNotice, setOtpNotice] = useState<string | null>(null);

  // Passkey state
  const [passkeyEmailHint, setPasskeyEmailHint] = useState('');

  // Recovery state
  const [recoveryEmail, setRecoveryEmail] = useState('');
  const [recoveryCode, setRecoveryCode] = useState('');
  const [recoveryPassword, setRecoveryPassword] = useState('');
  const [recoveryStep, setRecoveryStep] = useState<'email' | 'code'>('email');

  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    if (otpCooldown <= 0) return;
    const timer = window.setInterval(() => {
      setOtpCooldown((prev) => (prev > 0 ? prev - 1 : 0));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [otpCooldown]);

  const clearFeedback = () => {
    setError(null);
    setInfo(null);
  };

  const extractApiError = (err: unknown, fallback: string) => {
    if (err instanceof ApiClientError) {
      const fieldErrors = err.payload?.errors
        ? Object.values(err.payload.errors).join(', ')
        : null;
      return fieldErrors || err.message;
    }
    return err instanceof Error ? err.message : fallback;
  };

  const handleEmailPasswordSubmit = async (event: FormEvent) => {
    event.preventDefault();
    clearFeedback();
    setIsSubmitting(true);
    try {
      if (mode === 'login') {
        await login(email, password);
      } else {
        await register({
          email,
          password,
          fullName,
          phone: phone.trim() ? phone.trim() : undefined,
        });
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to reach GarageOS server'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleSendMobileOtp = async (event: FormEvent) => {
    event.preventDefault();
    clearFeedback();
    setIsSubmitting(true);
    try {
      const res = await authApi.sendMobileOtp(mobileInput);
      setMobileStep('otp');
      setOtpCooldown(res.resendCooldownSeconds);
      setOtpNotice(
        res.providerMode === 'DEV_LOCAL'
          ? `Dev mode active: verification code sent to local Mailpit inbox for ${res.maskedPhone}.`
          : res.message,
      );
    } catch (err) {
      setError(extractApiError(err, 'Unable to send SMS OTP'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleVerifyMobileOtp = async (event: FormEvent) => {
    event.preventDefault();
    clearFeedback();
    setIsSubmitting(true);
    try {
      const res = await authApi.verifyMobileOtp(mobileInput, otpInput);
      if (res.status === 'AUTHENTICATED' && res.accessToken && res.user) {
        completeAuthSession({ accessToken: res.accessToken, user: res.user });
      } else if (res.status === 'REGISTRATION_REQUIRED' && res.registrationToken) {
        setRegistrationToken(res.registrationToken);
        setMobileStep('complete_reg');
        setInfo('Mobile verified. Complete your profile and verify your email address.');
      }
    } catch (err) {
      setError(extractApiError(err, 'OTP verification failed'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleSendRegEmailCode = async () => {
    if (!registrationToken) return;
    clearFeedback();
    setIsSubmitting(true);
    try {
      const res = await authApi.sendRegistrationEmailCode({
        registrationToken,
        fullName: regName,
        email: regEmail,
      });
      setEmailCodeSent(true);
      setInfo(`${res.message} (${res.maskedEmail})`);
    } catch (err) {
      setError(extractApiError(err, 'Could not send email verification code'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleCompleteMobileRegistration = async (event: FormEvent) => {
    event.preventDefault();
    if (!registrationToken) return;
    clearFeedback();
    setIsSubmitting(true);
    try {
      const res = await authApi.completeMobileRegistration({
        registrationToken,
        fullName: regName,
        email: regEmail,
        emailCode,
      });
      completeAuthSession(res);
    } catch (err) {
      setError(extractApiError(err, 'Could not complete registration'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handlePasskeySignIn = async (event: FormEvent) => {
    event.preventDefault();
    clearFeedback();
    if (!isWebAuthnSupported()) {
      setError('Passkeys require a WebAuthn-compatible browser and secure origin.');
      return;
    }
    setIsSubmitting(true);
    try {
      const options = await authApi.beginPasskeyLogin(passkeyEmailHint.trim() || undefined);
      const assertionJson = await startPasskeyAssertion(options);
      const authRes = await authApi.finishPasskeyLogin(assertionJson);
      completeAuthSession(authRes);
    } catch (err) {
      setError(extractApiError(err, 'Passkey authentication failed'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleInitiateRecovery = async (event: FormEvent) => {
    event.preventDefault();
    clearFeedback();
    setIsSubmitting(true);
    try {
      const res = await authApi.initiateRecovery(recoveryEmail);
      setRecoveryStep('code');
      setInfo(res.message);
    } catch (err) {
      setError(extractApiError(err, 'Could not initiate account recovery'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleConfirmRecovery = async (event: FormEvent) => {
    event.preventDefault();
    clearFeedback();
    setIsSubmitting(true);
    try {
      const res = await authApi.confirmRecovery({
        email: recoveryEmail,
        recoveryCode,
        newPassword: recoveryPassword.trim() || undefined,
      });
      completeAuthSession(res);
    } catch (err) {
      setError(extractApiError(err, 'Account recovery verification failed'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const inputClass =
    'w-full rounded-xl border border-[#762BFF]/40 bg-[#171027]/85 px-3.5 py-2.5 text-base sm:text-sm text-[#F8F7FC] placeholder-[#A6A0B5]/65 transition focus:border-[#FF278B] focus:ring-2 focus:ring-[#FF278B]/25 focus:outline-none';

  return (
    <div className="relative flex min-h-[100dvh] flex-col items-center justify-center overflow-x-clip bg-[#09070F] px-3.5 pt-[max(1.5rem,env(safe-area-inset-top))] pb-[max(1.5rem,env(safe-area-inset-bottom))] text-[#F8F7FC] sm:px-4">
      {/* Full-Screen Vice City Pink Sunset Skyline & Palm Backdrop */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-0 bg-cover bg-center bg-no-repeat"
        style={{ backgroundImage: "url('/vice-sunset-bg.jpg')" }}
      />
      {/* Atmospheric pink/purple dusk overlay + subtle darkening center vignette for high readability */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-0"
        style={{
          background:
            'radial-gradient(circle at 50% 30%, rgba(255,39,139,0.22) 0%, rgba(23,16,39,0.58) 48%, rgba(9,7,15,0.88) 100%)',
        }}
      />

      <div className="relative z-10 flex w-full max-w-md flex-col items-center">
        {/* TOP LOGO — Strictly positioned ABOVE the login panel, centrally aligned with illuminated neon edges */}
        <div className="mb-6 flex flex-col items-center text-center vc-animate-enter">
          <h1 className="sr-only">GarageOS</h1>
          <div className="relative flex items-center justify-center">
            <div
              aria-hidden="true"
              className="pointer-events-none absolute inset-0 scale-110 rounded-full opacity-65 blur-2xl"
              style={{
                background:
                  'radial-gradient(circle, rgba(255,39,139,0.55) 0%, rgba(118,43,255,0.38) 55%, rgba(255,120,71,0.18) 80%, transparent 100%)',
              }}
            />
            <img
              src="/garageos-logo.png"
              alt="GarageOS Neon Emblem"
              className="relative h-auto w-56 max-w-[76vw] select-none object-contain vc-logo-glow sm:w-68"
            />
          </div>
          <p className="mt-2 text-xs font-medium tracking-[0.2em] text-[#FFB17A] uppercase drop-shadow">
            Neon Automotive Command Centre
          </p>
        </div>

        {/* Central Translucent Dark Glass Login Card Beneath the Logo */}
        <div className="w-full rounded-2xl bg-gradient-to-br from-[#FF278B]/45 via-[#762BFF]/40 to-[#FF7847]/35 p-[1px] shadow-[0_24px_65px_rgba(9,7,15,0.85)] vc-animate-enter">
          <div className="w-full rounded-2xl bg-[#09070F]/84 p-4 backdrop-blur-xl sm:p-7">
            {/* Auth Method Switcher */}
            <div className="mb-5 grid grid-cols-3 gap-1 rounded-xl border border-white/10 bg-[#171027]/80 p-1 text-[11px] sm:text-xs">
              <button
                type="button"
                onClick={() => {
                  setChannel('email');
                  clearFeedback();
                }}
                className={`inline-flex min-h-[44px] items-center justify-center gap-1 rounded-lg px-1.5 py-2 font-semibold whitespace-nowrap transition ${
                  channel === 'email'
                    ? 'bg-gradient-to-r from-[#FF278B]/25 to-[#762BFF]/30 text-[#F8F7FC] ring-1 ring-[#FF278B]/50'
                    : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
                }`}
              >
                <KeyRound className="h-3.5 w-3.5 shrink-0 text-[#FF278B]" />
                Password
              </button>
              <button
                type="button"
                onClick={() => {
                  setChannel('mobile');
                  clearFeedback();
                }}
                className={`inline-flex min-h-[44px] items-center justify-center gap-1 rounded-lg px-1.5 py-2 font-semibold whitespace-nowrap transition ${
                  channel === 'mobile'
                    ? 'bg-gradient-to-r from-[#FF278B]/25 to-[#762BFF]/30 text-[#F8F7FC] ring-1 ring-[#FF278B]/50'
                    : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
                }`}
              >
                <Smartphone className="h-3.5 w-3.5 shrink-0 text-[#35D9E8]" />
                Mobile OTP
              </button>
              <button
                type="button"
                onClick={() => {
                  setChannel('passkey');
                  clearFeedback();
                }}
                className={`inline-flex min-h-[44px] items-center justify-center gap-1 rounded-lg px-1.5 py-2 font-semibold whitespace-nowrap transition ${
                  channel === 'passkey'
                    ? 'bg-gradient-to-r from-[#FF278B]/25 to-[#762BFF]/30 text-[#F8F7FC] ring-1 ring-[#FF278B]/50'
                    : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
                }`}
              >
                <Fingerprint className="h-3.5 w-3.5 shrink-0 text-[#FFB17A]" />
                Passkey
              </button>
            </div>

            {info && (
              <div className="mb-4 rounded-xl border border-[#35D9E8]/40 bg-[#35D9E8]/10 px-3.5 py-2.5 text-xs text-[#35D9E8]">
                {info}
              </div>
            )}

            {error && (
              <div className="mb-4 rounded-xl border border-[#FF4D68]/50 bg-[#FF4D68]/15 px-3.5 py-2.5 text-xs text-[#F8F7FC]">
                {error}
              </div>
            )}

            {channel === 'email' && (
              <>
                <div className="mb-5 grid grid-cols-2 rounded-xl border border-white/10 bg-[#171027]/70 p-1">
                  <button
                    type="button"
                    onClick={() => {
                      setMode('login');
                      clearFeedback();
                    }}
                    className={`rounded-lg py-2 text-sm font-semibold transition ${
                      mode === 'login'
                        ? 'bg-[#111426] text-[#F8F7FC] ring-1 ring-[#762BFF]/50'
                        : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
                    }`}
                  >
                    Sign In
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setMode('register');
                      clearFeedback();
                    }}
                    className={`rounded-lg py-2 text-sm font-semibold transition ${
                      mode === 'register'
                        ? 'bg-[#111426] text-[#F8F7FC] ring-1 ring-[#762BFF]/50'
                        : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
                    }`}
                  >
                    Create Account
                  </button>
                </div>

                <form onSubmit={handleEmailPasswordSubmit} className="space-y-4">
                  {mode === 'register' && (
                    <>
                      <div>
                        <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
                          Full Name
                        </label>
                        <input
                          type="text"
                          required
                          minLength={2}
                          value={fullName}
                          onChange={(e) => setFullName(e.target.value)}
                          placeholder="Aarav Mehta"
                          className={inputClass}
                        />
                      </div>
                      <div>
                        <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
                          Phone <span className="font-normal text-[#A6A0B5]/60">(optional)</span>
                        </label>
                        <input
                          type="tel"
                          value={phone}
                          onChange={(e) => setPhone(e.target.value)}
                          placeholder="+91 98765 43210"
                          className={inputClass}
                        />
                      </div>
                    </>
                  )}

                  <div>
                    <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
                      Email Address
                    </label>
                    <input
                      type="email"
                      required
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      placeholder="owner@example.com"
                      className={inputClass}
                    />
                  </div>

                  <div>
                    <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
                      Password
                    </label>
                    <input
                      type="password"
                      required
                      minLength={mode === 'register' ? 8 : 1}
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      placeholder={mode === 'register' ? 'Minimum 8 characters' : '••••••••'}
                      className={inputClass}
                    />
                  </div>

                  <button
                    type="submit"
                    disabled={isSubmitting}
                    className="w-full rounded-xl px-4 py-2.5 text-sm font-semibold vc-btn-primary disabled:opacity-60"
                  >
                    {isSubmitting
                      ? 'Please wait...'
                      : mode === 'login'
                        ? 'Sign In to GarageOS'
                        : 'Create Personal Garage'}
                  </button>
                </form>
              </>
            )}

            {channel === 'mobile' && (
              <div className="space-y-4">
                {mobileStep === 'phone' && (
                  <form onSubmit={handleSendMobileOtp} className="space-y-4">
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
                        Indian Mobile Number
                      </label>
                      <input
                        type="tel"
                        required
                        value={mobileInput}
                        onChange={(e) => setMobileInput(e.target.value)}
                        placeholder="+91 98765 43210"
                        className={inputClass}
                      />
                      <p className="mt-1.5 text-[11px] text-[#A6A0B5]">
                        Works for existing accounts or creates a verified mobile-linked profile.
                      </p>
                    </div>
                    <button
                      type="submit"
                      disabled={isSubmitting}
                      className="w-full rounded-xl px-4 py-2.5 text-sm font-semibold vc-btn-primary disabled:opacity-60"
                    >
                      {isSubmitting ? 'Sending OTP...' : 'Send Mobile OTP'}
                    </button>
                  </form>
                )}

                {mobileStep === 'otp' && (
                  <form onSubmit={handleVerifyMobileOtp} className="space-y-4">
                    {otpNotice && (
                      <p className="rounded-lg border border-[#762BFF]/30 bg-[#171027] px-3 py-2 text-xs text-[#A6A0B5]">
                        {otpNotice}
                      </p>
                    )}
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
                        6-Digit Verification OTP
                      </label>
                      <input
                        type="text"
                        inputMode="numeric"
                        pattern="[0-9]*"
                        autoComplete="one-time-code"
                        enterKeyHint="done"
                        required
                        minLength={4}
                        maxLength={8}
                        value={otpInput}
                        onChange={(e) => setOtpInput(e.target.value)}
                        placeholder="Enter 6-digit code"
                        className={`${inputClass} font-mono tracking-widest`}
                      />
                    </div>
                    <button
                      type="submit"
                      disabled={isSubmitting}
                      className="w-full rounded-xl px-4 py-2.5 text-sm font-semibold vc-btn-primary disabled:opacity-60"
                    >
                      {isSubmitting ? 'Verifying...' : 'Verify & Continue'}
                    </button>
                    <div className="flex items-center justify-between text-xs text-[#A6A0B5]">
                      <button
                        type="button"
                        onClick={() => {
                          setMobileStep('phone');
                          setOtpInput('');
                        }}
                        className="hover:text-[#F8F7FC]"
                      >
                        Change mobile
                      </button>
                      <button
                        type="button"
                        disabled={otpCooldown > 0 || isSubmitting}
                        onClick={(e) => void handleSendMobileOtp(e as unknown as FormEvent)}
                        className="font-semibold text-[#FF278B] disabled:text-[#A6A0B5]/50"
                      >
                        {otpCooldown > 0 ? `Resend in ${otpCooldown}s` : 'Resend OTP'}
                      </button>
                    </div>
                  </form>
                )}

                {mobileStep === 'complete_reg' && (
                  <form onSubmit={handleCompleteMobileRegistration} className="space-y-3.5">
                    <div className="flex items-center gap-2 text-xs font-bold text-[#35D9E8]">
                      <MailCheck className="h-4 w-4" />
                      Finish New Account Registration
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
                        Full Name
                      </label>
                      <input
                        required
                        minLength={2}
                        value={regName}
                        onChange={(e) => setRegName(e.target.value)}
                        placeholder="Aarav Mehta"
                        className={inputClass}
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
                        Email Address (verified separately)
                      </label>
                      <div className="flex flex-col gap-2 sm:flex-row">
                        <input
                          type="email"
                          required
                          value={regEmail}
                          onChange={(e) => setRegEmail(e.target.value)}
                          placeholder="owner@example.com"
                          className={`flex-1 ${inputClass}`}
                        />
                        <button
                          type="button"
                          disabled={isSubmitting || !regEmail || !regName}
                          onClick={() => void handleSendRegEmailCode()}
                          className="min-h-[44px] rounded-xl border border-[#FF278B]/40 bg-[#FF278B]/15 px-3.5 py-2 text-xs font-semibold whitespace-nowrap text-[#FF278B] hover:bg-[#FF278B]/25 disabled:opacity-50"
                        >
                          {emailCodeSent ? 'Resend' : 'Send Code'}
                        </button>
                      </div>
                    </div>
                    {emailCodeSent && (
                      <>
                        <div>
                          <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
                            Email Verification Code
                          </label>
                          <input
                            inputMode="numeric"
                            pattern="[0-9]*"
                            autoComplete="one-time-code"
                            required
                            value={emailCode}
                            onChange={(e) => setEmailCode(e.target.value)}
                            placeholder="6-digit email code"
                            className={`${inputClass} font-mono`}
                          />
                        </div>
                        <button
                          type="submit"
                          disabled={isSubmitting}
                          className="w-full rounded-xl px-4 py-2.5 text-sm font-semibold vc-btn-primary"
                        >
                          {isSubmitting ? 'Creating Garage...' : 'Verify Email & Create Garage'}
                        </button>
                      </>
                    )}
                  </form>
                )}
              </div>
            )}

            {channel === 'passkey' && (
              <form onSubmit={handlePasskeySignIn} className="space-y-4">
                <p className="text-xs text-[#A6A0B5]">
                  Sign in passwordlessly using Face ID, Touch ID, Windows Hello, or a FIDO2 security key.
                </p>
                <div>
                  <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
                    Email Address <span className="font-normal text-[#A6A0B5]/60">(optional hint)</span>
                  </label>
                  <input
                    type="email"
                    value={passkeyEmailHint}
                    onChange={(e) => setPasskeyEmailHint(e.target.value)}
                    placeholder="owner@example.com"
                    className={inputClass}
                  />
                </div>
                <button
                  type="submit"
                  disabled={isSubmitting}
                  className="inline-flex w-full items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold vc-btn-primary disabled:opacity-60"
                >
                  <Fingerprint className="h-4 w-4" />
                  {isSubmitting ? 'Waiting for Device...' : 'Sign In with Passkey'}
                </button>
                <p className="text-[11px] text-[#A6A0B5]">
                  First enroll a passkey inside <strong className="text-[#F8F7FC]">Settings</strong>{' '}
                  after signing in.
                </p>
              </form>
            )}

            {channel === 'recovery' && (
              <div className="space-y-4">
                <h2 className="text-sm font-bold text-[#F8F7FC]">Account Recovery / Forgot Password</h2>
                {recoveryStep === 'email' ? (
                  <form onSubmit={handleInitiateRecovery} className="space-y-3.5">
                    <p className="text-xs text-[#A6A0B5]">
                      Forgot your password or lost your mobile device/passkey? Verify your registered email to restore access.
                    </p>
                    <input
                      type="email"
                      required
                      value={recoveryEmail}
                      onChange={(e) => setRecoveryEmail(e.target.value)}
                      placeholder="Registered email address"
                      className={inputClass}
                    />
                    <button
                      type="submit"
                      disabled={isSubmitting}
                      className="w-full rounded-xl px-4 py-2.5 text-sm font-semibold vc-btn-primary"
                    >
                      {isSubmitting ? 'Sending...' : 'Send Recovery Code'}
                    </button>
                  </form>
                ) : (
                  <form onSubmit={handleConfirmRecovery} className="space-y-3.5">
                    <input
                      inputMode="numeric"
                      pattern="[0-9]*"
                      autoComplete="one-time-code"
                      required
                      value={recoveryCode}
                      onChange={(e) => setRecoveryCode(e.target.value)}
                      placeholder="6-digit recovery code"
                      className={`${inputClass} font-mono`}
                    />
                    <input
                      type="password"
                      minLength={8}
                      value={recoveryPassword}
                      onChange={(e) => setRecoveryPassword(e.target.value)}
                      placeholder="Optional new password (min 8 chars)"
                      className={inputClass}
                    />
                    <button
                      type="submit"
                      disabled={isSubmitting}
                      className="w-full rounded-xl px-4 py-2.5 text-sm font-semibold vc-btn-primary"
                    >
                      {isSubmitting ? 'Restoring...' : 'Verify & Restore Access'}
                    </button>
                  </form>
                )}
              </div>
            )}

            <div className="mt-5 border-t border-white/10 pt-4 text-center">
              <button
                type="button"
                onClick={() => {
                  setChannel(channel === 'recovery' ? 'email' : 'recovery');
                  setRecoveryStep('email');
                  clearFeedback();
                }}
                className="text-xs font-medium text-[#A6A0B5] transition hover:text-[#FF278B]"
              >
                {channel === 'recovery'
                  ? 'Back to Sign In'
                  : 'Forgot password or lost mobile/passkey? Recover Account'}
              </button>
            </div>
          </div>
        </div>

        <div className="mt-5 flex items-center gap-1.5 text-xs text-[#A6A0B5]/90 drop-shadow">
          <ShieldCheck className="h-4 w-4 text-[#FF278B]" />
          <span>Secured by Argon2id, rotating HttpOnly tokens &amp; FIDO2 WebAuthn</span>
        </div>
        <div className="mt-3 w-full empty:hidden">
          <BackendConnectionBar compact />
        </div>
      </div>
    </div>
  );
}
