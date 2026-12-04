export type AccountType = 'PERSONAL' | 'FAMILY' | 'ORGANISATION';
export type AccountRole = 'OWNER' | 'CO_OWNER' | 'FLEET_ADMIN' | 'DRIVER' | 'VIEWER';

export type VehicleType = 'CAR' | 'MOTORCYCLE' | 'SCOOTER' | 'EV' | 'SUV' | 'TRUCK' | 'OTHER';
export type FuelType = 'PETROL' | 'DIESEL' | 'CNG' | 'ELECTRIC' | 'HYBRID' | 'OTHER';
export type TransmissionType = 'MANUAL' | 'AUTOMATIC' | 'AMT' | 'CVT' | 'DCT' | 'EV_SINGLE_SPEED' | 'OTHER';
export type VehicleStatus = 'ACTIVE' | 'SOLD' | 'ARCHIVED';
export type DocumentType =
  | 'VEHICLE_PHOTO'
  | 'SERVICE_INVOICE'
  | 'INSURANCE_POLICY'
  | 'PUC_CERTIFICATE'
  | 'REGISTRATION_RC'
  | 'EXPENSE_RECEIPT'
  | 'WARRANTY_DOCUMENT'
  | 'PURCHASE_INVOICE'
  | 'OTHER';

export type VehicleShareAccessLevel = 'NONE' | 'READ' | 'WRITE' | 'ADMIN';

export interface AccountSummary {
  id: string;
  name: string;
  accountType: AccountType;
  currencyCode: string;
  distanceUnit: string;
  volumeUnit: string;
  role: AccountRole;
}

export interface UserProfile {
  id: string;
  email: string;
  fullName: string;
  phone: string | null;
  phoneE164?: string | null;
  phoneVerified?: boolean;
  emailVerified?: boolean;
  hasPassword?: boolean;
  accounts: AccountSummary[];
}

export interface AuthResponse {
  accessToken: string;
  user: UserProfile;
}

export interface AccountMember {
  userId: string;
  email: string;
  fullName: string;
  role: AccountRole;
  joinedAt: string;
}

export type BodyStyle =
  | 'SUV'
  | 'SEDAN'
  | 'HATCHBACK'
  | 'MPV'
  | 'PICKUP'
  | 'COUPE'
  | 'CONVERTIBLE'
  | 'MOTORCYCLE'
  | 'SCOOTER'
  | 'OTHER';

export type AssetAvailabilityStatus =
  | 'EXACT_MODEL'
  | 'GENERATION_MATCH'
  | 'BODY_STYLE_FALLBACK'
  | 'MISSING';

export interface Vehicle {
  id: string;
  accountId: string;
  vehicleType: VehicleType;
  nickname: string | null;
  manufacturer: string;
  model: string;
  variant: string | null;
  manufacturingYear: number;
  fuelType: FuelType;
  transmission: TransmissionType;
  registrationNumber: string;
  vin: string | null;
  currentOdometer: number;
  purchaseDate: string | null;
  purchasePrice: number | null;
  primaryPhotoDocId: string | null;
  catalogueModelId: string | null;
  generation: string | null;
  bodyStyle: BodyStyle;
  exteriorColor: string | null;
  rtoState: string | null;
  rtoOffice: string | null;
  assetLocation: string | null;
  assetAvailabilityStatus: AssetAvailabilityStatus;
  cataloguePhotoUrl: string | null;
  status: VehicleStatus;
  createdAt: string;
  updatedAt: string;
}

export interface CreateVehiclePayload {
  accountId: string;
  vehicleType: VehicleType;
  nickname?: string;
  manufacturer: string;
  model: string;
  variant?: string;
  manufacturingYear: number;
  fuelType: FuelType;
  transmission: TransmissionType;
  registrationNumber: string;
  vin?: string;
  currentOdometer: number;
  purchaseDate?: string;
  purchasePrice?: number;
  catalogueModelId?: string;
  generation?: string;
  bodyStyle?: BodyStyle;
  exteriorColor?: string;
}

