import { CommonModule } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { getApps, initializeApp } from 'firebase/app';
import { GoogleAuthProvider, getAuth, signInWithPopup } from 'firebase/auth';
import { jsPDF } from 'jspdf';
import { MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { DialogModule } from 'primeng/dialog';
import { TagModule } from 'primeng/tag';
import { ToastModule } from 'primeng/toast';
import { firstValueFrom } from 'rxjs';
import {
  AUDIO_LANGUAGES,
  AudioLanguageCode,
  buildAudioBriefMessage,
  getSpeechLangCode,
} from './core/i18n/audio-languages';
import { UI_STRINGS } from './core/i18n/ui-strings';
import { AqiSnapshot, CleanRouteMode, CleanRouteResponse, Language, Severity } from './core/models/vayumitra.models';
import { VayuMitraApiService } from './core/services/vayumitra-api.service';
import { CleanRouteMapComponent } from './shared/clean-route-map/clean-route-map.component';
import { LiveSmogMapComponent, SmogMapMode } from './shared/live-smog-map/live-smog-map.component';

export type SocialPlatform = 'whatsapp' | 'instagram' | 'facebook' | 'twitter' | 'snapchat';

export interface LocationSuggestion {
  name: string;
  label: string;
  subDistrict: string;
  district: string;
  state: string;
  country: string;
  lat: number;
  lon: number;
}

interface StorySlide {
  badge: string;
  headline: string;
  subline: string;
  visualImage: string;
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    ToastModule,
    ButtonModule,
    DialogModule,
    TagModule,
    LiveSmogMapComponent,
    CleanRouteMapComponent,
  ],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AppComponent implements OnInit, OnDestroy {
  private static readonly LANG_STORAGE_KEY = 'vayumitra_ui_lang';
  private static readonly USER_STORAGE_KEY = 'vayumitra_user';
  private static readonly ONBOARDING_STORAGE_KEY = 'vayumitra_onboarding_done';
  private static readonly LAST_LOC_STORAGE_KEY = 'vayumitra_last_location';
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly api = inject(VayuMitraApiService);
  private readonly toast = inject(MessageService);

  readonly uiLang = signal<Language>('EN');
  readonly activeView = signal<'HOME' | 'PLAN_BUILDER' | 'DASHBOARD' | 'CLEAN_ROUTE'>('HOME');
  readonly showLangModal = signal(false);
  readonly showOnboardingModal = signal(false);
  readonly onboardingStep = signal<1 | 2 | 3>(1);
  readonly showAuthModal = signal(false);
  readonly showShareModal = signal(false);
  readonly showFullPlanModal = signal(false);
  readonly locationSuggestions = signal<LocationSuggestion[]>([]);
  readonly activeLocationField = signal<'HOME' | 'PLAN' | 'SIGNUP' | 'ROUTE_FROM' | 'ROUTE_TO' | null>(null);
  private locSearchTimer: ReturnType<typeof setTimeout> | null = null;
  readonly t = computed(() => UI_STRINGS[this.uiLang()]);

  // Cleanest Breathing Route state
  readonly cleanRouteFromQuery = signal('Delhi, India');
  readonly cleanRouteFromLat = signal(28.65);
  readonly cleanRouteFromLon = signal(77.2);
  readonly cleanRouteToQuery = signal('Connaught Place, New Delhi');
  readonly cleanRouteToLat = signal(28.6315);
  readonly cleanRouteToLon = signal(77.2167);
  readonly cleanRouteMode = signal<CleanRouteMode>('TWO_WHEELER');
  readonly cleanRouteResult = signal<CleanRouteResponse | null>(null);
  readonly selectedCleanRouteId = signal<string | null>(null);
  readonly cleanRouteLoading = signal(false);
  readonly cleanRouteError = signal<string | null>(null);

  readonly orderedCleanRoutes = computed(() => {
    const cr = this.cleanRouteResult();
    if (!cr?.allRoutes?.length) {
      return [];
    }
    const cleanId = cr.cleanestRoute.id;
    const fastId = cr.fastestRoute.id;
    const list = [...cr.allRoutes];
    list.sort((a, b) => {
      const rank = (id: string) => (id === cleanId ? 0 : id === fastId ? 1 : 2);
      const rDiff = rank(a.id) - rank(b.id);
      return rDiff !== 0 ? rDiff : a.estimatedInhaledUg - b.estimatedInhaledUg;
    });
    let altIdx = 1;
    return list.map((rt) => {
      const badge =
        rt.id === cleanId ? 'Cleanest' : rt.id === fastId ? 'Fastest' : `Alt Route ${altIdx++}`;
      return { ...rt, displayBadge: badge };
    });
  });

  // Plan Builder state (accessible to everyone, no login required)
  readonly planCity = signal('Delhi');
  readonly planKids = signal(false);
  readonly planElderly = signal(true);
  readonly planCommute = signal(false);
  readonly planSchool = signal(false);
  readonly planOffice = signal(true);
  readonly planWfh = signal(false);
  readonly planPurifier = signal(true);
  readonly planMask = signal(false);
  readonly planVentilation = signal(false);
  readonly planBudget = signal('₹ 1,000 – 2,000 / month');
  readonly planEcoTips = signal(true);

  readonly planBenefitPercent = computed(() => {
    let pct = 35;
    if (this.planPurifier()) pct += 22;
    if (this.planMask()) pct += 15;
    if (this.planVentilation()) pct += 10;
    if (this.planEcoTips()) pct += 8;
    if (this.planWfh()) pct += 5;
    return Math.min(92, pct);
  });

  readonly planSavingsText = computed(() => {
    const budget = this.planBudget();
    if (budget.includes('0 – 1,000')) return '₹ 200 – 350 / month';
    if (budget.includes('2,000 – 5,000')) return '₹ 600 – 950 / month';
    return '₹ 300 – 500 / month';
  });

  readonly detailedPlanReport = computed(() => {
    const snap = this.aqiSnapshot();
    const safe = this.safeTimeSummary();
    const lung = this.passiveLungLoad();
    const city = snap?.city ?? this.planCity();
    const aqi = snap?.usAqi ?? 312;
    const severity = (snap?.severity ?? 'SEVERE_SMOG').replace('_', ' ');
    const pm25 = snap?.pm25 ?? 168;
    const pm10 = snap?.pm10 ?? 245;
    const humidity = snap?.humidityPercent ?? 78;
    const wind = snap?.windSpeedKmh ?? 3.4;
    const fogRisk = humidity >= 70 && wind < 6
      ? 'High Inversion & Dense Fog Risk (pollutants trapped near ground level)'
      : 'Moderate Dispersion (monitor evening wind drop)';

    const householdNotes: string[] = [];
    if (this.planKids()) {
      householdNotes.push('Kids (0-14 yrs): Higher breathing rate per kg; avoid outdoor play before 12 PM and after 5 PM.');
    }
    if (this.planElderly()) {
      householdNotes.push('Elderly (60+ yrs): Keep rescue inhalers/medications accessible; avoid early-morning walks during inversion.');
    }
    if (this.planCommute() || this.planOffice() || this.planSchool()) {
      householdNotes.push('School / Office Commute: Prefer off-peak departure after 8:45 AM with a fitted N95 mask and car cabin recirculation ON.');
    }
    if (this.planWfh()) {
      householdNotes.push('Work From Home: Keep primary workspace door closed with purifier or DIY box-fan filter running on medium.');
    }
    if (this.planPurifier()) {
      householdNotes.push('Air Purifier Active: Run HEPA purifier continuously in sleeping/living zone; clean pre-filter every 7 days.');
    } else {
      householdNotes.push('No Commercial Purifier: Pair wet mopping with a ₹1,500 DIY HEPA box-fan filter for bedroom relief.');
    }
    if (this.planEcoTips()) {
      householdNotes.push('Eco-Friendly Tips: Zero dry sweeping, zero biomass/leaf burning, and keep indoor moisture-tolerant plants.');
    }

    const sevenDayRoadmap = [
      { day: 'Day 1', title: 'Seal & Baseline Audit', detail: `Seal door/window gaps with draft tape before evening smog; log ${city} baseline AQI (${aqi}).` },
      { day: 'Day 2', title: 'Kitchen & Wet-Mop Protocol', detail: 'Switch strictly to wet mopping every morning; run kitchen exhaust 10 mins before and after tadka.' },
      { day: 'Day 3', title: 'Timed Cross-Ventilation', detail: `Open windows strictly during ${safe.safeSlot} if outdoor AQI dips below morning peak.` },
      { day: 'Day 4', title: 'Commute & N95 Fit Check', detail: 'Check N95 nose-clip seal; shift outdoor errands into midday dispersion window.' },
      { day: 'Day 5', title: 'Purifier & Micro-Green Check', detail: 'Vacuum pre-filter mesh, wipe indoor leaves with a damp cloth, and keep bedroom air sealed overnight.' },
      { day: 'Day 6', title: 'Mid-Week Symptom & Humidity Review', detail: `Verify indoor comfort (target 45–55% RH vs ${humidity}% outdoors) and track family cough/eye-irritation drop.` },
      { day: 'Day 7', title: 'Weekly Impact & Streak Review', detail: `Review ~${this.planBenefitPercent()}% risk reduction and ${this.planSavingsText()} savings; renew next week's plan.` },
    ];

    const roomGuidance = [
      { room: 'Bedroom (8+ hrs sleep)', tip: 'Keep doors closed at night; run HEPA/DIY purifier 1 hr before bedtime so sleeping PM2.5 stays minimal.' },
      { room: 'Kitchen', tip: 'Run chimney/exhaust fan during every cooking session; crack an exterior kitchen vent briefly after frying.' },
      { room: 'Living Area', tip: 'Wet-mop floors daily; avoid incense, agarbatti, mosquito coils, or dry dusting during high-AQI days.' },
      { room: 'Outdoors & Commute', tip: 'Wear N95 mask when AQI > 150; set car AC to Recirculate mode in traffic corridors.' },
    ];

    const redFlags = [
      'Seek medical care immediately if anyone experiences persistent wheezing, chest tightness, or shortness of breath.',
      'Keep children and elderly indoors whenever local US AQI exceeds 250 or dense fog reduces visibility below 200m.',
      'Stay hydrated with warm fluids to soothe throat irritation from fine particulate exposure.',
    ];

    return {
      city,
      aqi,
      severity,
      pm25,
      pm10,
      humidity,
      wind,
      fogRisk,
      lungNow: lung.now,
      lungAfter: lung.after,
      benefitPct: this.planBenefitPercent(),
      savingsText: this.planSavingsText(),
      safeSlot: safe.safeSlot,
      householdNotes,
      sevenDayRoadmap,
      roomGuidance,
      redFlags,
      thanksFooter: 'Thank you for protecting your family with VayuMitra AI! Visit us again daily to check live safe ventilation windows, track local fog, and keep your clean-air streak strong.',
    };
  });

  // Verified User Dashboard state (Page 2 of users.pdf — verified users only)
  readonly dashKids = signal(true);
  readonly dashElderly = signal(true);
  readonly dashCarCommute = signal(true);
  readonly dashPurifier = signal(false);
  readonly dashScheduleTime = signal('8:00 AM');
  readonly dashSwapCarpool = signal(true);
  readonly dashSwapWetMop = signal(true);
  readonly dashSwapOffPeak = signal(true);
  readonly dashSwapCleanKitchen = signal(true);

  readonly dashboardReductionPercent = computed(() => {
    let pct = 15;
    if (this.dashSwapCarpool()) pct += 16;
    if (this.dashSwapWetMop()) pct += 20;
    if (this.dashSwapOffPeak()) pct += 12;
    if (this.dashSwapCleanKitchen()) pct += 12;
    if (this.dashPurifier()) pct += 10;
    return Math.min(88, pct);
  });

  readonly dashboardSavings = computed(() => {
    let rs = 0;
    if (this.dashSwapCarpool()) rs += 900;
    if (this.dashSwapWetMop()) rs += 600;
    if (this.dashSwapOffPeak()) rs += 450;
    if (this.dashSwapCleanKitchen()) rs += 450;
    return rs;
  });

  readonly dashboardLungLoad = computed(() => {
    const base = this.passiveLungLoad().now;
    const factor = 1 - this.dashboardReductionPercent() / 100;
    const after = Math.max(0.4, Number((base * factor).toFixed(1)));
    return { now: base, after };
  });

  readonly loggedInUser = signal<{ uid: string; name: string; email: string; idToken: string } | null>(null);
  readonly authMode = signal<'LOGIN' | 'SIGNUP'>('LOGIN');
  readonly authLoading = signal(false);
  readonly authStatusMessage = signal<string | null>(null);
  readonly pendingVerificationLink = signal<string | null>(null);
  readonly showPassword = signal(false);
  readonly showConfirmPassword = signal(false);
  readonly verificationState = signal<'IDLE' | 'PENDING' | 'VERIFIED'>('IDLE');
  private verificationPollHandle: ReturnType<typeof setInterval> | null = null;
  private pendingVerifyEmail = '';
  private pendingVerifyPassword = '';
  readonly authCityOptions = [
    'Delhi, NCR',
    'Noida, UP',
    'Gurugram, HR',
    'Ghaziabad, UP',
    'Mumbai, MH',
    'Bengaluru, KA',
    'Lucknow, UP',
    'Patna, BR',
    'Kolkata, WB',
    'Jaipur, RJ',
    'Chandigarh',
  ];
  private pendingShareAfterLogin = false;

  readonly authForm = this.fb.group({
    name: this.fb.control('', [Validators.maxLength(60)]),
    email: this.fb.control('', [Validators.required, Validators.email]),
    password: this.fb.control('', [Validators.required, Validators.minLength(8), Validators.maxLength(128)]),
    confirmPassword: this.fb.control(''),
    cityState: this.fb.control('Delhi, NCR'),
    agreeTerms: this.fb.control(true),
    rememberMe: this.fb.control(true),
  });

  readonly audioLanguages = AUDIO_LANGUAGES;
  readonly audioBriefLang = signal<AudioLanguageCode>('EN');
  readonly audioSpeaking = signal(false);
  readonly activeCaption = signal<string | null>(null);
  readonly captionKey = signal(0);

  readonly mapMode = signal<SmogMapMode>('BOTH');
  readonly cityControl = this.fb.control('Delhi', [
    Validators.required,
    Validators.minLength(2),
    Validators.maxLength(80),
  ]);

  readonly aqiSnapshot = signal<AqiSnapshot | null>(null);
  readonly aqiLoading = signal(false);
  readonly locating = signal(false);
  readonly aqiError = signal<string | null>(null);

  readonly nowTime = signal(new Date());
  readonly totalVisitors = signal(0);
  readonly displayedVisitors = signal(0);
  readonly activeStoryIndex = signal(0);

  private currentAudio: HTMLAudioElement | null = null;
  private captionTimer: ReturnType<typeof setInterval> | null = null;
  private captionSafetyTimer: ReturnType<typeof setTimeout> | null = null;
  private clockTimer: ReturnType<typeof setInterval> | null = null;
  private storyTimer: ReturnType<typeof setInterval> | null = null;
  private visitorAnimFrame: number | null = null;
  private audioSessionId = 0;

  readonly currentTimeLabel = computed(() => {
    const d = this.nowTime();
    return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  });

  readonly rulerPointerPercent = computed(() => {
    const d = this.nowTime();
    const hourDecimal = d.getHours() + d.getMinutes() / 60;
    const clamped = Math.max(6, Math.min(23, hourDecimal));
    return Math.round(((clamped - 6) / 17) * 100);
  });

  readonly passiveLungLoad = computed(() => {
    const snap = this.aqiSnapshot();
    const mode = this.mapMode();
    const basePm25 = snap?.pm25 ?? 120;
    const modeFactor = mode === 'FOG' && (snap?.humidityPercent ?? 70) >= 70 ? 1.05 : 1.0;
    const now = Math.round(((basePm25 * modeFactor) / 22.0) * 10) / 10;
    const after = Math.max(0.2, Math.round(now * 0.25 * 10) / 10);
    const clampedRatio = Math.min(1, now / 12);
    const needleDeg = -90 + clampedRatio * 180;
    return { now, after, needleDeg };
  });

  readonly safeTimeSummary = computed(() => {
    const snap = this.aqiSnapshot();
    const lang = this.uiLang();
    const mode = this.mapMode();

    if (!snap) {
      return {
        morningAqi: 220,
        middayAqi: 130,
        eveningAqi: 240,
        morningClass: 'seg-red',
        middayClass: 'seg-green',
        eveningClass: 'seg-dark',
        safeSlot: '1 PM–4 PM',
        eveningSlot: '5 PM–11 PM',
        headline:
          lang === 'HI'
            ? 'दोपहर 1 से 4 बजे के बीच खिड़की खोलना सुरक्षित रहेगा'
            : 'Best window to open windows: 1 PM–4 PM',
      };
    }

    const points = snap.hourlyForecast ?? [];
    let bestStart = '13:00';
    let bestEnd = '15:00';
    let bestMean = Math.round(snap.usAqi * 0.7);
    if (points.length >= 2) {
      let minSum = Number.MAX_SAFE_INTEGER;
      for (let i = 0; i < points.length - 1; i++) {
        const hour = Number.parseInt(points[i].time.slice(11, 13), 10);
        if (!Number.isNaN(hour) && hour >= 6 && hour <= 20) {
          const sum = points[i].usAqi + points[i + 1].usAqi;
          if (sum < minSum) {
            minSum = sum;
            bestMean = Math.round(sum / 2);
            bestStart = points[i].time.slice(11, 16) || '13:00';
            bestEnd = points[i + 1].time.slice(11, 16) || '15:00';
          }
        }
      }
    }

    const fogPenalty = mode === 'FOG' && snap.humidityPercent >= 70 ? 20 : 0;
    const morningAqi = Math.max(20, Math.round(snap.usAqi * 1.12) + fogPenalty);
    const eveningAqi = Math.max(20, Math.round(snap.usAqi * 1.18) + fogPenalty);

    const bandClass = (aqi: number) =>
      aqi >= 250 ? 'seg-dark' : aqi >= 200 ? 'seg-red' : aqi >= 100 ? 'seg-mustard' : 'seg-green';

    let headline: string;
    if (snap.usAqi < 100) {
      headline =
        lang === 'HI'
          ? `${snap.city} में हवा साफ़ है (AQI ${snap.usAqi}) — खिड़की खोलना सुरक्षित है`
          : `Air in ${snap.city} is clean (AQI ${snap.usAqi}) — safe to keep windows open`;
    } else if (mode === 'FOG' && snap.humidityPercent >= 70) {
      headline =
        lang === 'HI'
          ? `${snap.city} में घना कोहरा (${snap.humidityPercent}% नमी) — ${bestStart}–${bestEnd} के बीच ही वेंटिलेशन करें`
          : `Dense fog in ${snap.city} (${snap.humidityPercent}% RH) — ventilate only during ${bestStart}–${bestEnd}`;
    } else {
      headline =
        lang === 'HI'
          ? `${snap.city} में स्वच्छ समय ${bestStart}–${bestEnd} (AQI ~${bestMean}) के बीच खिड़की खोलना सुरक्षित रहेगा`
          : `Safe ventilation window in ${snap.city}: ${bestStart}–${bestEnd} (mean AQI ~${bestMean})`;
    }

    return {
      morningAqi,
      middayAqi: bestMean,
      eveningAqi,
      morningClass: bandClass(morningAqi),
      middayClass: bandClass(bestMean),
      eveningClass: bandClass(eveningAqi),
      safeSlot: `${bestStart}–${bestEnd}`,
      eveningSlot: '5 PM–11 PM',
      headline,
    };
  });

  readonly storySlides = computed<StorySlide[]>(() => {
    const snap = this.aqiSnapshot();
    const lung = this.passiveLungLoad();
    const safe = this.safeTimeSummary();
    const city = snap?.city ?? 'Delhi';
    const aqi = snap?.usAqi ?? 220;
    const rh = snap?.humidityPercent ?? 78;
    const wind = snap?.windSpeedKmh ?? 3.2;

    if (this.uiLang() === 'HI') {
      return [
        {
          badge: `पैसिव लंग-लोड: ${lung.now} सिगरेट/दिन`,
          headline: `${city}: धुंध और दृश्यता अलर्ट`,
          subline: `नमी ${rh}% और हवा ${wind} km/h — वायु प्रदूषण स्वास्थ्य सलाह`,
          visualImage: '/assets/vayumitra/illustrations/scenes/delhi-skyline.svg',
        },
        {
          badge: `US AQI ${aqi} · लाइव मॉनिटर`,
          headline: `सुरक्षित खिड़की समय: ${safe.safeSlot}`,
          subline: `सुबह के कोहरे में खिड़कियां बंद रखें और मास्क पहनें`,
          visualImage: '/assets/vayumitra/illustrations/scenes/home-purifier.svg',
        },
        {
          badge: `लंग-लोड घटकर ${lung.after}/दिन`,
          headline: `रसोई और गीला पोंछा सुरक्षा`,
          subline: `एग्जॉस्ट फैन और गीले पोंछे से घर के अंदर की हवा साफ़ रखें`,
          visualImage: '/assets/vayumitra/illustrations/protection/kitchen-exhaust.svg',
        },
        {
          badge: `7-दिन क्लीन-एयर स्ट्रीक`,
          headline: `परिवार का कस्टम प्लान सेव करें`,
          subline: `बच्चों और बुजुर्गों के लिए दैनिक अलर्ट और स्वच्छ विकल्प`,
          visualImage: '/assets/vayumitra/illustrations/scenes/shield-leaf.svg',
        },
      ];
    }

    return [
      {
        badge: `Passive Lung-Load: ${lung.now} Cigarettes/day`,
        headline: `${city}: Fog & Visibility Drop`,
        subline: `Humidity ${rh}% · Wind ${wind} km/h — Air Pollution Health Advisories`,
        visualImage: '/assets/vayumitra/illustrations/scenes/delhi-skyline.svg',
      },
      {
        badge: `Live US AQI ${aqi}`,
        headline: `Safe Window: ${safe.safeSlot}`,
        subline: `Keep doors sealed during peak morning inversion & wear N95 outdoors`,
        visualImage: '/assets/vayumitra/illustrations/scenes/home-purifier.svg',
      },
      {
        badge: `Drops to ${lung.after} Cigarettes/day`,
        headline: `Indoor Air & Kitchen Guard`,
        subline: `Wet mopping + kitchen exhaust cuts indoor PM2.5 spikes fast`,
        visualImage: '/assets/vayumitra/illustrations/protection/kitchen-exhaust.svg',
      },
      {
        badge: `7-Day Clean-Air Streak`,
        headline: `Save Your Home's Custom Plan`,
        subline: `Sign up to track daily swaps, exposure drops & family protection`,
        visualImage: '/assets/vayumitra/illustrations/scenes/shield-leaf.svg',
      },
    ];
  });

  readonly activeStory = computed(() => {
    const slides = this.storySlides();
    return slides[this.activeStoryIndex() % slides.length];
  });

  readonly formattedShareTemplate = computed(() => {
    const user = this.loggedInUser();
    const userName = user?.name ?? 'A VayuMitra User';
    const snap = this.aqiSnapshot();
    const lung = this.passiveLungLoad();
    const safe = this.safeTimeSummary();
    const city = snap?.city ?? 'Delhi';
    const aqi = snap?.usAqi ?? 220;
    const pm25 = snap?.pm25 ?? 120;
    const url = typeof window !== 'undefined' ? window.location.origin : 'https://vayumitra.in';

    return `Breathing ${city}'s air today? Check your area's live Fog Map, Safe Window & 7-Day Plan on VayuMitra AI!\n\n` +
      `${userName} shared a live VayuMitra AI Air & Fog Report:\n` +
      `Location: ${city} | US AQI: ${aqi} | PM2.5: ${pm25} µg/m³\n` +
      `Safe Window: ${safe.safeSlot} | Passive Lung-Load: ${lung.now} -> ${lung.after} cig/day\n\n` +
      `Visit VayuMitra AI (free, no login needed): ${url}`;
  });

  readonly tickerText = computed(() => {
    const snap = this.aqiSnapshot();
    const lang = this.uiLang();
    if (!snap) {
      return lang === 'HI'
        ? 'लाइव कोहरा और प्रदूषण ट्रैकर: कोई भी शहर चुनें या GPS का उपयोग करें।'
        : 'Live Fog & Pollution Tracker: Enter any Indian city, town, or tap GPS location.';
    }
    const highFog = snap.humidityPercent >= 70 && snap.windSpeedKmh < 6;
    if (lang === 'HI') {
      const fogNote = highFog ? 'घना कोहरा / धुंध सक्रिय' : 'हवा का बहाव सामान्य';
      return `${snap.city}${snap.country ? ', ' + snap.country : ''} — US AQI ${snap.usAqi} · PM2.5 ${snap.pm25} µg/m³ · नमी ${snap.humidityPercent}% · हवा ${snap.windSpeedKmh} km/h · ${fogNote}`;
    }
    const fogNote = highFog ? 'Dense Fog / Stagnant Smog Active' : 'Moderate Wind Dispersion';
    return `${snap.city}${snap.country ? ', ' + snap.country : ''} — US AQI ${snap.usAqi} (${snap.severity.replace('_', ' ')}) · PM2.5 ${snap.pm25} µg/m³ · PM10 ${snap.pm10} · Humidity ${snap.humidityPercent}% · Wind ${snap.windSpeedKmh} km/h · ${fogNote}`;
  });

  ngOnInit(): void {
    this.initLanguagePreference();
    this.loadSavedUser();
    this.clockTimer = setInterval(() => this.nowTime.set(new Date()), 30000);
    this.storyTimer = setInterval(() => this.nextStory(), 5500);
    if (typeof window !== 'undefined' && window.location.search.includes('verified=1')) {
      this.showAuthModal.set(true);
      this.authMode.set('LOGIN');
      this.verificationState.set('VERIFIED');
      this.authStatusMessage.set('Email verified successfully! Please log in with your email and password.');
    } else if (!this.showLangModal()) {
      this.maybeStartOnboarding();
    }
    void this.trackVisitor();
    void this.loadInitialLocation();
  }

  ngOnDestroy(): void {
    if (this.clockTimer) {
      clearInterval(this.clockTimer);
    }
    if (this.storyTimer) {
      clearInterval(this.storyTimer);
    }
    if (this.visitorAnimFrame !== null) {
      cancelAnimationFrame(this.visitorAnimFrame);
    }
    this.stopVerificationPolling();
    this.stopAudioBrief();
  }

  selectInitialLanguage(lang: Language): void {
    this.uiLang.set(lang);
    this.showLangModal.set(false);
    if (!this.audioSpeaking()) {
      this.audioBriefLang.set(lang);
    }
    try {
      localStorage.setItem(AppComponent.LANG_STORAGE_KEY, lang);
    } catch {
      // Ignore storage errors in restricted browsing modes.
    }
    this.maybeStartOnboarding();
  }

  private maybeStartOnboarding(): void {
    try {
      if (localStorage.getItem(AppComponent.ONBOARDING_STORAGE_KEY) === '1') {
        return;
      }
    } catch {
      return;
    }
    this.onboardingStep.set(1);
    this.showOnboardingModal.set(true);
  }

  nextOnboardingStep(): void {
    const step = this.onboardingStep();
    if (step < 3) {
      this.onboardingStep.set((step + 1) as 1 | 2 | 3);
    } else {
      this.dismissOnboarding();
    }
  }

  prevOnboardingStep(): void {
    const step = this.onboardingStep();
    if (step > 1) {
      this.onboardingStep.set((step - 1) as 1 | 2 | 3);
    }
  }

  dismissOnboarding(): void {
    this.showOnboardingModal.set(false);
    try {
      localStorage.setItem(AppComponent.ONBOARDING_STORAGE_KEY, '1');
    } catch {
      // Ignore storage errors.
    }
  }

  replayOnboarding(): void {
    this.onboardingStep.set(1);
    this.showOnboardingModal.set(true);
  }

  prevStory(): void {
    const len = this.storySlides().length;
    this.activeStoryIndex.update((i) => (i - 1 + len) % len);
  }

  nextStory(): void {
    const len = this.storySlides().length;
    this.activeStoryIndex.update((i) => (i + 1) % len);
  }

  openShareModal(): void {
    if (!this.loggedInUser()) {
      this.pendingShareAfterLogin = true;
      this.showAuthModal.set(true);
      this.toast.add({
        severity: 'info',
        summary: 'Login Required to Share',
        detail: 'Please Sign Up / Login first to share personalized air alerts.',
      });
      return;
    }
    this.showShareModal.set(true);
  }

  async submitAuth(): Promise<void> {
    if (this.authForm.invalid) {
      this.authForm.markAllAsTouched();
      return;
    }
    const mode = this.authMode();
    const { name, email, password, confirmPassword, agreeTerms } = this.authForm.getRawValue();
    if (mode === 'SIGNUP') {
      if (name.trim().length < 2) {
        this.authStatusMessage.set('Please enter your full name (at least 2 characters).');
        return;
      }
      if (password !== confirmPassword) {
        this.authStatusMessage.set('Password and Confirm Password do not match.');
        return;
      }
      if (!agreeTerms) {
        this.authStatusMessage.set('Please agree to the Terms & Conditions and Privacy Policy.');
        return;
      }
    }

    this.authLoading.set(true);
    this.authStatusMessage.set(null);
    this.pendingVerificationLink.set(null);

    try {
      if (mode === 'SIGNUP') {
        const res = await firstValueFrom(this.api.signup({ name: name.trim(), email: email.trim(), password }));
        this.authStatusMessage.set(res.message);
        if (res.verificationLink) {
          this.pendingVerificationLink.set(res.verificationLink);
        }
        this.pendingVerifyEmail = email.trim().toLowerCase();
        this.pendingVerifyPassword = password;
        this.authForm.patchValue({ password: '', confirmPassword: '' });
        this.authMode.set('LOGIN');
        this.verificationState.set('PENDING');
        this.startVerificationPolling();
        this.toast.add({
          severity: 'info',
          summary: 'Verification Email Sent',
          detail: `Check ${this.pendingVerifyEmail} and click the verification link.`,
        });
      } else {
        const res = await firstValueFrom(this.api.login({ email: email.trim(), password }));
        this.completeAuthenticatedLogin(res, email);
      }
    } catch (err: unknown) {
      const msg = this.extractErrorMessage(err, 'Authentication failed.');
      this.authStatusMessage.set(msg);
      this.toast.add({ severity: 'error', summary: 'Auth Error', detail: msg });
    } finally {
      this.authLoading.set(false);
    }
  }

  private completeAuthenticatedLogin(
    res: { uid: string; email: string; name: string; idToken: string },
    fallbackEmail: string
  ): void {
    this.stopVerificationPolling();
    this.verificationState.set('IDLE');
    this.pendingVerifyPassword = '';
    const user = {
      uid: res.uid,
      name: res.name || (res.email || fallbackEmail).split('@')[0] || 'VayuMitra User',
      email: res.email || fallbackEmail,
      idToken: res.idToken,
    };
    this.loggedInUser.set(user);
    this.showAuthModal.set(false);
    try {
      localStorage.setItem(AppComponent.USER_STORAGE_KEY, JSON.stringify(user));
    } catch {
      // Ignore storage errors.
    }
    this.toast.add({
      severity: 'success',
      summary: `Welcome, ${user.name}!`,
      detail: 'Account verified. Full VayuMitra features unlocked.',
    });
    if (this.pendingShareAfterLogin) {
      this.pendingShareAfterLogin = false;
      this.showShareModal.set(true);
    } else {
      this.activeView.set('DASHBOARD');
    }
  }

  async resendVerificationEmail(): Promise<void> {
    const email = this.authForm.controls.email.value.trim();
    if (!email) {
      return;
    }
    try {
      const res = await firstValueFrom(this.api.resendVerification(email));
      this.authStatusMessage.set(res.message);
      if (res.verificationLink) {
        this.pendingVerificationLink.set(res.verificationLink);
      }
      this.toast.add({ severity: 'info', summary: 'Verification Ready', detail: res.message });
    } catch (err: unknown) {
      const msg = this.extractErrorMessage(err, 'Unable to resend verification link.');
      this.toast.add({ severity: 'error', summary: 'Resend Failed', detail: msg });
    }
  }

  switchAuthMode(mode: 'LOGIN' | 'SIGNUP'): void {
    this.authMode.set(mode);
    this.authStatusMessage.set(null);
    this.pendingVerificationLink.set(null);
    if (mode === 'SIGNUP') {
      this.stopVerificationPolling();
      this.verificationState.set('IDLE');
    }
    this.showPassword.set(false);
    this.showConfirmPassword.set(false);
  }

  closeAuthModal(): void {
    this.showAuthModal.set(false);
    this.stopVerificationPolling();
  }

  async checkVerificationNow(): Promise<void> {
    const email = (this.pendingVerifyEmail || this.authForm.controls.email.value).trim().toLowerCase();
    const password = this.pendingVerifyPassword || this.authForm.controls.password.value;
    if (!email) {
      return;
    }
    try {
      const res = await firstValueFrom(this.api.checkVerificationStatus({ email, password }));
      if (res.emailVerified) {
        this.stopVerificationPolling();
        this.pendingVerifyPassword = '';
        this.verificationState.set('VERIFIED');
        this.authStatusMessage.set('Email verified successfully! Please log in with your email and password.');
        this.toast.add({
          severity: 'success',
          summary: 'Email Verified!',
          detail: 'Verification complete. Please log in with your email and password.',
        });
      }
    } catch {
      // Continue polling silently until verified or stopped.
    }
  }

  private startVerificationPolling(): void {
    this.stopVerificationPolling();
    let ticks = 0;
    this.verificationPollHandle = setInterval(() => {
      ticks += 1;
      if (ticks > 75 || this.verificationState() !== 'PENDING') {
        this.stopVerificationPolling();
        return;
      }
      void this.checkVerificationNow();
    }, 4000);
  }

  private stopVerificationPolling(): void {
    if (this.verificationPollHandle !== null) {
      clearInterval(this.verificationPollHandle);
      this.verificationPollHandle = null;
    }
  }

  async onSocialProvider(provider: 'Google' | 'Microsoft'): Promise<void> {
    if (provider !== 'Google') {
      return;
    }
    this.authLoading.set(true);
    this.authStatusMessage.set(null);
    try {
      const cfg = await firstValueFrom(this.api.getFirebaseConfig());
      if (!cfg.apiKey || !cfg.projectId) {
        throw new Error('Firebase Web API Key or Project ID is not configured on the server.');
      }
      const app = getApps().length > 0 ? getApps()[0] : initializeApp(cfg);
      const auth = getAuth(app);
      const googleProvider = new GoogleAuthProvider();
      googleProvider.setCustomParameters({ prompt: 'select_account' });
      const credential = await signInWithPopup(auth, googleProvider);
      const idToken = await credential.user.getIdToken();
      const res = await firstValueFrom(this.api.login({ idToken }));
      this.completeAuthenticatedLogin(res, credential.user.email ?? '');
    } catch (err: unknown) {
      const code = typeof err === 'object' && err !== null && 'code' in err ? String((err as { code: unknown }).code) : '';
      let msg = this.extractErrorMessage(err, 'Google Sign-In failed.');
      if (code === 'auth/popup-closed-by-user' || code === 'auth/cancelled-popup-request') {
        msg = 'Google Sign-In popup was closed before completing login.';
      } else if (code === 'auth/popup-blocked') {
        msg = 'Browser blocked the Google Sign-In popup. Please allow popups for this site and try again.';
      } else if (code === 'auth/unauthorized-domain') {
        msg = 'This domain is not authorized in Firebase Console -> Authentication -> Settings -> Authorized domains.';
      } else if (code === 'auth/operation-not-allowed') {
        msg = 'Enable Google provider in Firebase Console -> Authentication -> Sign-in method.';
      }
      this.authStatusMessage.set(msg);
      this.toast.add({ severity: 'error', summary: 'Google Sign-In', detail: msg });
    } finally {
      this.authLoading.set(false);
    }
  }

  onForgotPassword(): void {
    const email = this.authForm.controls.email.value.trim();
    this.toast.add({
      severity: 'info',
      summary: 'Password Reset',
      detail: email
        ? `Use Firebase password reset or check ${email} for your account verification email.`
        : 'Enter your email address first to reset your password or resend verification.',
    });
  }

  goHome(): void {
    this.showAuthModal.set(false);
    this.stopVerificationPolling();
    this.activeView.set('HOME');
  }

  openPlanBuilder(): void {
    this.showAuthModal.set(false);
    const currentCity = this.aqiSnapshot()?.city;
    if (currentCity) {
      this.planCity.set(currentCity);
    }
    this.activeView.set('PLAN_BUILDER');
  }

  openCleanRoute(presetMode?: CleanRouteMode): void {
    this.showAuthModal.set(false);
    if (presetMode) {
      this.cleanRouteMode.set(presetMode);
    }
    const snap = this.aqiSnapshot();
    if (snap && !this.cleanRouteResult()) {
      this.cleanRouteFromQuery.set(`${snap.city}${snap.country ? ', ' + snap.country : ''}`);
      this.cleanRouteFromLat.set(snap.lat);
      this.cleanRouteFromLon.set(snap.lon);
      if (snap.city.toLowerCase().includes('delhi')) {
        this.cleanRouteToQuery.set('Connaught Place, New Delhi');
        this.cleanRouteToLat.set(28.6315);
        this.cleanRouteToLon.set(77.2167);
      } else {
        this.cleanRouteToQuery.set(`${snap.city} Central Corridor`);
        this.cleanRouteToLat.set(Number((snap.lat + 0.024).toFixed(4)));
        this.cleanRouteToLon.set(Number((snap.lon + 0.028).toFixed(4)));
      }
    }
    this.activeView.set('CLEAN_ROUTE');
    if (typeof window !== 'undefined') {
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
    void this.findCleanestRoute();
  }

  setCleanRouteMode(mode: CleanRouteMode): void {
    this.cleanRouteMode.set(mode);
    if (this.activeView() === 'CLEAN_ROUTE') {
      void this.findCleanestRoute();
    }
  }

  async findCleanestRoute(): Promise<void> {
    this.cleanRouteLoading.set(true);
    this.cleanRouteError.set(null);
    try {
      const res = await firstValueFrom(
        this.api.findCleanestRoute({
          fromLat: this.cleanRouteFromLat(),
          fromLon: this.cleanRouteFromLon(),
          fromLabel: this.cleanRouteFromQuery().trim() || 'Origin',
          toLat: this.cleanRouteToLat(),
          toLon: this.cleanRouteToLon(),
          toLabel: this.cleanRouteToQuery().trim() || 'Destination',
          mode: this.cleanRouteMode(),
        })
      );
      this.cleanRouteResult.set(res);
      this.selectedCleanRouteId.set(res.cleanestRoute.id);
    } catch (err: unknown) {
      const msg = this.extractErrorMessage(err, 'Unable to compute route comparison right now.');
      this.cleanRouteError.set(msg);
      this.toast.add({ severity: 'error', summary: 'Route Lookup Failed', detail: msg });
    } finally {
      this.cleanRouteLoading.set(false);
    }
  }

  useCurrentLocationForRoute(): void {
    if (typeof window !== 'undefined' && !window.isSecureContext) {
      this.toast.add({
        severity: 'info',
        summary: 'HTTPS Required for Mobile GPS',
        detail: 'Mobile browsers require HTTPS for GPS. Please type your starting location in From.',
      });
      return;
    }
    if (typeof navigator === 'undefined' || !('geolocation' in navigator)) {
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        this.cleanRouteFromLat.set(pos.coords.latitude);
        this.cleanRouteFromLon.set(pos.coords.longitude);
        this.cleanRouteFromQuery.set('Current GPS Location');
        void this.findCleanestRoute();
      },
      () => {
        this.toast.add({
          severity: 'warn',
          summary: 'Location Unavailable',
          detail: 'Please type your starting point in the From box.',
        });
      },
      { enableHighAccuracy: false, timeout: 8000 }
    );
  }

  selectCleanRoute(routeId: string): void {
    this.selectedCleanRouteId.set(routeId);
  }

  focusCleanRouteMap(): void {
    if (typeof document !== 'undefined') {
      document.getElementById('clean-route-map-panel')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }
  }

  routeGaugeDeg(ug: number): number {
    const ratio = Math.min(1, Math.max(0, ug / 80));
    return -90 + ratio * 180;
  }

  openVerifiedDashboard(): void {
    if (!this.loggedInUser()) {
      this.showAuthModal.set(true);
      this.toast.add({
        severity: 'info',
        summary: 'Verified Account Required',
        detail: 'Sign in with your verified email to unlock your personal Home Setup & Streak Dashboard.',
      });
      return;
    }
    this.showAuthModal.set(false);
    this.activeView.set('DASHBOARD');
  }

  async onPlanCityChange(city: string): Promise<void> {
    this.planCity.set(city);
    this.cityControl.setValue(city);
    await this.checkCity();
  }

  onLocationQueryInput(query: string, field: 'HOME' | 'PLAN' | 'SIGNUP' | 'ROUTE_FROM' | 'ROUTE_TO'): void {
    if (field === 'PLAN') {
      this.planCity.set(query);
    } else if (field === 'ROUTE_FROM') {
      this.cleanRouteFromQuery.set(query);
    } else if (field === 'ROUTE_TO') {
      this.cleanRouteToQuery.set(query);
    }
    this.activeLocationField.set(field);
    if (this.locSearchTimer) {
      clearTimeout(this.locSearchTimer);
    }
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      this.locationSuggestions.set([]);
      return;
    }
    this.locSearchTimer = setTimeout(() => {
      void this.fetchLocationSuggestions(trimmed);
    }, 260);
  }

  private async fetchLocationSuggestions(query: string): Promise<void> {
    try {
      const results = await firstValueFrom(this.api.searchLocations(query));
      this.locationSuggestions.set(results);
    } catch {
      this.locationSuggestions.set([]);
    }
  }

  async selectLocationSuggestion(
    s: LocationSuggestion,
    field: 'HOME' | 'PLAN' | 'SIGNUP' | 'ROUTE_FROM' | 'ROUTE_TO'
  ): Promise<void> {
    this.locationSuggestions.set([]);
    this.activeLocationField.set(null);

    if (field === 'ROUTE_FROM') {
      this.cleanRouteFromQuery.set(s.label);
      this.cleanRouteFromLat.set(s.lat);
      this.cleanRouteFromLon.set(s.lon);
      void this.findCleanestRoute();
      return;
    }

    if (field === 'ROUTE_TO') {
      this.cleanRouteToQuery.set(s.label);
      this.cleanRouteToLat.set(s.lat);
      this.cleanRouteToLon.set(s.lon);
      void this.findCleanestRoute();
      return;
    }

    if (field === 'SIGNUP') {
      this.authForm.controls.cityState.setValue(s.label);
      return;
    }

    if (field === 'PLAN') {
      this.planCity.set(s.label);
    }
    this.cityControl.setValue(s.name);
    this.aqiLoading.set(true);
    try {
      const snap = await firstValueFrom(this.api.getAqiByCoords(s.lat, s.lon));
      this.aqiSnapshot.set({ ...snap, city: s.label });
      this.saveLastLocation({ mode: 'COORDS', lat: s.lat, lon: s.lon, label: s.label });
    } catch {
      await this.checkCity();
    } finally {
      this.aqiLoading.set(false);
    }
  }

  closeLocationDropdownSoon(): void {
    setTimeout(() => {
      this.activeLocationField.set(null);
    }, 200);
  }

  generateMyPlan(): void {
    const snap = this.aqiSnapshot();
    this.toast.add({
      severity: 'success',
      summary: '7-Day Plan Ready',
      detail: `Updated personalized plan for ${snap?.city ?? this.planCity()} (~${this.planBenefitPercent()}% less airborne risk).`,
    });
  }

  downloadPlanSummary(): void {
    const r = this.detailedPlanReport();
    const citySlug = r.city.replace(/[^a-zA-Z0-9]+/g, '-').replace(/^-|-$/g, '') || 'Location';

    const doc = new jsPDF({ unit: 'pt', format: 'a4' });
    const drawHeader = (pageLabel: string) => {
      doc.setFillColor(23, 76, 58);
      doc.rect(0, 0, 595, 76, 'F');
      doc.setTextColor(255, 255, 255);
      doc.setFont('helvetica', 'bold');
      doc.setFontSize(18);
      doc.text('VayuMitra AI — 7-Day Personalized Air Protection Plan', 36, 34);
      doc.setFont('helvetica', 'normal');
      doc.setFontSize(10);
      doc.text(`Location: ${r.city}  |  Live US AQI: ${r.aqi} (${r.severity})  |  ${pageLabel}`, 36, 56);
    };

    // --- PAGE 1 ---
    drawHeader('Page 1 of 2');

    doc.setTextColor(30, 43, 36);
    doc.setFillColor(244, 240, 228);
    doc.roundedRect(36, 94, 523, 78, 8, 8, 'F');
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(12);
    doc.text('1. Live Atmospheric & Exposure Telemetry', 48, 114);
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(10);
    doc.text(`PM2.5: ${r.pm25} ug/m3   |   PM10: ${r.pm10} ug/m3   |   Humidity: ${r.humidity}%   |   Wind: ${r.wind} km/h`, 48, 133);
    doc.text(`Fog / Inversion Status: ${r.fogRisk}`, 48, 150, { maxWidth: 498 });
    doc.text(`Passive Lung-Load: ${r.lungNow} cigarettes/day -> Drops to ${r.lungAfter} cigarettes/day with active plan`, 48, 165);

    doc.setFont('helvetica', 'bold');
    doc.setFontSize(12);
    doc.text('2. Household Profile & Tailored Guidance', 36, 196);
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(10);
    let y = 214;
    for (const note of r.householdNotes) {
      const lines = doc.splitTextToSize(`• ${note}`, 510);
      doc.text(lines, 44, y);
      y += lines.length * 14 + 4;
    }

    y += 8;
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(12);
    doc.text('3. Daily Hourly Protection Schedule', 36, y);
    y += 18;
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(10);
    const sched = [
      `• 6 AM – 12 PM: Morning inversion peak — keep home sealed, avoid outdoor exercise.`,
      `• ${r.safeSlot}: Cleanest dispersion window — open windows briefly if outdoor AQI dips.`,
      `• 5 PM – 11 PM: Evening smog build-up — stay indoors, run purifier & kitchen exhaust.`,
      `• 11 PM – 6 AM: Sleep protection — keep bedroom closed and filtration running quietly.`,
    ];
    for (const sLine of sched) {
      const lines = doc.splitTextToSize(sLine, 510);
      doc.text(lines, 44, y);
      y += lines.length * 14 + 3;
    }

    y += 10;
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(12);
    doc.text('4. Core Daily Actions', 36, y);
    y += 18;
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(10);
    const coreActions = [
      '1. Wet Mopping: Trap settled PM2.5 dust daily without dry sweeping.',
      '2. Kitchen Exhaust ON: Vent cooking and tadka smoke immediately.',
      '3. N95 Mask: Wear fitted N95 outdoors whenever AQI exceeds 150.',
      '4. Indoor Plants & Budget Filter: Pair green cover with HEPA or ₹1,500 DIY box-fan filter.',
    ];
    for (const aLine of coreActions) {
      doc.text(aLine, 44, y);
      y += 16;
    }

    const metricY = Math.max(y + 12, 680);
    doc.setFillColor(228, 239, 226);
    doc.roundedRect(36, metricY, 250, 58, 8, 8, 'F');
    doc.setFillColor(245, 238, 216);
    doc.roundedRect(309, metricY, 250, 58, 8, 8, 'F');
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(10);
    doc.setTextColor(30, 43, 36);
    doc.text('Projected Health Benefit', 50, metricY + 20);
    doc.setFontSize(14);
    doc.setTextColor(23, 76, 58);
    doc.text(`~ ${r.benefitPct}% Less Airborne Risk`, 50, metricY + 42);
    doc.setFontSize(10);
    doc.setTextColor(30, 43, 36);
    doc.text('Estimated Monthly Savings', 323, metricY + 20);
    doc.setFontSize(13);
    doc.setTextColor(23, 76, 58);
    doc.text(r.savingsText, 323, metricY + 42);

    // --- PAGE 2 ---
    doc.addPage();
    drawHeader('Page 2 of 2');

    doc.setTextColor(30, 43, 36);
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(12);
    doc.text('5. 7-Day Action Roadmap', 36, 102);
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(10);
    let y2 = 122;
    for (const item of r.sevenDayRoadmap) {
      doc.setFont('helvetica', 'bold');
      doc.text(`${item.day} — ${item.title}:`, 44, y2);
      doc.setFont('helvetica', 'normal');
      const dLines = doc.splitTextToSize(item.detail, 505);
      doc.text(dLines, 52, y2 + 14);
      y2 += 14 + dLines.length * 13 + 8;
    }

    y2 += 6;
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(12);
    doc.text('6. Room-by-Room Protection Guide', 36, y2);
    y2 += 18;
    doc.setFontSize(10);
    for (const rm of r.roomGuidance) {
      doc.setFont('helvetica', 'bold');
      doc.text(`• ${rm.room}:`, 44, y2);
      doc.setFont('helvetica', 'normal');
      const rLines = doc.splitTextToSize(rm.tip, 500);
      doc.text(rLines, 54, y2 + 14);
      y2 += 14 + rLines.length * 13 + 6;
    }

    y2 += 6;
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(12);
    doc.text('7. Medical & Emergency Red-Flag Triggers', 36, y2);
    y2 += 18;
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(10);
    for (const rf of r.redFlags) {
      const rfLines = doc.splitTextToSize(`• ${rf}`, 510);
      doc.text(rfLines, 44, y2);
      y2 += rfLines.length * 13 + 4;
    }

    // Thanks & Revisiting Greeting Footer
    doc.setFillColor(23, 76, 58);
    doc.roundedRect(36, 742, 523, 66, 8, 8, 'F');
    doc.setTextColor(255, 255, 255);
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(11);
    doc.text('Thank You for Choosing VayuMitra AI!', 50, 762);
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(9.5);
    const thanksLines = doc.splitTextToSize(r.thanksFooter, 495);
    doc.text(thanksLines, 50, 778);

    doc.save(`VayuMitra-7Day-Plan-${citySlug}.pdf`);
    this.toast.add({
      severity: 'success',
      summary: '2-Page PDF Downloaded',
      detail: `Saved VayuMitra-7Day-Plan-${citySlug}.pdf`,
    });
  }

  logoutUser(): void {
    this.loggedInUser.set(null);
    this.showShareModal.set(false);
    if (this.activeView() === 'DASHBOARD') {
      this.activeView.set('HOME');
    }
    try {
      localStorage.removeItem(AppComponent.USER_STORAGE_KEY);
    } catch {
      // Ignore storage errors.
    }
    this.toast.add({ severity: 'info', summary: 'Signed Out', detail: 'Switched back to Guest mode.' });
  }

  async shareToPlatform(platform: SocialPlatform): Promise<void> {
    const message = this.formattedShareTemplate();
    const url = typeof window !== 'undefined' ? window.location.origin : 'https://vayumitra.in';

    try {
      await navigator.clipboard.writeText(message);
    } catch {
      // Clipboard optional when opening direct share URL.
    }

    switch (platform) {
      case 'whatsapp':
        window.open(`https://wa.me/?text=${encodeURIComponent(message)}`, '_blank', 'noopener,noreferrer');
        break;
      case 'twitter':
        window.open(`https://twitter.com/intent/tweet?text=${encodeURIComponent(message)}`, '_blank', 'noopener,noreferrer');
        break;
      case 'facebook':
        window.open(
          `https://www.facebook.com/sharer/sharer.php?u=${encodeURIComponent(url)}&quote=${encodeURIComponent(message)}`,
          '_blank',
          'noopener,noreferrer'
        );
        break;
      case 'instagram':
        this.toast.add({
          severity: 'success',
          summary: 'Ready for Instagram',
          detail: 'Formatted Air Alert copied! Paste it into your Instagram Story or Post.',
        });
        window.open('https://www.instagram.com/', '_blank', 'noopener,noreferrer');
        break;
      case 'snapchat':
        this.toast.add({
          severity: 'success',
          summary: 'Ready for Snapchat',
          detail: 'Formatted Air Alert copied! Paste it into your Snap.',
        });
        window.open('https://www.snapchat.com/', '_blank', 'noopener,noreferrer');
        break;
    }
  }

  private async loadInitialLocation(): Promise<void> {
    try {
      const raw = localStorage.getItem(AppComponent.LAST_LOC_STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as
          | { mode: 'CITY'; city: string }
          | { mode: 'COORDS'; lat: number; lon: number; label: string };
        if (parsed.mode === 'COORDS' && typeof parsed.lat === 'number' && typeof parsed.lon === 'number') {
          this.cityControl.setValue(parsed.label);
          this.planCity.set(parsed.label);
          this.aqiLoading.set(true);
          try {
            const snap = await firstValueFrom(this.api.getAqiByCoords(parsed.lat, parsed.lon));
            this.aqiSnapshot.set({ ...snap, city: parsed.label || snap.city });
            return;
          } finally {
            this.aqiLoading.set(false);
          }
        }
        if (parsed.mode === 'CITY' && parsed.city) {
          this.cityControl.setValue(parsed.city);
          this.planCity.set(parsed.city);
        }
      }
    } catch {
      // Fallback to default Delhi.
    }
    await this.checkCity();
  }

  private saveLastLocation(
    loc: { mode: 'CITY'; city: string } | { mode: 'COORDS'; lat: number; lon: number; label: string }
  ): void {
    try {
      localStorage.setItem(AppComponent.LAST_LOC_STORAGE_KEY, JSON.stringify(loc));
    } catch {
      // Ignore storage errors.
    }
  }

  async checkCity(): Promise<void> {
    if (this.cityControl.invalid) {
      this.cityControl.markAsTouched();
      return;
    }
    this.aqiLoading.set(true);
    this.aqiError.set(null);
    try {
      const query = this.cityControl.value.trim();
      const snapshot = await firstValueFrom(this.api.getCityAqi(query));
      this.aqiSnapshot.set(snapshot);
      if (typeof snapshot.lat === 'number' && typeof snapshot.lon === 'number') {
        this.saveLastLocation({
          mode: 'COORDS',
          lat: snapshot.lat,
          lon: snapshot.lon,
          label: snapshot.city || query,
        });
      } else {
        this.saveLastLocation({ mode: 'CITY', city: query });
      }
    } catch (err: unknown) {
      const msg = this.extractErrorMessage(err, 'Unable to load city AQI right now.');
      this.aqiSnapshot.set(null);
      this.aqiError.set(msg);
      this.toast.add({ severity: 'error', summary: 'City Lookup Failed', detail: msg });
    } finally {
      this.aqiLoading.set(false);
    }
  }

  useCurrentLocation(): void {
    if (typeof window !== 'undefined' && !window.isSecureContext) {
      const msg =
        'Mobile browsers block GPS on HTTP IP addresses (requires HTTPS on Render). Please type your city, town, or village in the search box!';
      this.aqiError.set(msg);
      this.toast.add({ severity: 'info', summary: 'HTTPS Required for Mobile GPS', detail: msg });
      if (typeof document !== 'undefined') {
        document.getElementById('city-input')?.focus();
      }
      return;
    }
    if (typeof navigator === 'undefined' || !('geolocation' in navigator)) {
      const msg = 'Geolocation is not supported by your browser.';
      this.aqiError.set(msg);
      this.toast.add({ severity: 'warn', summary: 'Location Unavailable', detail: msg });
      return;
    }
    this.locating.set(true);
    this.aqiLoading.set(true);
    this.aqiError.set(null);

    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        try {
          const snapshot = await firstValueFrom(
            this.api.getAqiByCoords(pos.coords.latitude, pos.coords.longitude)
          );
          this.aqiSnapshot.set(snapshot);
          this.cityControl.setValue(snapshot.city);
          this.planCity.set(snapshot.city);
          this.saveLastLocation({
            mode: 'COORDS',
            lat: pos.coords.latitude,
            lon: pos.coords.longitude,
            label: snapshot.city,
          });
          this.toast.add({
            severity: 'success',
            summary: 'Location Detected',
            detail: `Live US AQI ${snapshot.usAqi} (${snapshot.severity.replace('_', ' ')})`,
          });
        } catch (err: unknown) {
          const msg = this.extractErrorMessage(err, 'Unable to fetch AQI for your location.');
          this.aqiError.set(msg);
          this.toast.add({ severity: 'error', summary: 'Location AQI Failed', detail: msg });
        } finally {
          this.locating.set(false);
          this.aqiLoading.set(false);
        }
      },
      (geoErr) => {
        const message =
          geoErr.code === 1
            ? 'Location permission denied. Please allow location access or enter your city.'
            : geoErr.code === 3
              ? 'Location request timed out. Please enter your city manually.'
              : 'Unable to determine your current location. Please enter your city.';
        this.aqiError.set(message);
        this.toast.add({ severity: 'warn', summary: 'Location Access', detail: message });
        this.locating.set(false);
        this.aqiLoading.set(false);
      },
      { enableHighAccuracy: false, timeout: 10000, maximumAge: 300000 }
    );
  }

  toggleAudioBrief(): void {
    if (this.audioSpeaking()) {
      this.stopAudioBrief();
      return;
    }
    this.speakBrief();
  }

  setAudioBriefLang(rawLang: string): void {
    const lang = (this.audioLanguages.some((l) => l.code === rawLang) ? rawLang : 'EN') as AudioLanguageCode;
    this.audioBriefLang.set(lang);
    if (this.audioSpeaking()) {
      this.stopAudioBrief();
      this.speakBrief();
    }
  }

  buildAudioBriefText(lang: AudioLanguageCode): string {
    return buildAudioBriefMessage(lang, this.aqiSnapshot(), null);
  }

  splitIntoCaptionChunks(text: string, wordsPerChunk = 5): string[] {
    const words = text.trim().split(/\s+/).filter(Boolean);
    const chunks: string[] = [];
    for (let i = 0; i < words.length; i += wordsPerChunk) {
      chunks.push(words.slice(i, i + wordsPerChunk).join(' '));
    }
    return chunks;
  }

  stopAudioBrief(): void {
    this.audioSessionId++;
    if (this.captionTimer) {
      clearInterval(this.captionTimer);
      this.captionTimer = null;
    }
    if (this.captionSafetyTimer) {
      clearTimeout(this.captionSafetyTimer);
      this.captionSafetyTimer = null;
    }
    if (this.currentAudio) {
      this.currentAudio.ontimeupdate = null;
      this.currentAudio.onended = null;
      this.currentAudio.onerror = null;
      this.currentAudio.pause();
      this.currentAudio.currentTime = 0;
      this.currentAudio = null;
    }
    if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
      window.speechSynthesis.cancel();
    }
    this.audioSpeaking.set(false);
    this.activeCaption.set(null);
  }

  severityClass(sev: Severity): string {
    return `sev-${sev.toLowerCase().replace('_', '-')}`;
  }

  private async trackVisitor(): Promise<void> {
    try {
      const res = await firstValueFrom(this.api.recordVisitorHit());
      this.totalVisitors.set(res.totalVisitors);
      this.animateVisitorCount(res.totalVisitors);
    } catch {
      // Keep 0 if offline.
    }
  }

  private animateVisitorCount(target: number): void {
    const start = 0;
    const duration = 700;
    const startTime = performance.now();
    const step = (now: number) => {
      const progress = Math.min(1, (now - startTime) / duration);
      const eased = 1 - Math.pow(1 - progress, 3);
      this.displayedVisitors.set(Math.round(start + (target - start) * eased));
      if (progress < 1) {
        this.visitorAnimFrame = requestAnimationFrame(step);
      }
    };
    this.visitorAnimFrame = requestAnimationFrame(step);
  }

  private setCaptionChunk(chunk: string): void {
    if (this.activeCaption() !== chunk) {
      this.activeCaption.set(chunk);
      this.captionKey.update((k) => k + 1);
    }
  }

  private speakBrief(): void {
    const lang = this.audioBriefLang();
    const text = this.buildAudioBriefText(lang);
    const chunks = this.splitIntoCaptionChunks(text, 5);
    this.stopAudioBrief();

    const sessionId = ++this.audioSessionId;
    const ttsUrl = `/api/tools/tts?lang=${encodeURIComponent(lang.toLowerCase())}&text=${encodeURIComponent(text)}`;
    const audio = new Audio(ttsUrl);
    audio.playbackRate = 1.15;
    audio.preservesPitch = true;
    this.currentAudio = audio;
    this.audioSpeaking.set(true);

    if (chunks.length > 0) {
      this.setCaptionChunk(chunks[0]);
      this.captionSafetyTimer = setTimeout(() => {
        if (this.audioSessionId === sessionId) {
          this.stopAudioBrief();
        }
      }, Math.max(12000, chunks.length * 3500));
    }

    audio.ontimeupdate = () => {
      if (this.audioSessionId !== sessionId) {
        return;
      }
      if (audio.duration > 0 && chunks.length > 0) {
        const progress = Math.min(0.999, audio.currentTime / audio.duration);
        const idx = Math.floor(progress * chunks.length);
        this.setCaptionChunk(chunks[idx]);
      }
    };
    audio.onended = () => {
      if (this.audioSessionId === sessionId) {
        this.stopAudioBrief();
      }
    };
    audio.onerror = () => {
      if (this.audioSessionId === sessionId) {
        this.currentAudio = null;
        this.fallbackSpeechSynthesis(lang, text, chunks, sessionId);
      }
    };

    void audio.play().catch(() => {
      if (this.audioSessionId === sessionId) {
        this.currentAudio = null;
        this.fallbackSpeechSynthesis(lang, text, chunks, sessionId);
      }
    });
  }

  private fallbackSpeechSynthesis(
    lang: AudioLanguageCode,
    text: string,
    chunks: string[],
    sessionId: number
  ): void {
    if (this.audioSessionId !== sessionId) {
      return;
    }
    if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
      this.stopAudioBrief();
      this.toast.add({ severity: 'warn', summary: 'Audio Unavailable', detail: 'Speech synthesis is not supported in this browser.' });
      return;
    }
    const targetBcp47 = getSpeechLangCode(lang);
    const prefix = targetBcp47.split('-')[0].toLowerCase();
    const voices = window.speechSynthesis.getVoices();
    const scoreVoice = (v: SpeechSynthesisVoice): number => {
      const n = v.name.toLowerCase();
      let s = 0;
      if (v.lang.toLowerCase() === targetBcp47.toLowerCase()) s += 20;
      else if (v.lang.toLowerCase().startsWith(prefix)) s += 10;
      if (n.includes('natural') || n.includes('neural') || n.includes('online')) s += 30;
      if (n.includes('google')) s += 20;
      if (n.includes('india') || n.includes('heera') || n.includes('neerja') || n.includes('swara')) s += 8;
      return s;
    };
    const candidates = voices.filter(
      (v) => v.lang.toLowerCase() === targetBcp47.toLowerCase() || v.lang.toLowerCase().startsWith(prefix)
    );
    const matchedVoice = candidates.sort((a, b) => scoreVoice(b) - scoreVoice(a))[0];

    if (!matchedVoice && lang !== 'EN') {
      this.stopAudioBrief();
      this.toast.add({ severity: 'warn', summary: 'Audio Stream Failed', detail: 'Could not load audio stream right now.' });
      return;
    }

    let idx = 0;
    if (chunks.length > 1) {
      this.captionTimer = setInterval(() => {
        if (this.audioSessionId !== sessionId) {
          return;
        }
        idx++;
        if (idx < chunks.length) {
          this.setCaptionChunk(chunks[idx]);
        }
      }, 1550);
    }

    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = matchedVoice ? matchedVoice.lang : targetBcp47;
    utterance.rate = 1.08;
    utterance.pitch = 1.02;
    if (matchedVoice) {
      utterance.voice = matchedVoice;
    }
    utterance.onend = () => {
      if (this.audioSessionId === sessionId) {
        this.stopAudioBrief();
      }
    };
    utterance.onerror = () => {
      if (this.audioSessionId === sessionId) {
        this.stopAudioBrief();
      }
    };
    window.speechSynthesis.speak(utterance);
  }

  private initLanguagePreference(): void {
    try {
      const saved = localStorage.getItem(AppComponent.LANG_STORAGE_KEY);
      if (saved === 'EN' || saved === 'HI') {
        this.uiLang.set(saved);
        return;
      }
    } catch {
      // Ignore storage errors.
    }
    this.showLangModal.set(true);
  }

  private loadSavedUser(): void {
    try {
      const raw = localStorage.getItem(AppComponent.USER_STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as { uid?: string; name?: string; email?: string; idToken?: string };
        if (parsed.name && parsed.email && parsed.idToken) {
          this.loggedInUser.set({
            uid: parsed.uid ?? '',
            name: parsed.name,
            email: parsed.email,
            idToken: parsed.idToken,
          });
        }
      }
    } catch {
      // Ignore malformed storage.
    }
  }

  private extractErrorMessage(err: unknown, fallback: string): string {
    if (typeof err === 'object' && err !== null && 'error' in err) {
      const apiErr = (err as { error?: { message?: string } }).error;
      if (apiErr?.message) {
        return apiErr.message;
      }
    }
    return fallback;
  }
}
