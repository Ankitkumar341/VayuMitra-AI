import { AqiSnapshot, GeneratedPlanResponse } from '../models/vayumitra.models';

export type AudioLanguageCode =
  | 'EN'
  | 'HI'
  | 'BN'
  | 'MR'
  | 'TE'
  | 'TA'
  | 'GU'
  | 'KN'
  | 'ML'
  | 'PA'
  | 'UR'
  | 'NE';

export interface AudioLanguageOption {
  code: AudioLanguageCode;
  label: string;
  speechLang: string;
}

export const AUDIO_LANGUAGES: AudioLanguageOption[] = [
  { code: 'EN', label: 'English', speechLang: 'en-IN' },
  { code: 'HI', label: 'हिन्दी (Hindi)', speechLang: 'hi-IN' },
  { code: 'BN', label: 'বাংলা (Bengali)', speechLang: 'bn-IN' },
  { code: 'MR', label: 'मराठी (Marathi)', speechLang: 'mr-IN' },
  { code: 'TE', label: 'తెలుగు (Telugu)', speechLang: 'te-IN' },
  { code: 'TA', label: 'தமிழ் (Tamil)', speechLang: 'ta-IN' },
  { code: 'GU', label: 'ગુજરાતી (Gujarati)', speechLang: 'gu-IN' },
  { code: 'KN', label: 'ಕನ್ನಡ (Kannada)', speechLang: 'kn-IN' },
  { code: 'ML', label: 'മലയാളം (Malayalam)', speechLang: 'ml-IN' },
  { code: 'PA', label: 'ਪੰਜਾਬੀ (Punjabi)', speechLang: 'pa-IN' },
  { code: 'UR', label: 'اردو (Urdu)', speechLang: 'ur-IN' },
  { code: 'NE', label: 'नेपाली (Nepali)', speechLang: 'ne-NP' },
];

export function getSpeechLangCode(code: AudioLanguageCode): string {
  return AUDIO_LANGUAGES.find((l) => l.code === code)?.speechLang ?? 'en-IN';
}

interface BriefTemplate {
  noCity: string;
  withCity: (p: {
    city: string;
    aqi: number;
    pm25: number;
    humidity: number;
    wind: number;
    cigs: string;
    fogOutlook: string;
    planPart: string;
  }) => string;
  fogHigh: string;
  fogModerate: string;
  fogClear: string;
  planReady: (bestWin: string, vent: string) => string;
  planPrompt: string;
}

