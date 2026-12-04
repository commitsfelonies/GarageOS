import { apiRequest } from './client';
import type {
  AccountInvitation,
  AccountMember,
  AccountRole,
  AccountSummary,
  AccountType,
  AssistantConsultation,
  AuditEntry,
  AuthResponse,
  BodyStyle,
  CatalogueModel,
  ComponentHealthRecord,
  ComponentInspection,
  CreateInspectionPayload,
  CreateReminderPayload,
  CreateTripPayload,
  CreateVehiclePayload,
  DashboardAnalytics,
  DecodedDtc,
  DocumentType,
  DownloadUrlResponse,
  EmailCodeResponse,
  EmergencyInfo,
  ExpenseCategory,
  ExpenseEntry,
  FastagImportPayload,
  FastagImportResponse,
  FuelLog,
  FuelTrendsResponse,
  InsurancePolicy,
  InsuranceProvider,
  InviteActionResult,
  MaintenanceRecord,
  MaintenanceReminder,
  Missing3dModelRequest,
  MobileVerifyResponse,
  ObdSnapshot,
  OdometerLog,
  OtpSendResponse,
  ParsedRtoPrefix,
  PasskeyAuthenticationOptions,
  PasskeyRegistrationOptions,
  PasskeySummary,
  PucCertificate,
  RecordObdPayload,
  RecordValuationPayload,
  ReminderAction,
  UpdateVehiclePayload,
  UploadUrlResponse,
  UpsertComponentHealthPayload,
  UpsertEmergencyInfoPayload,
  UpsertExpensePayload,
  UpsertFuelLogPayload,
  UpsertInsurancePayload,
  UpsertMaintenancePayload,
  UpsertPucPayload,
  UserProfile,
  ValuationSummary,
  Vehicle,
  VehicleAssignment,
  VehicleDocument,
  VehicleHealthScore,
  VehicleShare,
  VehicleShareAccessLevel,
  VehicleStatus,
  VehicleTco,
  VehicleTrip,
} from './types';

