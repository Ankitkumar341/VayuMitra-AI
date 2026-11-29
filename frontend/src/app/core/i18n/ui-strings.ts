import { Language } from '../models/vayumitra.models';

export interface UiDictionary {
  brandName: string;
  audioBriefPlay: string;
  audioBriefStop: string;
  audioLangLabel: string;
  shareRwaBtn: string;
  authBtn: string;
  selectorHeading: string;
  cityPlaceholder: string;
  checkBtn: string;
  useMyLocation: string;
  locating: string;
  modeFog: string;
  modePollution: string;
  modeBoth: string;
  safeTimeTitle: string;
  liveBadge: string;
  sealHome: string;
  openWindows: string;
  avoidOutdoors: string;
  bandHazardous: string;
  bandModerate: string;
  bandClean: string;
  mapHeading: string;
  legendFog: string;
  legendPollution: string;
  legendClean: string;
  upayHeading: string;
  upay1Prefix: string;
  upay1Suffix: string;
  upay2: string;
  upay3: string;
  ctaSavePlan: string;
  lungTitle: string;
  lungSubtitle: string;
  dropsTo: string;
  lungNotePrefix: string;
  lungNoteMid: string;
  lungNoteSuffix: string;
  visitorsLabel: string;
  storySliderTitle: string;
  chooseLangTitle: string;
  chooseLangSubtitle: string;
}

export const UI_STRINGS: Record<Language, UiDictionary> = {
  EN: {
    brandName: 'VayuMitra AI',
    audioBriefPlay: 'Listen (Audio Brief)',
    audioBriefStop: 'Stop Brief',
    audioLangLabel: 'Audio brief language',
    shareRwaBtn: 'Share Air Alert',
    authBtn: 'Sign Up / Login',
    selectorHeading: 'City & Severe Smog Selector',
    cityPlaceholder: 'Delhi, Patna, Mumbai...',
    checkBtn: 'Check',
    useMyLocation: 'Use Current Location',
    locating: 'Locating...',
    modeFog: 'Severe Fog / Mist',
    modePollution: 'Urban Pollution',
    modeBoth: 'Both Active',
    safeTimeTitle: "Today's Air & Safe Window",
    liveBadge: 'LIVE',
    sealHome: 'Keep Home Sealed',
    openWindows: 'Open Windows',
    avoidOutdoors: 'Avoid Outdoors',
    bandHazardous: 'Hazardous 250+',
    bandModerate: 'Moderate 100–200',
    bandClean: 'Clean <100',
    mapHeading: 'Live Fog & Pollution Map',
    legendFog: 'Dense Fog / Mist',
    legendPollution: 'High Pollution',
    legendClean: 'Clean Pocket',
    upayHeading: "Today's 3 Action Steps (No Login)",
    upay1Prefix: '1. Safe Ventilation',
    upay1Suffix: 'Open windows in this clean slot & wet-mop dust.',
    upay2: '2. Indoor & Kitchen Guard: Run exhaust while cooking & avoid incense.',
    upay3: '3. Commute & N95 Shield: Avoid peak traffic & wear N95 outdoors.',
    ctaSavePlan: "Save Your Home's Custom Plan & Streak →",
    lungTitle: 'Passive Lung-Load',
    lungSubtitle: '(Non-Smoker Impact)',
    dropsTo: 'Drops to',
    lungNotePrefix: 'Even without smoking, today’s air puts a load equal to',
    lungNoteMid: 'cigarettes/day',
    lungNoteSuffix: 'on your lungs. Active swaps can reduce this.',
    visitorsLabel: 'Live Visitors',
    storySliderTitle: 'Smog & Fog Story Slider',
    chooseLangTitle: 'Welcome to VayuMitra',
    chooseLangSubtitle: 'Choose your preferred language / अपनी भाषा चुनें',
  },
  HI: {
    brandName: 'VayuMitra AI',
    audioBriefPlay: 'सुनें (ऑडियो ब्रीफ)',
    audioBriefStop: 'रोकें',
    audioLangLabel: 'ऑडियो ब्रीफ की भाषा',
    shareRwaBtn: 'एयर अलर्ट शेयर करें',
    authBtn: 'रजिस्टर / लॉगिन',
    selectorHeading: 'शहर और गंभीर धुंध चयनकर्ता',
    cityPlaceholder: 'दिल्ली, पटना, मुंबई...',
    checkBtn: 'जांचें',
    useMyLocation: 'वर्तमान स्थान चुनें',
    locating: 'खोज रहा है...',
    modeFog: 'गंभीर कोहरा / धुंध',
    modePollution: 'शहरी प्रदूषण',
    modeBoth: 'दोनों सक्रिय',
    safeTimeTitle: 'आज की हवा और सुरक्षित समय',
    liveBadge: 'लाइव',
    sealHome: 'घर बंद रखें',
    openWindows: 'खिड़की खोलें',
    avoidOutdoors: 'बाहर न जाएं',
    bandHazardous: 'खतरनाक 250+',
    bandModerate: 'ठीक 100–200',
    bandClean: 'साफ़ <100',
    mapHeading: 'लाइव कोहरा और प्रदूषण मैप',
    legendFog: 'घना कोहरा / धुंध',
    legendPollution: 'उच्च प्रदूषण',
    legendClean: 'स्वच्छ क्षेत्र',
    upayHeading: 'आज के 3 एक्शन उपाय (बिना लॉगिन)',
    upay1Prefix: '1. सुरक्षित वेंटिलेशन',
    upay1Suffix: 'इस स्वच्छ समय में खिड़की खोलें और गीला पोंछा लगाएं।',
    upay2: '2. रसोई और इनडोर सुरक्षा: खाना बनाते समय एग्जॉस्ट चलाएं, धूप-अगरबत्ती न जलाएं।',
    upay3: '3. यात्रा और N95 सुरक्षा: पीक ट्रैफिक से बचें और बाहर N95 मास्क पहनें।',
    ctaSavePlan: 'अपने घर का कस्टम प्लान और स्ट्रीक सेव करें →',
    lungTitle: 'पैसिव लंग-लोड',
    lungSubtitle: '(बिना धूम्रपान प्रभाव)',
    dropsTo: 'घटकर',
    lungNotePrefix: 'बिना धूम्रपान के भी आज की हवा फेफड़ों पर',
    lungNoteMid: 'सिगरेट/दिन',
    lungNoteSuffix: 'जितना बोझ डाल रही है। स्वच्छ विकल्प इसे कम कर सकते हैं।',
    visitorsLabel: 'लाइव विज़िटर्स',
    storySliderTitle: 'कोहरा और प्रदूषण स्टोरी स्लाइडर',
    chooseLangTitle: 'VayuMitra में आपका स्वागत है',
    chooseLangSubtitle: 'अपनी भाषा चुनें / Choose your preferred language',
  },
};