export interface UpdateVehiclePayload {
  vehicleType: VehicleType;
  nickname?: string;
  manufacturer: string;
  model: string;
  variant?: string;
  manufacturingYear: number;
  fuelType: FuelType;
  transmission: TransmissionType;
  registrationNumber: string;
  vin?: string;
  purchaseDate?: string;
  purchasePrice?: number;
  status?: VehicleStatus;
  catalogueModelId?: string;
  generation?: string;
  bodyStyle?: BodyStyle;
  exteriorColor?: string;
}

export interface OdometerLog {
  id: string;
  vehicleId: string;
  readingValue: number;
  sourceType: string;
  sourceRefId: string | null;
  recordedByUserId: string | null;
  recordedAt: string;
  notes: string | null;
  anomalyFlag: boolean;
  anomalyReason: string | null;
}

export interface EmergencyInfo {
  vehicleId: string;
  rsaProvider: string | null;
  rsaPhone: string | null;
  rsaMembershipNumber: string | null;
  insuranceHelpline: string | null;
  towingContactName: string | null;
  towingPhone: string | null;
  emergencyContactName: string | null;
  emergencyContactPhone: string | null;
  medicalNotes: string | null;
  updatedAt: string | null;
}

export interface UpsertEmergencyInfoPayload {
  rsaProvider?: string;
  rsaPhone?: string;
  rsaMembershipNumber?: string;
  insuranceHelpline?: string;
  towingContactName?: string;
  towingPhone?: string;
  emergencyContactName?: string;
  emergencyContactPhone?: string;
  medicalNotes?: string;
}

export interface VehicleShare {
  id: string;
  vehicleId: string;
  userId: string;
  userName: string;
  userEmail: string | null;
  accessLevel: VehicleShareAccessLevel;
  createdAt: string;
}

export interface VehicleDocument {
  id: string;
  vehicleId: string;
  docType: DocumentType;
  originalFilename: string;
  mimeType: string;
  sizeBytes: number;
  verificationStatus: 'USER_ENTERED' | 'VERIFIED_OFFICIAL';
  expiryDate: string | null;
  notes: string | null;
  uploadedAt: string;
}

export interface AccountInvitation {
  id: string;
  accountId: string;
  accountName: string;
  email: string;
  role: AccountRole;
  status: string;
  token: string | null;
  expiresAt: string;
  createdAt: string;
}

export interface InviteActionResult {
  outcome: 'ADDED_DIRECTLY' | 'PENDING_INVITE';
  member: AccountMember | null;
  invitation: AccountInvitation | null;
}

export interface AuditEntry {
  id: string;
  accountId: string;
  actorUserId: string | null;
  actorName: string | null;
  actorEmail: string | null;
  entityType: string;
  entityId: string | null;
  action: string;
  metadataJson: string | null;
  createdAt: string;
}

export interface UploadUrlResponse {
  documentId: string;
  storageKey: string;
  uploadUrl: string;
}

export interface DownloadUrlResponse {
  documentId: string;
  downloadUrl: string;
  expiresInSeconds: number;
}

export interface FuelLog {
  id: string;
  vehicleId: string;
  odometerReading: number;
  quantity: number;
  unitPrice: number;
  totalAmount: number;
  isFullTank: boolean;
  fuelGrade: string | null;
  stationName: string | null;
  calculatedEfficiency: number | null;
  fueledAt: string;
  notes: string | null;
  createdAt: string;
}

export interface UpsertFuelLogPayload {
  odometerReading: number;
  quantity: number;
  unitPrice?: number;
  totalAmount?: number;
  isFullTank: boolean;
  fuelGrade?: string;
  stationName?: string;
  fueledAt?: string;
  notes?: string;
}

export interface FuelTrendPoint {
  fuelLogId: string;
  fueledAt: string;
  odometerReading: number;
  quantity: number;
  unitPrice: number;
  totalAmount: number;
  isFullTank: boolean;
  calculatedEfficiency: number | null;
  stationName: string | null;
}

export interface FuelPeriodStat {
  period: string;
  refuelCount: number;
  totalQuantity: number;
  totalSpend: number;
  averageEfficiency: number | null;
}

