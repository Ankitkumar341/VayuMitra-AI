# VayuMitra AI — Urban Air Quality Assistant

> **Breathe Smarter. Live Healthier.**  
> **Problem Statement:** *Urban Air Quality Assistant*  
> An India-first **GenAI-powered** real-time air quality, winter fog dispersion, **Cleanest Breathing Route** finder, and **GenAI-grounded 7-Day Household Protection Planner** built with **Angular 19** + **Java 21 / Spring Boot 3.4**.

---

## 1. The Real-Life Problem I Solve
During North India's winter smog & fog episodes, knowing *"AQI is 280"* does not tell a family **what to do next**:
- **When is it actually safe to open windows for 1 hour?**
- **How much lung damage is today's air causing in plain terms** (for non-technical family members)?
- **Which daily commute route exposes a biker or pedestrian to less PM2.5**, instead of just the fastest highway route?
- **How can a household cut exposure without buying an expensive ₹15,000+ air purifier?**

**VayuMitra AI** turns live atmospheric telemetry into immediate, personalized, zero-jargon daily actions—with **no login required** for public use.

---

## 2. Key Features & Innovations

| Feature | Real-World Impact | How It Works |
|---|---|---|
| **Cleanest Breathing Route** *(Walk / 2-Wheeler / Car)* | Avoids high-traffic arterial smog plumes during daily commutes | Fetches real alternative road corridors from **OSRM**, samples live **Open-Meteo PM2.5 & wind** along each corridor, scores arterial vs inner-road exposure, and computes mode-specific **µg PM2.5 inhaled** with interactive map polylines |
| **Today's Air & Safe Ventilation Window** | Tells families the exact 1-hour cleanest slot to cross-ventilate | Analyzes 48-hour Open-Meteo hourly AQI forecasts with a live time-of-day ruler pointer (`LIVE`) |
| **Live Fog & Pollution Map** | Distinguishes dense winter fog from high-PM2.5 smog pockets | Interactive **Leaflet** map with dynamic wind/humidity-driven fog & smog plumes that automatically fade on zoom (`zoom >= 12`) so street labels stay readable |
| **Passive Lung-Load Gauge** | Translates abstract `µg/m³` PM2.5 into **cigarettes/day equivalent** | Deterministic exposure engine comparing current lung-load vs projected post-plan reduction |
| **7-Day Personalized Plan Builder + 2-Page PDF** | Actionable household routine without forcing sign-up | **3-Tier AI Pipeline** (Gemini → Groq → Deterministic Math Fallback) grounded by Java `EmissionAndExposureEngine`, exportable as a formatted 2-page PDF |
| **12-Language Audio Brief** | Accessibility for elders & regional users | Live spoken air-quality summary + captions in English, Hindi, and 10 Indian regional languages |
| **Firebase Auth + Supabase Postgres** | Optional verified account for streaks & saved home setup | Email verification polling + Google Sign-In (`signInWithPopup`), backed by Spring Security & JPA |

---

## 3. System Architecture

```mermaid
flowchart LR
  U["User (Mobile / Desktop Browser)"] --> FE["Angular 19 SPA (Signals + PrimeNG + Leaflet + jsPDF)"]
  FE -->|REST / JSON| BE["Spring Boot 3.4 API (Java 21)"]
  BE --> ENG["Deterministic Math Engine (in.vayumitra.engine)"]
  BE --> AI["3-Tier AI Orchestrator (Gemini -> Groq -> Rule Fallback)"]
  BE --> ROUTE["CleanRouteService (OSRM Alternatives + Road-Class Scoring)"]
  BE --> TEL["Telemetry Client (Open-Meteo AQI, Weather & Geocoding + Caffeine Cache)"]
  BE --> AUTH["Firebase Auth + SecurityHeadersFilter (CSP)"]
  BE --> DB["Supabase PostgreSQL (JPA / vm_users)"]
```

---

## 4. Tech Stack

- **Frontend**: Angular 19 (Standalone Components, Signals), PrimeNG 19, Leaflet, jsPDF, SCSS (responsive across desktop, mobile `390px`, and Desktop Mode)
- **Backend**: Java 21, Spring Boot 3.4, Spring Security, Spring Data JPA, Caffeine Cache
- **APIs & GenAI**: Open-Meteo (Air Quality, Weather, Geocoding), OSRM Routing API, Google Gemini (GenAI), Groq (GenAI)
- **Auth & Database**: Firebase Authentication (Email Verification + Google OAuth), Supabase PostgreSQL
- **Deployment**: Single multi-stage `Dockerfile` (`node:22-alpine` → `maven:3.9.9-eclipse-temurin-21-alpine` → `eclipse-temurin:21-jre-alpine`), tuned for 512 MB RAM (`-Xmx350m -XX:+UseSerialGC`)

