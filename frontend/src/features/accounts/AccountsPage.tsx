import { useState, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Activity,
  Check,
  Download,
  Fingerprint,
  MailPlus,
  ShieldAlert,
  Smartphone,
  Trash2,
  Users,
} from 'lucide-react';
import { ApiClientError, downloadAuthorizedBlob } from '../../api/client';
import { accountsApi, authApi } from '../../api/endpoints';
import type { AccountRole, AccountType } from '../../api/types';
import { useAuth } from '../auth/authContextValue';
import { isWebAuthnSupported, startPasskeyCreation } from '../auth/webauthnClient';

const ROLES: AccountRole[] = ['CO_OWNER', 'DRIVER', 'VIEWER', 'FLEET_ADMIN'];

export function AccountsPage() {
  const { user, activeAccount, activeAccountId, setActiveAccountId, refreshProfile, logout } = useAuth();
  const queryClient = useQueryClient();

  const [newAccountName, setNewAccountName] = useState('');
  const [newAccountType, setNewAccountType] = useState<AccountType>('FAMILY');
  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState<AccountRole>('CO_OWNER');
  const [inviteFeedback, setInviteFeedback] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [exportingZip, setExportingZip] = useState(false);
  const [deletePassword, setDeletePassword] = useState('');
  const [deleteError, setDeleteError] = useState<string | null>(null);
  const [deletingProfile, setDeletingProfile] = useState(false);

  const [passkeyLabel, setPasskeyLabel] = useState('');
  const [passkeyStatus, setPasskeyStatus] = useState<string | null>(null);
  const [registeringPasskey, setRegisteringPasskey] = useState(false);
  const [linkPhone, setLinkPhone] = useState('');
  const [linkOtp, setLinkOtp] = useState('');
  const [linkOtpSent, setLinkOtpSent] = useState(false);
  const [linkStatus, setLinkStatus] = useState<string | null>(null);

  const canAdmin =
    activeAccount?.role === 'OWNER' ||
    activeAccount?.role === 'CO_OWNER' ||
    activeAccount?.role === 'FLEET_ADMIN';

  const { data: members = [] } = useQuery({
    queryKey: ['account-members', activeAccountId],
    queryFn: () => accountsApi.listMembers(activeAccountId!),
    enabled: Boolean(activeAccountId && canAdmin),
  });

  const { data: outgoingInvites = [] } = useQuery({
    queryKey: ['account-invitations', activeAccountId],
    queryFn: () => accountsApi.listInvitations(activeAccountId!),
    enabled: Boolean(activeAccountId && canAdmin),
  });

  const { data: myPendingInvites = [] } = useQuery({
    queryKey: ['my-pending-invitations'],
    queryFn: () => accountsApi.listMyPendingInvitations(),
  });

  const { data: activityLogs = [] } = useQuery({
    queryKey: ['account-activity', activeAccountId],
    queryFn: () => accountsApi.listActivity(activeAccountId!),
    enabled: Boolean(activeAccountId),
  });

  const { data: passkeys = [] } = useQuery({
    queryKey: ['my-passkeys'],
    queryFn: () => authApi.listPasskeys(),
  });

  const handleCreateAccount = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    try {
      const created = await accountsApi.create({
        name: newAccountName.trim(),
        accountType: newAccountType,
      });
      setNewAccountName('');
      await refreshProfile();
      setActiveAccountId(created.id);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Could not create account');
    }
  };

  const handleInviteMember = async (e: FormEvent) => {
    e.preventDefault();
    if (!activeAccountId) return;
    setError(null);
    setInviteFeedback(null);
    try {
      const res = await accountsApi.inviteMember(activeAccountId, {
        email: inviteEmail.trim(),
        role: inviteRole,
      });
      setInviteEmail('');
      if (res.outcome === 'ADDED_DIRECTLY') {
        setInviteFeedback(`Added registered user ${res.member?.email ?? ''} directly.`);
      } else {
        setInviteFeedback(
          `Invitation created for ${res.invitation?.email ?? ''}. They can accept it after signing in with that email.`,
        );
      }
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['account-members', activeAccountId] }),
        queryClient.invalidateQueries({ queryKey: ['account-invitations', activeAccountId] }),
        queryClient.invalidateQueries({ queryKey: ['account-activity', activeAccountId] }),
      ]);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Could not invite member');
    }
  };

  const handleRemoveMember = async (memberUserId: string) => {
    if (!activeAccountId) return;
    await accountsApi.removeMember(activeAccountId, memberUserId);
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['account-members', activeAccountId] }),
      queryClient.invalidateQueries({ queryKey: ['account-activity', activeAccountId] }),
    ]);
  };

  const handleRevokeInvite = async (invitationId: string) => {
    if (!activeAccountId) return;
    await accountsApi.revokeInvitation(activeAccountId, invitationId);
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['account-invitations', activeAccountId] }),
      queryClient.invalidateQueries({ queryKey: ['account-activity', activeAccountId] }),
    ]);
  };

  const handleAcceptInvite = async (token: string) => {
    setError(null);
    try {
      const joined = await accountsApi.acceptInvitation(token);
      await refreshProfile();
      setActiveAccountId(joined.id);
      await queryClient.invalidateQueries({ queryKey: ['my-pending-invitations'] });
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to accept invitation');
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-semibold text-[#F8F7FC]">Accounts, Invitations &amp; Activity</h2>
        <p className="text-sm text-[#A6A0B5]">
          Manage your personal, family, or organisation vehicle accounts, email invitations, and recent activity.
        </p>
      </div>

      {myPendingInvites.length > 0 && (
        <section className="space-y-2 rounded-2xl border border-[#762BFF]/35 bg-[#FF278B]/15 p-4">
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-[#FF278B]">
            <MailPlus className="h-4 w-4" />
            <span>Pending Account Invitations for {user?.email}</span>
          </div>
          <div className="space-y-2">
            {myPendingInvites.map((inv) => (
              <div
                key={inv.id}
                className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[#762BFF]/35 bg-[#09070F]/75 px-3.5 py-2.5 text-xs"
              >
                <div>
                  <span className="font-semibold text-[#F8F7FC]">{inv.accountName}</span>
                  <span className="ml-2 rounded bg-[#171027] px-1.5 py-0.5 text-[10px] text-[#FF278B]">
                    {inv.role}
                  </span>
                </div>
                {inv.token && (
                  <button
                    type="button"
                    onClick={() => void handleAcceptInvite(inv.token!)}
                    className="inline-flex items-center gap-1 rounded-lg bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-3 py-1.5 font-semibold text-white hover:brightness-110"
                  >
                    <Check className="h-3.5 w-3.5" />
                    Accept Invitation
                  </button>
                )}
              </div>
            ))}
          </div>
        </section>
      )}

      {error && (
        <div className="rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/15 px-4 py-2.5 text-xs text-[#FF4D68]">
          {error}
        </div>
      )}

      {inviteFeedback && (
        <div className="rounded-xl border border-[#762BFF]/35 bg-[#FF278B]/15 px-4 py-2.5 text-xs text-[#FF278B]">
          {inviteFeedback}
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="min-w-0 space-y-4 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-4 sm:p-5">
          <h3 className="text-sm font-semibold uppercase tracking-wider text-[#A6A0B5]">
            Your Accounts
          </h3>
          <div className="space-y-2">
            {user?.accounts.map((acct) => (
              <button
                key={acct.id}
                type="button"
                onClick={() => setActiveAccountId(acct.id)}
                className={`flex min-h-[44px] w-full items-center justify-between gap-2 rounded-xl border px-3.5 py-3 text-left transition sm:px-4 ${
                  acct.id === activeAccountId
                    ? 'border-[#FF278B]/60 bg-[#FF278B]/15'
                    : 'border-[#762BFF]/25 bg-[#111426] hover:border-[#762BFF]/40'
                }`}
              >
                <div className="min-w-0 flex-1">
                  <div className="truncate font-medium text-[#F8F7FC]">{acct.name}</div>
                  <div className="truncate text-xs text-[#A6A0B5]">
                    {acct.accountType} · {acct.currencyCode} · {acct.distanceUnit}
                  </div>
                </div>
                <span className="shrink-0 rounded-lg bg-[#171027] px-2.5 py-1 text-xs font-medium text-[#F8F7FC]">
                  {acct.role}
                </span>
              </button>
            ))}
          </div>

          <form onSubmit={handleCreateAccount} className="space-y-3 border-t border-[#762BFF]/25 pt-4">
            <h4 className="text-xs font-medium text-[#A6A0B5]">
              Create Family or Organisation Account
            </h4>
            <div className="flex flex-col gap-2 sm:flex-row">
              <input
                required
                minLength={2}
                value={newAccountName}
                onChange={(e) => setNewAccountName(e.target.value)}
                placeholder="Mehta Family Garage"
                className="flex-1 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
              />
              <select
                value={newAccountType}
                onChange={(e) => setNewAccountType(e.target.value as AccountType)}
                className="rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
              >
                <option value="FAMILY">FAMILY</option>
                <option value="PERSONAL">PERSONAL</option>
                <option value="ORGANISATION">ORGANISATION</option>
              </select>
            </div>
            <button
              type="submit"
              className="rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-4 py-2 text-xs font-semibold text-white hover:brightness-110"
            >
              Create Account
            </button>
          </form>
        </section>

        <section className="min-w-0 space-y-4 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-4 sm:p-5">
          <div className="flex items-center gap-2 text-[#A6A0B5]">
            <Users className="h-4 w-4 shrink-0 text-[#FF278B]" />
            <h3 className="truncate text-sm font-semibold uppercase tracking-wider">
              Members &amp; Invitations ({activeAccount?.name})
            </h3>
          </div>

          {!canAdmin ? (
            <p className="text-sm text-[#A6A0B5]">
              Only Owners, Co-Owners, or Fleet Admins can view and manage account members.
            </p>
          ) : (
            <>
              <ul className="space-y-2">
                {members.map((m) => (
                  <li
                    key={m.userId}
                    className="flex items-center justify-between gap-2 rounded-xl border border-[#762BFF]/25 bg-[#111426] px-3.5 py-2.5 text-sm"
                  >
                    <div className="min-w-0 flex-1">
                      <div className="truncate font-medium text-[#F8F7FC]">{m.fullName}</div>
                      <div className="truncate text-xs text-[#A6A0B5]">{m.email}</div>
                    </div>
                    <div className="flex shrink-0 items-center gap-2 sm:gap-3">
                      <span className="rounded-md bg-[#171027] px-2 py-0.5 text-xs text-[#F8F7FC]">
                        {m.role}
                      </span>
                      {m.role !== 'OWNER' && (
                        <button
                          type="button"
                          onClick={() => void handleRemoveMember(m.userId)}
                          className="text-[#A6A0B5] hover:text-[#FF4D68]"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      )}
                    </div>
                  </li>
                ))}
              </ul>

              {outgoingInvites.length > 0 && (
                <div className="space-y-2 border-t border-[#762BFF]/25 pt-3">
                  <h4 className="text-xs font-medium text-[#A6A0B5]">Pending Email Invitations</h4>
                  {outgoingInvites.map((inv) => (
                    <div
                      key={inv.id}
                      className="flex items-center justify-between rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 px-3 py-2 text-xs"
                    >
                      <div>
                        <span className="text-[#F8F7FC]">{inv.email}</span>
                        <span className="ml-2 rounded bg-[#171027] px-1.5 py-0.5 text-[10px] text-[#FFB547]">
                          {inv.role} · PENDING
                        </span>
                      </div>
                      <button
                        type="button"
                        onClick={() => void handleRevokeInvite(inv.id)}
                        className="text-[#A6A0B5] hover:text-[#FF4D68]"
                        title="Revoke invitation"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  ))}
                </div>
              )}

              <form onSubmit={handleInviteMember} className="space-y-3 border-t border-[#762BFF]/25 pt-4">
                <h4 className="text-xs font-medium text-[#A6A0B5]">
                  Add Existing User or Send Email Invite
                </h4>
                <div className="flex flex-col gap-2 sm:flex-row">
                  <input
                    type="email"
                    required
                    value={inviteEmail}
                    onChange={(e) => setInviteEmail(e.target.value)}
                    placeholder="family@example.com"
                    className="flex-1 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                  <select
                    value={inviteRole}
                    onChange={(e) => setInviteRole(e.target.value as AccountRole)}
                    className="rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  >
                    {ROLES.map((role) => (
                      <option key={role} value={role}>
                        {role}
                      </option>
                    ))}
                  </select>
                </div>
                <button
                  type="submit"
                  className="rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-4 py-2 text-xs font-semibold text-white hover:brightness-110"
                >
                  Invite / Add Member
                </button>
              </form>
            </>
          )}
        </section>
      </div>

      {/* Account Activity Feed */}
      <section className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
        <div className="mb-3 flex items-center gap-2 text-[#A6A0B5]">
          <Activity className="h-4 w-4 text-[#FF278B]" />
          <h3 className="text-sm font-semibold uppercase tracking-wider">
            Recent Account Activity ({activeAccount?.name})
          </h3>
        </div>
        {activityLogs.length === 0 ? (
          <p className="text-xs text-[#A6A0B5]">No activity events recorded yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-[#762BFF]/25 text-[#A6A0B5]">
                <tr>
                  <th className="py-2 pr-3 font-medium">When</th>
                  <th className="py-2 pr-3 font-medium">Actor</th>
                  <th className="py-2 pr-3 font-medium">Action</th>
                  <th className="py-2 pr-3 font-medium">Target</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/10">
                {activityLogs.slice(0, 20).map((entry) => (
                  <tr key={entry.id} className="text-[#A6A0B5]">
                    <td className="py-2 pr-3 whitespace-nowrap text-[#A6A0B5]">
                      {new Date(entry.createdAt).toLocaleString()}
                    </td>
                    <td className="py-2 pr-3 text-[#F8F7FC]">
                      {entry.actorName || entry.actorEmail || 'System'}
                    </td>
                    <td className="py-2 pr-3">
                      <span className="rounded bg-[#171027] px-1.5 py-0.5 font-mono text-[10px] text-[#FF278B]">
                        {entry.action}
                      </span>
                    </td>
                    <td className="py-2 pr-3 text-[#A6A0B5]">{entry.entityType}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="space-y-4 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
        <div className="flex items-center gap-2 text-[#A6A0B5]">
          <Fingerprint className="h-4 w-4 text-[#FF278B]" />
          <h3 className="text-sm font-semibold uppercase tracking-wider">
            Passkeys &amp; Verified Mobile Security
          </h3>
        </div>

        <div className="grid gap-4 lg:grid-cols-2">
          <div className="space-y-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-4">
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
              <div className="flex items-center gap-2 font-medium text-[#F8F7FC]">
                <Smartphone className="h-4 w-4 text-[#FF278B]" />
                Verified Mobile Login &amp; Recovery
              </div>
              {user?.phoneVerified && user.phoneE164 ? (
                <span className="rounded-full bg-[#FF278B]/15 px-2.5 py-0.5 text-[11px] text-[#FF278B]">
                  Verified · {user.phoneE164}
                </span>
              ) : (
                <span className="rounded-full bg-[#171027] px-2.5 py-0.5 text-[11px] text-[#A6A0B5]">
                  Not verified yet
                </span>
              )}
            </div>

            <form
              onSubmit={async (e) => {
                e.preventDefault();
                setLinkStatus(null);
                try {
                  if (!linkOtpSent) {
                    const sent = await authApi.sendLinkMobileOtp(linkPhone);
                    setLinkOtpSent(true);
                    setLinkStatus(`OTP sent (${sent.maskedPhone}, mode=${sent.providerMode}).`);
                  } else {
                    await authApi.confirmLinkMobileOtp(linkPhone, linkOtp);
                    await refreshProfile();
                    setLinkOtpSent(false);
                    setLinkOtp('');
                    setLinkPhone('');
                    setLinkStatus('Mobile number verified and linked to your GarageOS profile.');
                  }
                } catch (err) {
                  setLinkStatus(err instanceof ApiClientError ? err.message : 'Mobile verification failed');
                }
              }}
              className="flex flex-wrap gap-2"
            >
              <input
                type="tel"
                required
                value={linkPhone}
                onChange={(e) => setLinkPhone(e.target.value)}
                placeholder="+91 98765 43210"
                className="flex-1 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-1.5 text-xs text-[#F8F7FC]"
              />
              {linkOtpSent && (
                <input
                  required
                  value={linkOtp}
                  onChange={(e) => setLinkOtp(e.target.value)}
                  placeholder="6-digit OTP"
                  className="w-32 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-1.5 font-mono text-xs text-[#F8F7FC]"
                />
              )}
              <button
                type="submit"
                className="rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-3.5 py-1.5 text-xs font-semibold text-white hover:brightness-110"
              >
                {linkOtpSent ? 'Confirm OTP' : 'Link / Update Mobile'}
              </button>
            </form>
            {linkStatus && <p className="text-[11px] text-[#FF278B]">{linkStatus}</p>}
          </div>

          <div className="space-y-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-4">
            <div className="text-xs font-medium text-[#F8F7FC]">Registered FIDO2 Passkeys</div>
            {passkeys.length === 0 ? (
              <p className="text-xs text-[#A6A0B5]">
                No passkeys enrolled yet. Add your device biometric passkey for one-tap login.
              </p>
            ) : (
              <ul className="space-y-2">
                {passkeys.map((pk) => (
                  <li
                    key={pk.id}
                    className="flex items-center justify-between rounded-lg border border-[#762BFF]/25 bg-[#111426] px-3 py-2 text-xs"
                  >
                    <div>
                      <div className="font-medium text-[#F8F7FC]">{pk.label}</div>
                      <div className="text-[11px] text-[#A6A0B5]">
                        Added {new Date(pk.createdAt).toLocaleDateString()}
                        {pk.lastUsedAt ? ` · Last used ${new Date(pk.lastUsedAt).toLocaleDateString()}` : ''}
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={async () => {
                        await authApi.deletePasskey(pk.id);
                        await queryClient.invalidateQueries({ queryKey: ['my-passkeys'] });
                      }}
                      className="text-[#A6A0B5] hover:text-[#FF4D68]"
                      title="Revoke passkey"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </li>
                ))}
              </ul>
            )}

            <form
              onSubmit={async (e) => {
                e.preventDefault();
                setPasskeyStatus(null);
                if (!isWebAuthnSupported()) {
                  setPasskeyStatus('WebAuthn passkeys require a supported browser.');
                  return;
                }
                setRegisteringPasskey(true);
                try {
                  const opts = await authApi.beginPasskeyRegistration();
                  const credJson = await startPasskeyCreation(opts);
                  await authApi.finishPasskeyRegistration({
                    label: passkeyLabel.trim() || 'Primary Device Passkey',
                    credentialJson: credJson,
                  });
                  setPasskeyLabel('');
                  await queryClient.invalidateQueries({ queryKey: ['my-passkeys'] });
                  setPasskeyStatus('Passkey enrolled successfully.');
                } catch (err) {
                  setPasskeyStatus(
                    err instanceof ApiClientError
                      ? err.message
                      : err instanceof Error
                        ? err.message
                        : 'Passkey registration cancelled',
                  );
                } finally {
                  setRegisteringPasskey(false);
                }
              }}
              className="flex flex-wrap gap-2"
            >
              <input
                value={passkeyLabel}
                onChange={(e) => setPasskeyLabel(e.target.value)}
                placeholder="Passkey label (e.g. MacBook Touch ID)"
                className="flex-1 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-1.5 text-xs text-[#F8F7FC]"
              />
              <button
                type="submit"
                disabled={registeringPasskey}
                className="rounded-xl border border-[#762BFF]/35 bg-[#FF278B]/15 px-3.5 py-1.5 text-xs font-semibold text-[#FF278B] hover:bg-[#FF278B]/25 disabled:opacity-60"
              >
                {registeringPasskey ? 'Waiting...' : 'Add Passkey'}
              </button>
            </form>
            {passkeyStatus && <p className="text-[11px] text-[#FF278B]">{passkeyStatus}</p>}
          </div>
        </div>
      </section>

      {/* DPDP Data Portability & Account Erasure */}
      <div className="grid gap-6 lg:grid-cols-2">
        <section className="min-w-0 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-4 sm:p-5">
          <div className="mb-2 flex items-center gap-2 text-[#A6A0B5]">
            <Download className="h-4 w-4 text-[#FF278B]" />
            <h3 className="text-sm font-semibold uppercase tracking-wider">
              Data Portability (DPDP / GDPR Export)
            </h3>
          </div>
          <p className="text-xs text-[#A6A0B5]">
            Download a portable ZIP archive containing vehicles, unified expense CSV/JSON, consent grants, and activity logs for{' '}
            <strong className="text-[#F8F7FC]">{activeAccount?.name}</strong>.
          </p>
          <button
            type="button"
            disabled={!activeAccountId || !canAdmin || exportingZip}
            onClick={async () => {
              if (!activeAccountId) return;
              setExportingZip(true);
              try {
                await downloadAuthorizedBlob(
                  `/api/v1/analytics/accounts/${activeAccountId}/export.zip`,
                  'garageos-account-export.zip',
                );
              } finally {
                setExportingZip(false);
              }
            }}
            className="mt-4 inline-flex items-center gap-1.5 rounded-xl border border-[#762BFF]/35 bg-[#FF278B]/15 px-4 py-2 text-xs font-semibold text-[#FF278B] hover:bg-[#FF278B]/25 disabled:opacity-50"
          >
            <Download className="h-3.5 w-3.5" />
            {exportingZip ? 'Generating Archive...' : 'Download Full Account Archive (.zip)'}
          </button>
        </section>

        <section className="rounded-2xl border border-[#FF4D68]/40 bg-[#FF4D68]/12 p-5">
          <div className="mb-2 flex items-center gap-2 text-[#FF4D68]">
            <ShieldAlert className="h-4 w-4" />
            <h3 className="text-sm font-semibold uppercase tracking-wider">
              Delete My Profile
            </h3>
          </div>
          <p className="text-xs text-[#A6A0B5]">
            Permanently erases your user login, refresh tokens, and solely-owned accounts. Shared accounts with co-members require ownership transfer first.
          </p>
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              setDeleteError(null);
              setDeletingProfile(true);
              try {
                await authApi.deleteMe(deletePassword);
                await logout();
              } catch (err) {
                setDeleteError(err instanceof ApiClientError ? err.message : 'Could not delete profile');
              } finally {
                setDeletingProfile(false);
              }
            }}
            className="mt-4 flex flex-wrap items-center gap-2"
          >
            <input
              type="password"
              required
              value={deletePassword}
              onChange={(e) => setDeletePassword(e.target.value)}
              placeholder="Confirm current password"
              className="flex-1 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-xs text-[#F8F7FC]"
            />
            <button
              type="submit"
              disabled={deletingProfile}
              className="rounded-xl bg-[#FF4D68] px-4 py-2 text-xs font-semibold text-white hover:bg-[#FF4D68]/150 disabled:opacity-60"
            >
              {deletingProfile ? 'Deleting...' : 'Delete Profile'}
            </button>
          </form>
          {deleteError && <p className="mt-2 text-xs text-[#FF4D68]">{deleteError}</p>}
        </section>
      </div>
    </div>
  );
}