export interface FuelAnomaly {
  fuelLogId: string;
  fueledAt: string;
  efficiency: number;
  baselineEfficiency: number;
  message: string;
}

export interface FuelTrendsResponse {
  totalFuelSpend: number;
  totalQuantity: number;
  trackedDistance: number;
  averageEfficiency: number | null;
  latestEfficiency: number | null;
  bestEfficiency: number | null;
  fuelCostPerKm: number | null;
  logCount: number;
  points: FuelTrendPoint[];
  monthlyStats: FuelPeriodStat[];
  yearlyStats: FuelPeriodStat[];
  anomalies: FuelAnomaly[];
}

export type MaintenanceCategory =
  | 'OIL_CHANGE'
  | 'TYRES'
  | 'BRAKES'
  | 'BATTERY'
  | 'GENERAL_SERVICE'
  | 'REPAIR'
  | 'INSPECTION'
  | 'OTHER';

export interface MaintenanceRecord {
  id: string;
  vehicleId: string;
  category: MaintenanceCategory;
  title: string;
  description: string | null;
  serviceDate: string;
  odometerAtService: number | null;
  providerName: string | null;
  providerLocation: string | null;
  totalCost: number;
  invoiceDocId: string | null;
  nextDueDate: string | null;
  nextDueOdometer: number | null;
  createdAt: string;
}

export interface UpsertMaintenancePayload {
  category: MaintenanceCategory;
  title: string;
  description?: string;
  serviceDate: string;
  odometerAtService?: number;
  providerName?: string;
  providerLocation?: string;
  totalCost?: number;
  invoiceDocId?: string;
  nextDueDate?: string;
  nextDueOdometer?: number;
}

export type ComponentType =
  | 'BATTERY'
  | 'TYRE_FL'
  | 'TYRE_FR'
  | 'TYRE_RL'
  | 'TYRE_RR'
  | 'TYRE_FRONT'
  | 'TYRE_REAR'
  | 'BRAKE_PADS'
  | 'ENGINE_OIL'
  | 'COOLANT'
  | 'CLUTCH'
  | 'TRANSMISSION'
  | 'SUSPENSION'
  | 'AIR_CONDITIONING'
  | 'OTHER';

export type ComponentConditionStatus = 'GOOD' | 'MONITOR' | 'REPLACE_SOON' | 'CRITICAL';

export interface ComponentHealthRecord {
  id: string;
  vehicleId: string;
  componentType: ComponentType;
  brandModel: string | null;
  installedDate: string | null;
  installedOdometer: number | null;
  conditionStatus: ComponentConditionStatus;
  warrantyExpiryDate: string | null;
  notes: string | null;
  expectedIntervalKm: number | null;
  expectedIntervalMonths: number | null;
  replacementCost: number | null;
  lastInspectedDate: string | null;
  updatedAt: string;
}

export interface UpsertComponentHealthPayload {
  componentType: ComponentType;
  brandModel?: string;
  installedDate?: string;
  installedOdometer?: number;
  conditionStatus: ComponentConditionStatus;
  warrantyExpiryDate?: string;
  notes?: string;
  expectedIntervalKm?: number;
  expectedIntervalMonths?: number;
  replacementCost?: number;
  lastInspectedDate?: string;
}

export interface ComponentInspection {
  id: string;
  componentId: string;
  vehicleId: string;
  inspectedDate: string;
  odometerAtInspection: number | null;
  conditionStatus: ComponentConditionStatus;
  notes: string | null;
  inspectionCost: number;
  createdAt: string;
}

export interface CreateInspectionPayload {
  inspectedDate?: string;
  odometerAtInspection?: number;
  conditionStatus: ComponentConditionStatus;
  notes?: string;
  inspectionCost?: number;
}

export type PolicyType = 'COMPREHENSIVE' | 'THIRD_PARTY' | 'OWN_DAMAGE';
export type EmissionResult = 'PASS' | 'FAIL';
export type VerificationStatus = 'USER_ENTERED' | 'IMPORTED' | 'VERIFIED_OFFICIAL';