const TEMPLATES: Record<AudioLanguageCode, BriefTemplate> = {
  EN: {
    noCity: 'Welcome to VayuMitra AI. Please enter your city or village, or tap Use My Location to hear your live local air quality and fog brief.',
    fogHigh: 'Because humidity is high and winds are calm right now, dense fog and stagnant smog are hovering close to the ground and may thicken further after sunset.',
    fogModerate: 'Elevated particulate matter is active in your area right now, so mild haze and traffic smoke may build up during morning and evening rush hours.',
    fogClear: 'Moderate wind dispersion is helping clear surface smoke right now, keeping fog buildup relatively low.',
    planReady: (w, v) => `For your daily plan, schedule essential outdoor work during your clean-air window from ${w}. Ventilation advice: ${v}. Follow your indoor air hacks and commute swaps to cut household exposure.`,
    planPrompt: 'Open Plan Builder anytime to generate and download your personalized 7-day air protection PDF.',
    withCity: ({ city, aqi, pm25, humidity, wind, cigs, fogOutlook, planPart }) =>
      `Hello, here is your live VayuMitra local air brief for ${city}. Right now, US AQI is ${aqi} with PM2.5 at ${pm25} micrograms per cubic meter, humidity at ${humidity} percent, and winds at ${wind} kilometers per hour. ${fogOutlook} Breathing this air all day puts a passive load of roughly ${cigs} cigarettes on your lungs. Right now, keep doors sealed during peak morning and evening hours, run your kitchen exhaust while cooking, wet-mop instead of dry sweeping, and wear an N95 mask outdoors. ${planPart}`,
  },
  HI: {
    noCity: 'वायुमित्र एआई में आपका स्वागत है। अपने शहर या गांव का लाइव प्रदूषण और कोहरे का हाल सुनने के लिए कृपया स्थान चुनें या वर्तमान स्थान का उपयोग करें।',
    fogHigh: 'आपके इलाके में नमी अधिक और हवा धीमी चल रही है, इसलिए कोहरा और धुंध जमीन के पास जमा हो रही है और शाम के बाद प्रदूषण और बढ़ सकता है।',
    fogModerate: 'इस समय हवा में धूल और धुएं के कण बढ़े हुए हैं, जिससे सुबह और शाम के समय धुंध महसूस हो सकती है।',
    fogClear: 'अभी हवा का बहाव सामान्य चल रहा है, जिससे कोहरे और धुंध का असर अपेक्षाकृत कम है।',
    planReady: (w, v) => `आपके एक्शन प्लान के अनुसार, बाहरी काम ${w} के स्वच्छ समय में करें। वेंटिलेशन सलाह: ${v}। घर के अंदर के उपाय और स्वच्छ यात्रा विकल्प अपनाकर अपने परिवार की सुरक्षा बढ़ाएं।`,
    planPrompt: 'अपनी 7-दिन की सुरक्षा योजना देखने और पीडीएफ डाउनलोड करने के लिए प्लान बिल्डर खोलें।',
    withCity: ({ city, aqi, pm25, humidity, wind, cigs, fogOutlook, planPart }) =>
      `नमस्कार! ${city} के लिए यह आपका लाइव वायुमित्र अपडेट है। आपके इलाके में इस समय यूएस एक्यूआई ${aqi}, पीएम 2.5 स्तर ${pm25}, नमी ${humidity} प्रतिशत और हवा की गति ${wind} किलोमीटर प्रति घंटा चल रही है। ${fogOutlook} आज की हवा आपके फेफड़ों पर लगभग ${cigs} सिगरेट जितना बोझ डाल सकती है। अभी के लिए, सुबह और शाम के समय खिड़कियां बंद रखें, खाना बनाते समय किचन एग्जॉस्ट चलाएं, सूखे झाड़ू की जगह गीला पोंछा लगाएं और बाहर निकलते समय एन95 मास्क पहनें। ${planPart}`,
  },
  BN: {
    noCity: 'বায়ুমিত্র এআই-তে স্বাগতম। আপনার এলাকার লাইভ বায়ু মান ও কুয়াশার তথ্য শুনতে অনুগ্রহ করে শহর নির্বাচন করুন।',
    fogHigh: 'আজ বাতাসে আর্দ্রতা বেশি এবং বাতাসের গতি কম থাকায় ঘন কুয়াশা ও ধোঁয়াশা থাকতে পারে।',
    fogModerate: 'সকাল ও সন্ধ্যায় হালকা কুয়াশা এবং দূষণের মাত্রা বাড়তে পারে।',
    fogClear: 'আজ বাতাস চলাচল স্বাভাবিক থাকায় কুয়াশার প্রভাব কম থাকবে।',
    planReady: (w, v) => `আপনার অ্যাকশন প্ল্যান অনুযায়ী, বাইরের জরুরি কাজ ${w} সময়ের মধ্যে করুন। ভেন্টিলেশন পরামর্শ: ${v}।`,
    planPrompt: 'আপনার পরিবারের জন্য ব্যক্তিগত অ্যাকশন প্ল্যান পেতে জেনারেট অ্যাকশন প্ল্যান বোতামে ক্লিক করুন।',
    withCity: ({ city, aqi, pm25, fogOutlook, planPart }) =>
      `নমস্কার! ${city} এলাকার আজকের বায়ু মানের বিবরণ। ${city}-তে বর্তমান ইউএস এ কিউ আই ${aqi} এবং পিএম ২.৫ হলো ${pm25}। ${fogOutlook} ${planPart}`,
  },
  MR: {
    noCity: 'वायुमित्र एआय मध्ये आपले स्वागत आहे. आपल्या शहराची हवा आणि धुक्याची माहिती ऐकण्यासाठी कृपया शहर निवडा.',
    fogHigh: 'आज हवेतील आर्द्रता जास्त आणि वारा मंद असल्यामुळे दाट धुके आणि प्रदूषण राहू शकते.',
    fogModerate: 'सकाळी आणि संध्याकाळी हलके धुके व धूर जाणवू शकतो.',
    fogClear: 'आज वाऱ्याचा वेग चांगला असल्यामुळे धुक्याचे प्रमाण कमी राहील.',
    planReady: (w, v) => `तुमच्या कृती आराखड्यानुसार, बाहेरची कामे ${w} या स्वच्छ वेळेत करा. वायुवीजन सल्ला: ${v}.`,
    planPrompt: 'तुमच्या कुटुंबासाठी सविस्तर कृती आराखडा मिळवण्यासाठी जनरेट अ‍ॅक्शन प्लॅन वर क्लिक करा.',
    withCity: ({ city, aqi, pm25, fogOutlook, planPart }) =>
      `नमस्कार! ${city} साठी आजचा हवा गुणवत्ता अहवाल. ${city} मध्ये सध्याचा यूएस एक्यूआय ${aqi} आणि पीएम 2.5 पातळी ${pm25} आहे. ${fogOutlook} ${planPart}`,
  },
  TE: {
    noCity: 'వాయుమిత్ర AI కి స్వాగతం. మీ నగరంలో గాలి నాణ్యత మరియు పొగమంచు వివరాలు వినడానికి దయచేసి నగరాన్ని ఎంచుకోండి.',
    fogHigh: 'నేడు తేమ ఎక్కువగా మరియు గాలి వేగం తక్కువగా ఉండటంతో పొగమంచు మరియు కాలుష్యం పెరిగే అవకాశం ఉంది.',
    fogModerate: 'ఉదయం మరియు సాయంత్రం వేళల్లో తేలికపాటి పొగమంచు ఉండవచ్చు.',
    fogClear: 'నేడు గాలి ప్రసరణ సాధారణంగా ఉన్నందున పొగమంచు తక్కువగా ఉంటుంది.',
    planReady: (w, v) => `మీ యాక్షన్ ప్లాన్ ప్రకారం, బయటి పనులను ${w} మధ్య స్వచ్ఛమైన సమయంలో పూర్తి చేయండి. వెంటిలేషన్ సూచన: ${v}.`,
    planPrompt: 'మీ కుటుంబం కోసం పూర్తి యాక్షన్ ప్లాన్ పొందడానికి జనరేట్ యాక్షన్ ప్లాన్ పై క్లిక్ చేయండి.',
    withCity: ({ city, aqi, pm25, fogOutlook, planPart }) =>
      `నమస్కారం! ${city} కోసం నేటి గాలి నాణ్యత నివేదిక. ${city} లో ప్రస్తుత ఏక్యూఐ ${aqi} మరియు పీఎం 2.5 స్థాయి ${pm25} గా ఉంది. ${fogOutlook} ${planPart}`,
  },
  TA: {
    noCity: 'வாயுமித்ரா AI-க்கு வரவேற்கிறோம். உங்கள் நகரத்தின் காற்றின் தரம் மற்றும் பனிமூட்டம் குறித்த தகவலைக் கேட்க நகரத்தைத் தேர்ந்தெடுக்கவும்.',
    fogHigh: 'இன்று ஈரப்பதம் அதிகமாகவும் காற்று குறைவாகவும் இருப்பதால் பனிமூட்டம் மற்றும் மாசு அதிகரிக்க வாய்ப்புள்ளது.',
    fogModerate: 'காலை மற்றும் மாலை நேரங்களில் லேசான பனிமூட்டம் இருக்கலாம்.',
    fogClear: 'இன்று காற்றோட்டம் சீராக இருப்பதால் பனிமூட்டம் குறைவாக இருக்கும்.',
    planReady: (w, v) => `உங்கள் செயல் திட்டத்தின்படி, வெளிப்புற வேலைகளை ${w} என்ற தூய காற்று நேரத்தில் செய்யுங்கள். காற்றோட்ட ஆலோசனை: ${v}.`,
    planPrompt: 'உங்கள் குடும்பத்திற்கான முழு செயல் திட்டத்தைப் பெற ஜெனரேட் ஆக்ஷன் பிளான் என்பதைக் கிளிக் செய்யவும்.',
    withCity: ({ city, aqi, pm25, fogOutlook, planPart }) =>
      `வணக்கம்! ${city} நகரத்திற்கான இன்றைய காற்று தர அறிக்கை. ${city} நகரில் தற்போதைய ஏகியூஐ ${aqi} மற்றும் பிஎம் 2.5 அளவு ${pm25} ஆகும். ${fogOutlook} ${planPart}`,
  },
  GU: {
    noCity: 'વાયુમિત્ર AI માં આપનું સ્વાગત છે. તમારા શહેરની હવા અને ધુમ્મસની માહિતી સાંભળવા માટે કૃપા કરીને શહેર પસંદ કરો.',
    fogHigh: 'આજે ભેજ વધુ અને પવન ધીમો હોવાથી ગાઢ ધુમ્મસ અને પ્રદૂષણ રહી શકે છે.',
    fogModerate: 'સવાર અને સાંજના સમયે હળવું ધુમ્મસ અને પ્રદૂષણ વધી શકે છે.',
    fogClear: 'આજે પવનની ગતિ સામાન્ય હોવાથી ધુમ્મસની અસર ઓછી રહેશે.',
    planReady: (w, v) => `તમારા એક્શન પ્લાન મુજબ, બહારના કામ ${w} ના સ્વચ્છ સમયમાં કરો. વેન્ટિલેશન સલાહ: ${v}.`,
    planPrompt: 'તમારા પરિવાર માટે વ્યક્તિગત એક્શન પ્લાન મેળવવા જનરેટ એક્શન પ્લાન પર ક્લિક કરો.',
    withCity: ({ city, aqi, pm25, fogOutlook, planPart }) =>
      `નમસ્કાર! ${city} માટે આજનો હવા ગુણવત્તા અહેવાલ. ${city} માં હાલનો યુએસ એક્યુઆઈ ${aqi} અને પીએમ 2.5 સ્તર ${pm25} છે. ${fogOutlook} ${planPart}`,
  },
  KN: {
    noCity: 'ವಾಯುಮಿತ್ರ AI ಗೆ ಸ್ವಾಗತ. ನಿಮ್ಮ ನಗರದ ಗಾಳಿಯ ಗುಣಮಟ್ಟ ಮತ್ತು ಮಂಜಿನ ವಿವರ ಕೇಳಲು ದಯವಿಟ್ಟು ನಗರವನ್ನು ಆಯ್ಕೆಮಾಡಿ.',
    fogHigh: 'ಇಂದು ತೇವಾಂಶ ಹೆಚ್ಚು ಮತ್ತು ಗಾಳಿ ಕಡಿಮೆ ಇರುವುದರಿಂದ ದಟ್ಟ ಮಂಜು ಮತ್ತು ಮಾಲಿನ್ಯ ಉಂಟಾಗಬಹುದು.',
    fogModerate: 'ಬೆಳಿಗ್ಗೆ ಮತ್ತು ಸಂಜೆ ವೇಳೆಯಲ್ಲಿ ಸ್ವಲ್ಪ ಮಂಜು ಮತ್ತು ಧೂಳು ಇರಬಹುದು.',
    fogClear: 'ಇಂದು ಗಾಳಿಯ ಚಲನೆ ಸಾಮಾನ್ಯವಾಗಿದ್ದು ಮಂಜಿನ ಪ್ರಭಾವ ಕಡಿಮೆ ಇರುತ್ತದೆ.',
    planReady: (w, v) => `ನಿಮ್ಮ ಕ್ರಿಯಾ ಯೋಜನೆಯ ಪ್ರಕಾರ, ಹೊರಗಿನ ಕೆಲಸಗಳನ್ನು ${w} ಶುದ್ಧ ಗಾಳಿಯ ಸಮಯದಲ್ಲಿ ಮಾಡಿ. ವೆಂಟಿಲೇಷನ್ ಸಲಹೆ: ${v}.`,
    planPrompt: 'ನಿಮ್ಮ ಕುಟುಂಬಕ್ಕಾಗಿ ಸಂಪೂರ್ಣ ಕ್ರಿಯಾ ಯೋಜನೆ ಪಡೆಯಲು ಜನರೇಟ್ ಆಕ್ಷನ್ ಪ್ಲಾನ್ ಕ್ಲಿಕ್ ಮಾಡಿ.',
    withCity: ({ city, aqi, pm25, fogOutlook, planPart }) =>
      `ನಮಸ್ಕಾರ! ${city} ನಗರದ ಇಂದಿನ ಗಾಳಿಯ ಗುಣಮಟ್ಟದ ವರದಿ. ${city} ನಲ್ಲಿ ಪ್ರಸ್ತುತ ಯುಎಸ್ ಎಕ್ಯೂಐ ${aqi} ಮತ್ತು ಪಿಎಂ 2.5 ಮಟ್ಟ ${pm25} ಆಗಿದೆ. ${fogOutlook} ${planPart}`,
  },
  ML: {
    noCity: 'വായുമിത്ര AI-ലേക്ക് സ്വാഗതം. നിങ്ങളുടെ നഗരത്തിലെ വായു ഗുണനിലവാരവും മൂടൽമഞ്ഞും അറിയാൻ നഗരം തിരഞ്ഞെടുക്കുക.',
    fogHigh: 'ഇന്ന് ഈർപ്പം കൂടുതലും കാറ്റ് കുറവുമായതിനാൽ കനത്ത മൂടൽമഞ്ഞും മലിനീകരണവും ഉണ്ടാകാൻ സാധ്യതയുണ്ട്.',
    fogModerate: 'രാവിലെയും വൈകുന്നേരവും നേരിയ മൂടൽമഞ്ഞും പുകയും അനുഭവപ്പെടാം.',
    fogClear: 'ഇന്ന് കാറ്റിന്റെ വേഗത സാധാരണ നിലയിലായതിനാൽ മൂടൽമഞ്ഞ് കുറവായിരിക്കും.',
    planReady: (w, v) => `നിങ്ങളുടെ ആക്ഷൻ പ്ലാൻ അനുസരിച്ച്, പുറത്തുള്ള ജോലികൾ ${w} എന്ന ശുദ്ധവായു സമയത്ത് ചെയ്യുക. വെന്റിലേഷൻ നിർദ്ദേശം: ${v}.`,
    planPrompt: 'നിങ്ങളുടെ കുടുംബത്തിനായുള്ള പൂർണ്ണ ആക്ഷൻ പ്ലാൻ ലഭിക്കാൻ ജനറേറ്റ് ആക്ഷൻ പ്ലാൻ ക്ലിക്ക് ചെയ്യുക.',
    withCity: ({ city, aqi, pm25, fogOutlook, planPart }) =>
      `നമസ്കാരം! ${city} നഗരത്തിലെ ഇന്നത്തെ വായു ഗുണനിലവാര റിപ്പോർട്ട്. ${city}-ൽ നിലവിലെ എക്യുഐ ${aqi}, പിഎം 2.5 ${pm25} ആണ്. ${fogOutlook} ${planPart}`,
  },
  PA: {
    noCity: 'ਵਾਯੂਮਿੱਤਰ AI ਵਿੱਚ ਤੁਹਾਡਾ ਸਵਾਗਤ ਹੈ। ਆਪਣੇ ਸ਼ਹਿਰ ਦੀ ਹਵਾ ਅਤੇ ਧੁੰਦ ਦਾ ਹਾਲ ਸੁਣਨ ਲਈ ਕਿਰਪਾ ਕਰਕੇ ਸ਼ਹਿਰ ਚੁਣੋ।',
    fogHigh: 'ਅੱਜ ਨਮੀ ਜ਼ਿਆਦਾ ਅਤੇ ਹਵਾ ਹੌਲੀ ਹੋਣ ਕਰਕੇ ਸੰਘਣੀ ਧੁੰਦ ਅਤੇ ਪ੍ਰਦੂਸ਼ਣ ਰਹਿ ਸਕਦਾ ਹੈ।',
    fogModerate: 'ਸਵੇਰ ਅਤੇ ਸ਼ਾਮ ਨੂੰ ਹਲਕੀ ਧੁੰਦ ਅਤੇ ਪ੍ਰਦੂਸ਼ਣ ਵਧ ਸਕਦਾ ਹੈ।',
    fogClear: 'ਅੱਜ ਹਵਾ ਦੀ ਰਫ਼ਤਾਰ ਠੀਕ ਹੈ, ਜਿਸ ਕਰਕੇ ਧੁੰਦ ਦਾ ਅਸਰ ਘੱਟ ਰਹੇਗਾ।',
    planReady: (w, v) => `ਤੁਹਾਡੇ ਐਕਸ਼ਨ ਪਲਾਨ ਮੁਤਾਬਕ, ਬਾਹਰੀ ਕੰਮ ${w} ਦੇ ਸਾਫ਼ ਸਮੇਂ ਵਿੱਚ ਕਰੋ। ਵੈਂਟੀਲੇਸ਼ਨ ਸਲਾਹ: ${v}.`,
    planPrompt: 'ਆਪਣੇ ਪਰਿਵਾਰ ਲਈ ਪੂਰਾ ਐਕਸ਼ਨ ਪਲਾਨ ਬਣਾਉਣ ਵਾਸਤੇ ਜਨਰੇਟ ਐਕਸ਼ਨ ਪਲਾਨ ਤੇ ਕਲਿੱਕ ਕਰੋ।',
    withCity: ({ city, aqi, pm25, fogOutlook, planPart }) =>
      `ਸਤ ਸ੍ਰੀ ਅਕਾਲ! ${city} ਲਈ ਅੱਜ ਦੀ ਹਵਾ ਗੁਣਵੱਤਾ ਰਿਪੋਰਟ। ${city} ਵਿੱਚ ਮੌਜੂਦਾ ਯੂਐਸ ਏਕਿਊਆਈ ${aqi} ਅਤੇ ਪੀਐਮ 2.5 ਪੱਧਰ ${pm25} ਹੈ। ${fogOutlook} ${planPart}`,
  },
  UR: {
    noCity: 'وایو مترا اے آئی میں خوش آمدید۔ اپنے شہر کی ہوا اور دھند کا حال سننے کے لیے براہ کرم شہر منتخب کریں۔',
    fogHigh: 'آج نمی زیادہ اور ہوا سست ہونے کی وجہ سے گہرا کہرا اور آلودگی برقرار رہ سکتی ہے۔',
    fogModerate: 'صبح اور شام کے وقت ہلکی دھند اور آلودگی بڑھ سکتی ہے۔',
    fogClear: 'آج ہوا کی رفتار معتدل ہے، اس لیے کہرے کا اثر کم رہے گا۔',
    planReady: (w, v) => `آپ کے ایکشن پلان کے مطابق، باہر کے کام ${w} کے صاف وقت میں کریں۔ وینٹیلیشن مشورہ: ${v}۔`,
    planPrompt: 'اپنے خاندان کے لیے مکمل ایکشن پلان حاصل کرنے کے لیے جنریٹ ایکشن پلان پر کلک کریں۔',
    withCity: ({ city, aqi, pm25, fogOutlook, planPart }) =>
      `آداب! ${city} کے لیے آج کی فضائی معیار کی رپورٹ۔ ${city} میں اس وقت یو ایس اے کیو آئی ${aqi} اور پی ایم 2.5 کی سطح ${pm25} ہے۔ ${fogOutlook} ${planPart}`,
  },
  NE: {
    noCity: 'वायुमित्र एआईमा स्वागत छ। आफ्नो सहरको वायु गुणस्तर र हुस्सुको जानकारी सुन्न कृपया सहर छान्नुहोस्।',
    fogHigh: 'आज आर्द्रता बढी र हावा सुस्त भएकाले बाक्लो हुस्सु र प्रदूषण रहन सक्छ।',
    fogModerate: 'बिहान र बेलुका हल्का हुस्सु र प्रदूषण बढ्न सक्छ।',
    fogClear: 'आज हावाको गति सामान्य रहेकाले हुस्सुको प्रभाव कम हुनेछ।',
    planReady: (w, v) => `तपाईंको कार्ययोजना अनुसार बाहिरी काम ${w} को स्वच्छ समयमा गर्नुहोस्। भेन्टिलेसन सल्लाह: ${v}।`,
    planPrompt: 'तपाईंको परिवारको लागि पूर्ण कार्ययोजना पाउन जेनेरेट एक्सन प्लानमा क्लिक गर्नुहोस्।',
    withCity: ({ city, aqi, pm25, fogOutlook, planPart }) =>
      `नमस्कार! ${city} को लागि आजको वायु गुणस्तर विवरण। ${city} मा हालको युएस एक्युआई ${aqi} र पीएम २.५ स्तर ${pm25} छ। ${fogOutlook} ${planPart}`,
  },
};