---

## 5. Project Structure

```text
VayuMitra AI/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/java/in/vayumitra/
│       │   ├── ai/          # 3-Tier PlanOrchestrator (Gemini, Groq, Fallback) & PlanValidator
│       │   ├── api/         # Plan, Purifier, Location, TTS & Visitor REST controllers
│       │   ├── auth/        # FirebaseTokenFilter, AuthService, SecurityConfig
│       │   ├── config/      # CacheConfig, SecurityHeadersFilter (CSP), Properties
│       │   ├── engine/      # Deterministic exposure, savings & Clean-Air Window math
│       │   ├── route/       # CleanRouteService (OSRM + Open-Meteo corridor scoring)
│       │   ├── telemetry/   # OpenMeteoClient & AqiService
│       │   └── user/        # JPA UserProfileEntity & Repository
│       └── test/java/       # JUnit 5, MockMvc, MockRestServiceServer & WireMock tests
├── frontend/
│   ├── package.json
│   └── src/app/
│       ├── core/            # Models, i18n strings (EN/HI), 12-language audio brief, API service
│       ├── shared/          # LiveSmogMapComponent, CleanRouteMapComponent
│       └── app.component.*  # Home, Cleanest Breathing Route, Plan Builder, Dashboard & Auth
├── docs/                    # Architecture spec & emission/exposure assumptions
├── Dockerfile               # Production single-container build (Render-ready)
├── .env.example             # Required environment variables template
└── README.md
```

---

## 6. Key API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/aqi?city={city}` | Live US AQI, PM2.5, PM10, humidity, wind & 48h hourly forecast |
| `GET` | `/api/aqi/by-coords?lat={lat}&lon={lon}` | Reverse-coordinate live AQI & weather snapshot |
| `GET` | `/api/locations/search?q={query}` | Indian city & town autocomplete |
| `POST` | `/api/routes/cleanest` | Real OSRM alternative routes + per-corridor PM2.5 lung-load comparison |
| `POST` | `/api/plans/ground` | Deterministic household exposure & savings calculation |
| `POST` | `/api/generate-plan` | 3-tier AI-grounded 7-day personalized clean-air plan |
| `POST` | `/api/tools/purifier-size` | Room CADR & budget purifier/DIY calculator |
| `POST` | `/api/visitors/hit` | Live visitor counter |
| `GET` | `/api/auth/firebase-config` | Public Firebase Web SDK config for Google Sign-In |
| `POST` | `/api/auth/login` & `/signup` | Email/password & Firebase `idToken` authentication |

---

## 7. Local Setup & Production Deployment

### Prerequisites
- **Java 21**, **Maven 3.9+**, **Node.js 22+**, **Docker** (optional for container build)

### Environment Variables
Copy `.env.example` to `.env` and fill in your keys:
```env
PORT=8080
SPRING_PROFILES_ACTIVE=prod
GEMINI_API_KEY=...
GROQ_API_KEY=...
FIREBASE_WEB_API_KEY=...
FIREBASE_PROJECT_ID=...
FIREBASE_SERVICE_ACCOUNT_JSON=...
SPRING_DATASOURCE_URL=...
SPRING_DATASOURCE_USERNAME=...
SPRING_DATASOURCE_PASSWORD=...
```

### Run Locally
```bash
# 1. Build Frontend
cd frontend
npm ci
npm run build

# 2. Copy static assets & run Backend (Java 21)
cd ../backend
mvn spring-boot:run
```

### Run Single Docker Container (Render / Production)
```bash
docker build -t vayumitra-ai .
docker run -p 8080:8080 --env-file .env vayumitra-ai
```

---

## 8. Verification & Test Suite
- **Frontend Unit Tests (Jasmine / Karma)**: `7 / 7` passing (`npx ng test --watch=false --browsers=ChromeHeadless`)
- **Backend Tests (JUnit 5 / MockMvc / WireMock)**: `35 / 35` passing (`mvn test`)

---

## 9. Telemetry & Disclaimers
- **Modelled Atmospheric Telemetry**: Open-Meteo combines satellite observations with global atmospheric weather and chemistry models (CAMS) to compute real-time AQI, PM2.5, and hourly forecasts for any latitude/longitude—making it accessible across all cities and towns, rather than relying only on fixed regulatory ground monitor stations.
- **Health Planning Approximations**: Cigarette-equivalents and route inhalation estimates (`µg PM2.5`) are educational household planning approximations, not medical advice.