export interface InsurancePolicy {
  id: string;
  vehicleId: string;
  insurerName: string;
  policyNumber: string;
  policyType: PolicyType;
  startDate: string;
  expiryDate: string;
  premiumAmount: number;
  insuredDeclaredValue: number | null;
  verificationStatus: VerificationStatus;
  verificationSource: string | null;
  verifiedAt: string | null;
  policyDocId: string | null;
  createdAt: string;
}

export interface UpsertInsurancePayload {
  insurerName: string;
  policyNumber: string;
  policyType: PolicyType;
  startDate: string;
  expiryDate: string;
  premiumAmount?: number;
  insuredDeclaredValue?: number;
  policyDocId?: string;
}

export interface InsuranceProvider {
  code: string;
  displayName: string;
  legalName: string;
  irdaiRegNo: string | null;
  apiLookupSupported: boolean;
}

export interface PucCertificate {
  id: string;
  vehicleId: string;
  certificateNumber: string;
  testingCentreName: string | null;
  issueDate: string;
  expiryDate: string;
  emissionResult: EmissionResult;
  testCost: number;
  verificationStatus: VerificationStatus;
  verificationSource: string | null;
  verifiedAt: string | null;
  certificateDocId: string | null;
  createdAt: string;
}

export interface UpsertPucPayload {
  certificateNumber: string;
  testingCentreName?: string;
  issueDate: string;
  expiryDate: string;
  emissionResult: EmissionResult;
  testCost?: number;
  certificateDocId?: string;
}

export type ReminderType =
  | 'MAINTENANCE'
  | 'INSURANCE_EXPIRY'
  | 'PUC_EXPIRY'
  | 'REGISTRATION_EXPIRY';
export type TriggerMode = 'ODOMETER' | 'DATE' | 'BOTH';
export type ReminderStatus = 'ACTIVE' | 'DUE' | 'SNOOZED' | 'COMPLETED' | 'DISMISSED';
export type ReminderAction = 'COMPLETE' | 'SNOOZE' | 'DISMISS';

export interface MaintenanceReminder {
  id: string;
  vehicleId: string;
  vehicleDisplayName: string | null;
  registrationNumber: string | null;
  vehicleCurrentOdometer: number;
  title: string;
  reminderType: ReminderType;
  triggerMode: TriggerMode;
  intervalDistance: number | null;
  intervalDays: number | null;
  dueOdometer: number | null;
  dueDate: string | null;
  status: ReminderStatus;
  lastNotifiedAt: string | null;
  createdAt: string;
  estimatedDailyKm: number | null;
  predictedDueDateByUsage: string | null;
}

export interface CreateReminderPayload {
  title: string;
  reminderType: ReminderType;
  triggerMode: TriggerMode;
  intervalDistance?: number;
  intervalDays?: number;
  dueOdometer?: number;
  dueDate?: string;
}

export type ExpenseCategory =
  | 'FUEL'
  | 'MAINTENANCE'
  | 'REPAIR'
  | 'INSURANCE'
  | 'PUC'
  | 'TAX'
  | 'TOLL'
  | 'PARKING'
  | 'ACCESSORY'
  | 'TOWING'
  | 'WASHING'
  | 'PARTS'
  | 'ROADSIDE_ASSISTANCE'
  | 'FINES'
  | 'OTHER';

export type ExpenseSubtype =
  | 'FASTAG_TOLL'
  | 'PUC_CERTIFICATE'
  | 'TOWING'
  | 'LOCAL_MECHANIC_REPAIR'
  | 'FUEL'
  | 'INSURANCE_PREMIUM'
  | 'PARKING'
  | 'WASHING_DETAILING'
  | 'TYRES_PUNCTURE'
  | 'BATTERY_REPLACEMENT'
  | 'SPARE_PARTS'
  | 'ACCESSORIES'
  | 'OIL_LUBRICANTS'
  | 'GENERAL_MAINTENANCE'
  | 'ROADSIDE_ASSISTANCE'
  | 'ROAD_TAX_REGISTRATION'
  | 'TRAFFIC_FINES'
  | 'CUSTOM';