export const authApi = {
  register: (payload: { email: string; password: string; fullName: string; phone?: string }) =>
    apiRequest<AuthResponse>(
      '/api/v1/auth/register',
      { method: 'POST', body: JSON.stringify(payload) },
      false,
    ),
  login: (payload: { email: string; password: string }) =>
    apiRequest<AuthResponse>(
      '/api/v1/auth/login',
      { method: 'POST', body: JSON.stringify(payload) },
      false,
    ),
  refresh: () =>
    apiRequest<AuthResponse>('/api/v1/auth/refresh', { method: 'POST' }, false),
  logout: () =>
    apiRequest<void>('/api/v1/auth/logout', { method: 'POST' }, false),
  me: () => apiRequest<UserProfile>('/api/v1/auth/me'),
  deleteMe: (password: string) =>
    apiRequest<void>('/api/v1/auth/me', {
      method: 'DELETE',
      body: JSON.stringify({ password }),
    }),
  sendMobileOtp: (phone: string) =>
    apiRequest<OtpSendResponse>(
      '/api/v1/auth/mobile/otp/send',
      { method: 'POST', body: JSON.stringify({ phone }) },
      false,
    ),
  verifyMobileOtp: (phone: string, otp: string) =>
    apiRequest<MobileVerifyResponse>(
      '/api/v1/auth/mobile/otp/verify',
      { method: 'POST', body: JSON.stringify({ phone, otp }) },
      false,
    ),
  sendRegistrationEmailCode: (payload: { registrationToken: string; fullName: string; email: string }) =>
    apiRequest<EmailCodeResponse>(
      '/api/v1/auth/mobile/register/email-code',
      { method: 'POST', body: JSON.stringify(payload) },
      false,
    ),
  completeMobileRegistration: (payload: {
    registrationToken: string;
    fullName: string;
    email: string;
    emailCode: string;
  }) =>
    apiRequest<AuthResponse>(
      '/api/v1/auth/mobile/register/complete',
      { method: 'POST', body: JSON.stringify(payload) },
      false,
    ),
  sendLinkMobileOtp: (phone: string) =>
    apiRequest<OtpSendResponse>('/api/v1/auth/mobile/link/send', {
      method: 'POST',
      body: JSON.stringify({ phone }),
    }),
  confirmLinkMobileOtp: (phone: string, otp: string) =>
    apiRequest<UserProfile>('/api/v1/auth/mobile/link/confirm', {
      method: 'POST',
      body: JSON.stringify({ phone, otp }),
    }),
  initiateRecovery: (email: string) =>
    apiRequest<EmailCodeResponse>(
      '/api/v1/auth/recovery/initiate',
      { method: 'POST', body: JSON.stringify({ email }) },
      false,
    ),
  confirmRecovery: (payload: { email: string; recoveryCode: string; newPassword?: string }) =>
    apiRequest<AuthResponse>(
      '/api/v1/auth/recovery/confirm',
      { method: 'POST', body: JSON.stringify(payload) },
      false,
    ),
  listPasskeys: () => apiRequest<PasskeySummary[]>('/api/v1/auth/passkeys'),
  beginPasskeyRegistration: () =>
    apiRequest<PasskeyRegistrationOptions>('/api/v1/auth/passkeys/register/options', {
      method: 'POST',
    }),
  finishPasskeyRegistration: (payload: { label?: string; credentialJson: string }) =>
    apiRequest<PasskeySummary>('/api/v1/auth/passkeys/register/finish', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  deletePasskey: (passkeyId: string) =>
    apiRequest<void>(`/api/v1/auth/passkeys/${passkeyId}`, {
      method: 'DELETE',
    }),
  beginPasskeyLogin: (email?: string) =>
    apiRequest<PasskeyAuthenticationOptions>(
      '/api/v1/auth/passkeys/login/options',
      { method: 'POST', body: JSON.stringify(email ? { email } : {}) },
      false,
    ),
  finishPasskeyLogin: (credentialJson: string) =>
    apiRequest<AuthResponse>(
      '/api/v1/auth/passkeys/login/finish',
      { method: 'POST', body: JSON.stringify({ credentialJson }) },
      false,
    ),
};

export const accountsApi = {
  list: () => apiRequest<AccountSummary[]>('/api/v1/accounts'),
  create: (payload: {
    name: string;
    accountType: AccountType;
    currencyCode?: string;
    distanceUnit?: string;
    volumeUnit?: string;
  }) =>
    apiRequest<AccountSummary>('/api/v1/accounts', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  listMembers: (accountId: string) =>
    apiRequest<AccountMember[]>(`/api/v1/accounts/${accountId}/members`),
  upsertMember: (accountId: string, payload: { email: string; role: AccountRole }) =>
    apiRequest<AccountMember>(`/api/v1/accounts/${accountId}/members`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  removeMember: (accountId: string, memberUserId: string) =>
    apiRequest<void>(`/api/v1/accounts/${accountId}/members/${memberUserId}`, {
      method: 'DELETE',
    }),
  listInvitations: (accountId: string) =>
    apiRequest<AccountInvitation[]>(`/api/v1/accounts/${accountId}/invitations`),
  inviteMember: (accountId: string, payload: { email: string; role: AccountRole }) =>
    apiRequest<InviteActionResult>(`/api/v1/accounts/${accountId}/invitations`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  revokeInvitation: (accountId: string, invitationId: string) =>
    apiRequest<void>(`/api/v1/accounts/${accountId}/invitations/${invitationId}`, {
      method: 'DELETE',
    }),
  listMyPendingInvitations: () =>
    apiRequest<AccountInvitation[]>('/api/v1/accounts/invitations/pending'),
  acceptInvitation: (token: string) =>
    apiRequest<AccountSummary>(`/api/v1/accounts/invitations/${encodeURIComponent(token)}/accept`, {
      method: 'POST',
    }),
  listActivity: (accountId: string) =>
    apiRequest<AuditEntry[]>(`/api/v1/accounts/${accountId}/activity`),
};

export const vehiclesApi = {
  list: (params?: { accountId?: string; status?: VehicleStatus }) => {
    const search = new URLSearchParams();
    if (params?.accountId) search.set('accountId', params.accountId);
    if (params?.status) search.set('status', params.status);
    const qs = search.toString();
    return apiRequest<Vehicle[]>(`/api/v1/vehicles${qs ? `?${qs}` : ''}`);
  },
  get: (vehicleId: string) => apiRequest<Vehicle>(`/api/v1/vehicles/${vehicleId}`),
  create: (payload: CreateVehiclePayload) =>
    apiRequest<Vehicle>('/api/v1/vehicles', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  update: (vehicleId: string, payload: UpdateVehiclePayload) =>
    apiRequest<Vehicle>(`/api/v1/vehicles/${vehicleId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  archive: (vehicleId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}`, { method: 'DELETE' }),
  listOdometerLogs: (vehicleId: string) =>
    apiRequest<OdometerLog[]>(`/api/v1/vehicles/${vehicleId}/odometer-logs`),
  recordOdometer: (vehicleId: string, readingValue: number) =>
    apiRequest<OdometerLog>(`/api/v1/vehicles/${vehicleId}/odometer-logs`, {
      method: 'POST',
      body: JSON.stringify({ readingValue }),
    }),
  correctOdometer: (vehicleId: string, correctedReading: number, reason: string) =>
    apiRequest<OdometerLog>(`/api/v1/vehicles/${vehicleId}/odometer-corrections`, {
      method: 'POST',
      body: JSON.stringify({ correctedReading, reason }),
    }),
  getEmergencyInfo: (vehicleId: string) =>
    apiRequest<EmergencyInfo>(`/api/v1/vehicles/${vehicleId}/emergency-info`),
  upsertEmergencyInfo: (vehicleId: string, payload: UpsertEmergencyInfoPayload) =>
    apiRequest<EmergencyInfo>(`/api/v1/vehicles/${vehicleId}/emergency-info`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  listShares: (vehicleId: string) =>
    apiRequest<VehicleShare[]>(`/api/v1/vehicles/${vehicleId}/shares`),
  upsertShare: (vehicleId: string, payload: { userId: string; accessLevel: VehicleShareAccessLevel }) =>
    apiRequest<VehicleShare>(`/api/v1/vehicles/${vehicleId}/shares`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  removeShare: (vehicleId: string, targetUserId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/shares/${targetUserId}`, {
      method: 'DELETE',
    }),
  getValuations: (vehicleId: string) =>
    apiRequest<ValuationSummary>(`/api/v1/vehicles/${vehicleId}/valuations`),
  recordValuation: (vehicleId: string, payload: RecordValuationPayload) =>
    apiRequest<ValuationSummary['latestRecordedValuation']>(`/api/v1/vehicles/${vehicleId}/valuations`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  listAssignments: (vehicleId: string) =>
    apiRequest<VehicleAssignment[]>(`/api/v1/vehicles/${vehicleId}/assignments`),
  assign: (
    vehicleId: string,
    payload: { assignedUserId: string; assignedFrom?: string; notes?: string },
  ) =>
    apiRequest<VehicleAssignment>(`/api/v1/vehicles/${vehicleId}/assignments`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  unassign: (vehicleId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/assignments`, {
      method: 'DELETE',
    }),
};

export const documentsApi = {
  list: (vehicleId: string, docType?: DocumentType) => {
    const qs = docType ? `?docType=${docType}` : '';
    return apiRequest<VehicleDocument[]>(`/api/v1/vehicles/${vehicleId}/documents${qs}`);
  },
  requestUploadUrl: (
    vehicleId: string,
    payload: {
      docType: DocumentType;
      originalFilename: string;
      mimeType: string;
      sizeBytes: number;
      expiryDate?: string;
      notes?: string;
    },
  ) =>
    apiRequest<UploadUrlResponse>(`/api/v1/vehicles/${vehicleId}/documents/upload-url`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  confirmUpload: (vehicleId: string, documentId: string, setAsPrimary = false) =>
    apiRequest<VehicleDocument>(`/api/v1/vehicles/${vehicleId}/documents/${documentId}/confirm`, {
      method: 'POST',
      body: JSON.stringify({ setAsPrimary }),
    }),
  updateMetadata: (
    vehicleId: string,
    documentId: string,
    payload: { expiryDate?: string | null; notes?: string | null },
  ) =>
    apiRequest<VehicleDocument>(`/api/v1/vehicles/${vehicleId}/documents/${documentId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  getDownloadUrl: (vehicleId: string, documentId: string) =>
    apiRequest<DownloadUrlResponse>(
      `/api/v1/vehicles/${vehicleId}/documents/${documentId}/download-url`,
    ),
  delete: (vehicleId: string, documentId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/documents/${documentId}`, {
      method: 'DELETE',
    }),
};

export const fuelApi = {
  list: (vehicleId: string) =>
    apiRequest<FuelLog[]>(`/api/v1/vehicles/${vehicleId}/fuel-logs`),
  trends: (vehicleId: string) =>
    apiRequest<FuelTrendsResponse>(`/api/v1/vehicles/${vehicleId}/fuel-logs/trends`),
  create: (vehicleId: string, payload: UpsertFuelLogPayload) =>
    apiRequest<FuelLog>(`/api/v1/vehicles/${vehicleId}/fuel-logs`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  update: (vehicleId: string, logId: string, payload: UpsertFuelLogPayload) =>
    apiRequest<FuelLog>(`/api/v1/vehicles/${vehicleId}/fuel-logs/${logId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  delete: (vehicleId: string, logId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/fuel-logs/${logId}`, {
      method: 'DELETE',
    }),
};

export const maintenanceApi = {
  listRecords: (vehicleId: string) =>
    apiRequest<MaintenanceRecord[]>(`/api/v1/vehicles/${vehicleId}/maintenance-records`),
  createRecord: (vehicleId: string, payload: UpsertMaintenancePayload) =>
    apiRequest<MaintenanceRecord>(`/api/v1/vehicles/${vehicleId}/maintenance-records`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateRecord: (vehicleId: string, recordId: string, payload: UpsertMaintenancePayload) =>
    apiRequest<MaintenanceRecord>(
      `/api/v1/vehicles/${vehicleId}/maintenance-records/${recordId}`,
      {
        method: 'PATCH',
        body: JSON.stringify(payload),
      },
    ),
  deleteRecord: (vehicleId: string, recordId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/maintenance-records/${recordId}`, {
      method: 'DELETE',
    }),
  listComponents: (vehicleId: string) =>
    apiRequest<ComponentHealthRecord[]>(`/api/v1/vehicles/${vehicleId}/component-health`),
  createComponent: (vehicleId: string, payload: UpsertComponentHealthPayload) =>
    apiRequest<ComponentHealthRecord>(`/api/v1/vehicles/${vehicleId}/component-health`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateComponent: (
    vehicleId: string,
    componentId: string,
    payload: UpsertComponentHealthPayload,
  ) =>
    apiRequest<ComponentHealthRecord>(
      `/api/v1/vehicles/${vehicleId}/component-health/${componentId}`,
      {
        method: 'PATCH',
        body: JSON.stringify(payload),
      },
    ),
  deleteComponent: (vehicleId: string, componentId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/component-health/${componentId}`, {
      method: 'DELETE',
    }),
  listInspections: (vehicleId: string, componentId: string) =>
    apiRequest<ComponentInspection[]>(
      `/api/v1/vehicles/${vehicleId}/component-health/${componentId}/inspections`,
    ),
  createInspection: (
    vehicleId: string,
    componentId: string,
    payload: CreateInspectionPayload,
  ) =>
    apiRequest<ComponentInspection>(
      `/api/v1/vehicles/${vehicleId}/component-health/${componentId}/inspections`,
      {
        method: 'POST',
        body: JSON.stringify(payload),
      },
    ),
};

export const complianceApi = {
  listInsurers: (query?: string) => {
    const qs = query && query.trim() ? `?q=${encodeURIComponent(query.trim())}` : '';
    return apiRequest<InsuranceProvider[]>(`/api/v1/compliance/insurers${qs}`);
  },
  listInsurance: (vehicleId: string) =>
    apiRequest<InsurancePolicy[]>(`/api/v1/vehicles/${vehicleId}/insurance-policies`),
  createInsurance: (vehicleId: string, payload: UpsertInsurancePayload) =>
    apiRequest<InsurancePolicy>(`/api/v1/vehicles/${vehicleId}/insurance-policies`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateInsurance: (vehicleId: string, policyId: string, payload: UpsertInsurancePayload) =>
    apiRequest<InsurancePolicy>(`/api/v1/vehicles/${vehicleId}/insurance-policies/${policyId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  deleteInsurance: (vehicleId: string, policyId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/insurance-policies/${policyId}`, {
      method: 'DELETE',
    }),
  listPuc: (vehicleId: string) =>
    apiRequest<PucCertificate[]>(`/api/v1/vehicles/${vehicleId}/puc-certificates`),
  createPuc: (vehicleId: string, payload: UpsertPucPayload) =>
    apiRequest<PucCertificate>(`/api/v1/vehicles/${vehicleId}/puc-certificates`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updatePuc: (vehicleId: string, pucId: string, payload: UpsertPucPayload) =>
    apiRequest<PucCertificate>(`/api/v1/vehicles/${vehicleId}/puc-certificates/${pucId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  deletePuc: (vehicleId: string, pucId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/puc-certificates/${pucId}`, {
      method: 'DELETE',
    }),
};

export const remindersApi = {
  listForVehicle: (vehicleId: string) =>
    apiRequest<MaintenanceReminder[]>(`/api/v1/vehicles/${vehicleId}/reminders`),
  listUpcomingForAccount: (accountId: string) =>
    apiRequest<MaintenanceReminder[]>(`/api/v1/accounts/${accountId}/reminders/upcoming`),
  create: (vehicleId: string, payload: CreateReminderPayload) =>
    apiRequest<MaintenanceReminder>(`/api/v1/vehicles/${vehicleId}/reminders`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateStatus: (
    reminderId: string,
    payload: { action: ReminderAction; snoozeDays?: number; snoozeDistance?: number },
  ) =>
    apiRequest<MaintenanceReminder>(`/api/v1/reminders/${reminderId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
};

export const expensesApi = {
  listForVehicle: (vehicleId: string, category?: ExpenseCategory) => {
    const qs = category ? `?category=${category}` : '';
    return apiRequest<ExpenseEntry[]>(`/api/v1/vehicles/${vehicleId}/expenses${qs}`);
  },
  createManual: (vehicleId: string, payload: UpsertExpensePayload) =>
    apiRequest<ExpenseEntry>(`/api/v1/vehicles/${vehicleId}/expenses`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateManual: (vehicleId: string, expenseId: string, payload: UpsertExpensePayload) =>
    apiRequest<ExpenseEntry>(`/api/v1/vehicles/${vehicleId}/expenses/${expenseId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  deleteManual: (vehicleId: string, expenseId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/expenses/${expenseId}`, {
      method: 'DELETE',
    }),
  importFastagCsv: (vehicleId: string, payload: FastagImportPayload) =>
    apiRequest<FastagImportResponse>(`/api/v1/vehicles/${vehicleId}/expenses/import-fastag`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
};

export const tripsApi = {
  list: (vehicleId: string) =>
    apiRequest<VehicleTrip[]>(`/api/v1/vehicles/${vehicleId}/trips`),
  create: (vehicleId: string, payload: CreateTripPayload) =>
    apiRequest<VehicleTrip>(`/api/v1/vehicles/${vehicleId}/trips`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  delete: (vehicleId: string, tripId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/trips/${tripId}`, {
      method: 'DELETE',
    }),
};

export const analyticsApi = {
  getDashboard: (accountId: string, period: 'monthly' | 'annual' = 'monthly') =>
    apiRequest<DashboardAnalytics>(
      `/api/v1/analytics/dashboard?accountId=${accountId}&period=${period}`,
    ),
  getVehicleTco: (vehicleId: string) =>
    apiRequest<VehicleTco>(`/api/v1/analytics/vehicles/${vehicleId}/tco`),
  getVehicleHealthScore: (vehicleId: string) =>
    apiRequest<VehicleHealthScore>(`/api/v1/analytics/vehicles/${vehicleId}/health-score`),
};

export const obdApi = {
  listSnapshots: (vehicleId: string) =>
    apiRequest<ObdSnapshot[]>(`/api/v1/vehicles/${vehicleId}/obd-telemetry`),
  recordSnapshot: (vehicleId: string, payload: RecordObdPayload) =>
    apiRequest<ObdSnapshot>(`/api/v1/vehicles/${vehicleId}/obd-telemetry`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  deleteSnapshot: (vehicleId: string, snapshotId: string) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/obd-telemetry/${snapshotId}`, {
      method: 'DELETE',
    }),
  decodeDtc: (code: string) =>
    apiRequest<DecodedDtc>(`/api/v1/obd/dtc-lookup?code=${encodeURIComponent(code)}`),
};

export const assistantApi = {
  listHistory: (vehicleId: string) =>
    apiRequest<AssistantConsultation[]>(`/api/v1/vehicles/${vehicleId}/assistant/history`),
  consult: (vehicleId: string, symptomQuery: string) =>
    apiRequest<AssistantConsultation>(`/api/v1/vehicles/${vehicleId}/assistant/consult`, {
      method: 'POST',
      body: JSON.stringify({ symptomQuery }),
    }),
};

export const catalogueApi = {
  searchModels: (params?: { query?: string; manufacturer?: string; bodyStyle?: BodyStyle }) => {
    const qs = new URLSearchParams();
    if (params?.query) qs.set('query', params.query);
    if (params?.manufacturer) qs.set('manufacturer', params.manufacturer);
    if (params?.bodyStyle) qs.set('bodyStyle', params.bodyStyle);
    const suffix = qs.toString() ? `?${qs.toString()}` : '';
    return apiRequest<CatalogueModel[]>(`/api/v1/catalogue/models${suffix}`);
  },
  listManufacturers: () => apiRequest<string[]>('/api/v1/catalogue/manufacturers'),
  parseRtoPrefix: (registration: string) =>
    apiRequest<ParsedRtoPrefix>(
      `/api/v1/catalogue/rto-prefix?registration=${encodeURIComponent(registration)}`,
      undefined,
      false,
    ),
  reportMissingModel: (payload: {
    manufacturer: string;
    model: string;
    generation?: string;
    bodyStyle?: BodyStyle;
  }) =>
    apiRequest<Missing3dModelRequest>('/api/v1/catalogue/missing-models', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
};
