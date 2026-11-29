export type MemberType = 'ADULT' | 'CHILD' | 'ELDERLY';
export type CommuteMode = 'PETROL_CAR' | 'TWO_WHEELER' | 'PUBLIC_TRANSIT' | 'EV' | 'WALK_CYCLE' | 'WFH';
export type CookingFuel = 'LPG' | 'INDUCTION' | 'BIOMASS' | 'PNG';
export type BudgetTier = 'LOW' | 'MEDIUM' | 'HIGH';
export type Language = 'EN' | 'HI';
export type Severity = 'GOOD' | 'MODERATE' | 'UNHEALTHY_SENSITIVE' | 'UNHEALTHY' | 'VERY_UNHEALTHY' | 'SEVERE';

export interface MemberInput {
  type: MemberType;
  hasAsthma: boolean;
}

export interface HouseholdProfileRequest {
  city: string;
  members: MemberInput[];
  commuteMode: CommuteMode;
  dailyCommuteKm: number;
  cookingFuel: CookingFuel;
  hasAirPurifier: boolean;
  roomAreaM2?: number | null;
  budgetTier: BudgetTier;
  language: Language;
}

export interface HourlyAqiPoint {
  time: string;
  usAqi: number;
  pm25: number;
}

export interface AqiSnapshot {
  city: string;
  country: string;
  lat: number;
  lon: number;
  usAqi: number;
  pm25: number;
  pm10: number;
  no2: number;
  co: number;
  severity: Severity;
  observedAt: string;
  windSpeedKmh: number;
  humidityPercent: number;
  hourlyForecast: HourlyAqiPoint[];
  source: string;
  disclaimer: string;
}

export interface MemberExposure {
  memberIndex: number;
  type: string;
  hasAsthma: boolean;
  riskWeight: number;
  cigarettesPerDayNow: number;
  cigarettesPerDayAfterPlan: number;
}

export interface ExposureSummary {
  formulaDescription: string;
  householdAvgCigarettesNow: number;
  householdAvgCigarettesAfterPlan: number;
  members: MemberExposure[];
}

export interface WindowSlot {
  startTime: string;
  endTime: string;
  meanUsAqi: number;
}

export interface CleanAirWindows {
  bestWindow: WindowSlot;
  worstWindow: WindowSlot;
  overnightStagnationRisk: boolean;
  stagnationReason: string;
}

export interface VentilationAdvice {
  status: 'OPEN' | 'BRIEF_FLUSH' | 'KEEP_CLOSED';
  headline: string;
  reason: string;
}

export interface GroundedPlanContext {
  aqi: AqiSnapshot;
  exposure: ExposureSummary;
  windows: CleanAirWindows;
  ventilation: VentilationAdvice;
}

export interface RoutineWindow {
  windowName: string;
  timeRange: string;
  actions: string[];
  directImpact: string;
  riskNote: string;
}

export interface IaqHack {
  title: string;
  tier: 'ZERO_COST' | 'LOW_COST' | 'PREMIUM';
  whyItWorks: string;
  estimatedCostInr: number;
}

export interface SwapItem {
  id: string;
  title: string;
  fromMode: string;
  toMode: string;
  weeklyCo2SavedKg: number;
  weeklyPm25AvoidedG: number;
  dailyCigaretteReduction: number;
  impactExplanation: string;
}

export interface MemberTip {
  memberLabel: string;
  tip: string;
}

export interface CommunityAdvisory {
  en: string;
  hi: string;
}

export interface PipelineMeta {
  modelUsed: string;
  tier: string;
  latencyMs: number;
  groundedContextSummary: string;
  formulas: string[];
}

export interface GeneratedPlanResponse {
  aqiSnapshot: AqiSnapshot;
  exposure: ExposureSummary;
  cleanAirWindows: CleanAirWindows;
  ventilation: VentilationAdvice;
  dailyRoutine: RoutineWindow[];
  iaqHacks: IaqHack[];
  swaps: SwapItem[];
  memberTips: MemberTip[];
  communityAdvisory: CommunityAdvisory;
  pipelineMeta: PipelineMeta;
}

export interface PurifierSizeResponse {
  volumeM3: number;
  requiredCadrM3h: number;
  targetAch: number;
  recommendation: string;
  diyOption: string;
}

export interface ApiErrorResponse {
  error: string;
  message: string;
  timestamp: string;
  path: string;
  fieldErrors?: Record<string, string>;
}

export type CleanRouteMode = 'WALK' | 'TWO_WHEELER' | 'CAR';

export interface CleanRouteOption {
  id: string;
  label: string;
  durationMin: number;
  distanceKm: number;
  avgPm25: number;
  estimatedInhaledUg: number;
  highTrafficPercent: number;
  exposureNote: string;
  coordinates: number[][];
}

export interface CleanRouteResponse {
  fromLabel: string;
  fromLat: number;
  fromLon: number;
  toLabel: string;
  toLat: number;
  toLon: number;
  mode: CleanRouteMode;
  liveAqi: number;
  livePm25: number;
  windSpeedKmh: number;
  fastestRoute: CleanRouteOption;
  cleanestRoute: CleanRouteOption;
  allRoutes: CleanRouteOption[];
  reductionPercent: number;
  timeDeltaMin: number;
  keyInsights: string[];
}