export type PaymentMethod =
  | 'UPI'
  | 'CARD'
  | 'CASH'
  | 'FASTAG'
  | 'NET_BANKING'
  | 'WALLET'
  | 'OTHER';

export interface ExpenseEntry {
  id: string;
  accountId: string;
  vehicleId: string;
  category: ExpenseCategory;
  expenseSubtype: ExpenseSubtype | null;
  paymentMethod: PaymentMethod | null;
  sourceType:
    | 'MANUAL'
    | 'FUEL_LOG'
    | 'MAINTENANCE_RECORD'
    | 'INSURANCE_POLICY'
    | 'PUC_CERTIFICATE'
    | 'TRIP_LOG'
    | 'FASTAG_IMPORT';
  sourceRefId: string | null;
  externalTxnId?: string | null;
  provenance?: VerificationStatus;
  amount: number;
  incurredDate: string;
  title: string;
  notes: string | null;
  receiptDocId: string | null;
  metadata?: Record<string, string> | null;
  createdAt: string;
}

export interface UpsertExpensePayload {
  category?: ExpenseCategory;
  expenseSubtype: ExpenseSubtype;
  paymentMethod?: PaymentMethod;
  amount: number;
  incurredDate: string;
  title?: string;
  notes?: string;
  receiptDocId?: string;
  metadata?: Record<string, string>;
}

export interface FastagImportPayload {
  csvContent: string;
  sourceName?: string;
  consentGranted: boolean;
}

export interface FastagImportResponse {
  importedCount: number;
  skippedDuplicatesCount: number;
  skippedInvalidCount: number;
  consentGrantId: string;
  importedItems: ExpenseEntry[];
}

export interface PeriodSpendPoint {
  label: string;
  amount: number;
}

export interface VehicleComparisonRow {
  vehicleId: string;
  displayName: string;
  registrationNumber: string;
  assignedUserId: string | null;
  assignedUserName: string | null;
  currentOdometer: number;
  trackedDistance: number;
  totalSpend: number;
  fuelSpend: number;
  maintenanceSpend: number;
  complianceSpend: number;
  otherSpend: number;
  costPerKm: number | null;
  averageEfficiency: number | null;
  fuelAnomaliesCount: number;
  tripsLoggedCount: number;
  tripDistanceKm: number;
  healthScore: number;
  complianceScore: number;
  mechanicalScore: number;
}

export interface VehicleComplianceOverviewRow {
  vehicleId: string;
  displayName: string;
  registrationNumber: string;
  insurerName: string | null;
  insuranceExpiryDate: string | null;
  insuranceVerificationStatus: VerificationStatus | null;
  insuranceVerificationSource: string | null;
  insuranceVerifiedAt: string | null;
  pucExpiryDate: string | null;
  pucEmissionResult: EmissionResult | null;
  pucVerificationStatus: VerificationStatus | null;
  pucVerificationSource: string | null;
  pucVerifiedAt: string | null;
}

export interface DashboardAnalytics {
  accountId: string;
  period: 'monthly' | 'annual';
  activeVehiclesCount: number;
  totalOwnershipSpend: number;
  currentMonthSpend: number;
  currentYearSpend: number;
  upcomingRemindersCount: number;
  dueRemindersCount: number;
  expiringComplianceCount: number;
  spendByCategory: Record<string, number>;
  timeSeries: PeriodSpendPoint[];
  vehicleComparison: VehicleComparisonRow[];
  complianceOverview: VehicleComplianceOverviewRow[];
  totalFleetDistance: number;
  totalTripsLogged: number;
  fleetAssignedVehiclesCount: number;
}

export interface PeriodCostPerKmPoint {
  period: string;
  spend: number;
  distanceKm: number;
  costPerKm: number | null;
}

export interface ExpenseForecast {
  estimatedNextMonth: number;
  estimatedNextQuarter: number;
  estimatedNextYear: number;
  basedOnMonthsCount: number;
  isEstimate: boolean;
  disclaimer: string;
}