export function buildAudioBriefMessage(
  code: AudioLanguageCode,
  snap: AqiSnapshot | null,
  plan: GeneratedPlanResponse | null
): string {
  const tpl = TEMPLATES[code] ?? TEMPLATES.EN;
  if (!snap) {
    return tpl.noCity;
  }

  const isFoggyOrStagnant = (snap.humidityPercent >= 70 && snap.windSpeedKmh < 6) || snap.usAqi >= 200;
  const isModerateHaze = snap.usAqi >= 100;
  const fogOutlook = isFoggyOrStagnant ? tpl.fogHigh : isModerateHaze ? tpl.fogModerate : tpl.fogClear;

  const planPart = plan
    ? tpl.planReady(
        `${plan.cleanAirWindows.bestWindow.startTime} - ${plan.cleanAirWindows.bestWindow.endTime}`,
        plan.ventilation.headline
      )
    : tpl.planPrompt;

  const cigs = Math.max(0.5, Number((snap.pm25 / 22.0).toFixed(1))).toString();

  return tpl.withCity({
    city: snap.city,
    aqi: snap.usAqi,
    pm25: snap.pm25,
    humidity: Math.round(snap.humidityPercent),
    wind: Number(snap.windSpeedKmh.toFixed(1)),
    cigs,
    fogOutlook,
    planPart,
  });
}