export interface VehicleTco {
  vehicleId: string;
  displayName: string;
  registrationNumber: string;
  currentOdometer: number;
  trackedDistance: number;
  purchaseDate: string | null;
  purchasePrice: number | null;
  operatingSpend: number;
  totalCostOfOwnership: number;
  operatingCostPerKm: number | null;
  tcoPerKm: number | null;
  averageEfficiency: number | null;
  spendByCategory: Record<string, number>;
  monthlySpend: PeriodSpendPoint[];
  latestEstimatedValue: number | null;
  latestValuationSource: ValuationSource | null;
  periodCostPerKm: PeriodCostPerKmPoint[];
  expenseForecast: ExpenseForecast;
}

export type ValuationSource = 'USER_ESTIMATED' | 'IMPORTED' | 'VERIFIED_MARKET';

export interface VehicleValuation {
  id: string;
  vehicleId: string;
  valuationDate: string;
  estimatedValue: number;
  valuationSource: ValuationSource;
  providerName: string | null;
  notes: string | null;
  createdAt: string;
}

export interface ValuationHeuristicBreakdown {
  ageYears: number;
  ageFactor: number;
  mileageAdjustmentFactor: number;
  estimatedAnnualKm: number;
  methodology: string;
}

export interface ValuationSummary {
  vehicleId: string;
  purchasePrice: number | null;
  purchaseDate: string | null;
  latestRecordedValuation: VehicleValuation | null;
  heuristicEstimatedValue: number | null;
  heuristicRangeMin: number | null;
  heuristicRangeMax: number | null;
  heuristicBreakdown: ValuationHeuristicBreakdown | null;
  totalDepreciation: number | null;
  depreciationPercent: number | null;
  annualisedDepreciation: number | null;
  valuationNote: string;
  history: VehicleValuation[];
}

export interface RecordValuationPayload {
  estimatedValue: number;
  valuationDate?: string;
  valuationSource?: ValuationSource;
  providerName?: string;
  notes?: string;
}

export type TripPurpose = 'PERSONAL' | 'BUSINESS' | 'COMMUTE' | 'HIGHWAY_TOUR' | 'DELIVERY' | 'OTHER';

export interface VehicleTrip {
  id: string;
  accountId: string;
  vehicleId: string;
  driverUserId: string | null;
  purpose: TripPurpose;
  origin: string;
  destination: string;
  tripDate: string;
  startOdometer: number;
  endOdometer: number | null;
  distanceKm: number;
  fuelCost: number;
  otherTripExpense: number;
  recordOtherExpenseInLedger: boolean;
  notes: string | null;
  createdAt: string;
}

export interface CreateTripPayload {
  purpose?: TripPurpose;
  origin: string;
  destination: string;
  tripDate: string;
  startOdometer: number;
  endOdometer?: number;
  distanceKm?: number;
  fuelCost?: number;
  otherTripExpense?: number;
  recordOtherExpenseInLedger?: boolean;
  notes?: string;
}

export interface HealthFactor {
  category: 'COMPLIANCE' | 'MECHANICAL';
  label: string;
  impactPoints: number;
  status: 'POSITIVE' | 'WARNING' | 'CRITICAL' | 'MISSING';
  explanation: string;
}

export interface VehicleHealthScore {
  vehicleId: string;
  displayName: string;
  registrationNumber: string;
  overallScore: number;
  complianceScore: number;
  mechanicalScore: number;
  summaryBand: 'HEALTHY' | 'ATTENTION_NEEDED' | 'AT_RISK';
  confidenceLevel: 'HIGH' | 'MODERATE' | 'LOW';
  factors: HealthFactor[];
  missingDataSignals: string[];
  recommendations: string[];
  disclaimer: string;
}

export interface VehicleAssignment {
  id: string;
  vehicleId: string;
  assignedUserId: string;
  assignedUserName: string;
  assignedUserEmail: string | null;
  assignedFrom: string;
  assignedTo: string | null;
  notes: string | null;
  active: boolean;
}

export type ObdAdapterType = 'ELM327_BLE' | 'ELM327_WIFI' | 'MANUAL_SCANNER' | 'COMPANION_IMPORT';

export interface DecodedDtc {
  code: string;
  subsystem: string;
  severity: 'LOW' | 'MODERATE' | 'URGENT';
  description: string;
  guidance: string;
}

export interface ObdSnapshot {
  id: string;
  vehicleId: string;
  sourceAdapter: ObdAdapterType;
  capturedAt: string;
  rpm: number | null;
  coolantTempC: number | null;
  batteryVoltage: number | null;
  engineLoadPct: number | null;
  speedKmh: number | null;
  odometerKm: number | null;
  dtcCodes: string[];
  decodedDtcs: DecodedDtc[];
  notes: string | null;
  createdAt: string;
}

export interface RecordObdPayload {
  sourceAdapter?: ObdAdapterType;
  rpm?: number;
  coolantTempC?: number;
  batteryVoltage?: number;
  engineLoadPct?: number;
  speedKmh?: number;
  odometerKm?: number;
  dtcCodes?: string[];
  notes?: string;
}

export interface AssistantConsultation {
  id: string;
  vehicleId: string;
  symptomQuery: string;
  summary: string;
  possibleCauses: string[];
  recommendedChecks: string[];
  urgency: 'LOW' | 'MODERATE' | 'URGENT';
  providerMode: 'CONFIGURED_LLM' | 'RULE_BASED_HEURISTIC';
  piiStripped: boolean;
  disclaimer: string;
  createdAt: string;
}

export interface ParsedRtoPrefix {
  validFormat: boolean;
  normalizedRegistration: string;
  bhSeries: boolean;
  stateCode: string | null;
  stateName: string | null;
  rtoPrefix: string | null;
  rtoOffice: string | null;
  validationNote: string;
}

export interface Vehicle3dAsset {
  id: string | null;
  catalogueModelId: string;
  generation: string;
  modelYearCompatibility: string | null;
  assetLocation: string | null;
  fileFormat: string;
  compressionCodec: string | null;
  licenseType: string;
  licenseInfo: string | null;
  availabilityStatus: AssetAvailabilityStatus;
  qualityStatus: string;
  fallbackBodyStyle: BodyStyle;
  fallbackPhotoUrl: string | null;
}

export interface CatalogueModel {
  id: string;
  manufacturer: string;
  model: string;
  generation: string;
  yearFrom: number;
  yearTo: number | null;
  variants: string[];
  bodyStyle: BodyStyle;
  vehicleType: VehicleType;
  fuelTypes: FuelType[];
  transmissions: TransmissionType[];
  engineSpecs: string | null;
  exteriorColors: string[];
  marketAvailability: string;
  photoUrl: string | null;
  asset3d: Vehicle3dAsset;
}

export interface Missing3dModelRequest {
  id: string;
  manufacturer: string;
  model: string;
  generation: string;
  bodyStyle: string;
  requestCount: number;
  lastRequestedAt: string;
}

export interface OtpSendResponse {
  status: string;
  maskedPhone: string;
  expiresInSeconds: number;
  resendCooldownSeconds: number;
  providerMode: string;
  message: string;
}

export interface MobileVerifyResponse {
  status: 'AUTHENTICATED' | 'REGISTRATION_REQUIRED';
  accessToken: string | null;
  user: UserProfile | null;
  registrationToken: string | null;
}

export interface EmailCodeResponse {
  status: string;
  maskedEmail: string;
  message: string;
}

export interface PasskeySummary {
  id: string;
  label: string;
  aaguid: string | null;
  transports: string[];
  createdAt: string;
  lastUsedAt: string | null;
}

export interface WebAuthnCredentialDescriptor {
  type: 'public-key';
  id: string;
  transports?: string[];
}

export interface PasskeyRegistrationOptions {
  challenge: string;
  rp: { id: string; name: string };
  user: { id: string; name: string; displayName: string };
  pubKeyCredParams: Array<{ type: 'public-key'; alg: number }>;
  timeout: number;
  excludeCredentials: WebAuthnCredentialDescriptor[];
  authenticatorSelection: { residentKey?: string; userVerification?: string };
  attestation: string;
}

export interface PasskeyAuthenticationOptions {
  challenge: string;
  timeout: number;
  rpId: string;
  allowCredentials: WebAuthnCredentialDescriptor[];
  userVerification?: string;
}
