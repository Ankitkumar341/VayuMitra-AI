# VayuMitra AI: Enhanced Build Spec (Angular + Spring Boot)

Challenge 6 · PromptWars · Official deadline Sun 29 Nov 2026, 11:59 PM IST · Internal deadline Sun 29 Nov, 8:00 PM IST (3h 59m buffer)

## 1. Read this first
- Stack: Angular frontend, Java 21 + Spring Boot 3 backend. Both ship as ONE Docker service, so there is one URL, no CORS problems and one deploy.
- Strict P0 / P1 cut line: P0 alone is a complete, submittable product.
- Anything marked verify (model ids, free-tier quotas, emission constants) must be checked and cited in `docs/assumptions.md` and `README.md`.

## 2. Non-negotiables
- Public repo under 10 MB. Never commit `node_modules`, `target/`, `dist/`, `.angular/`, videos or models. CI fails the build if the repo passes 5 MB.
- Zero keys in code or git history. `GEMINI_API_KEY` and `GROQ_API_KEY` live only in server env vars; `.env.example` has dummy values.
- GenAI is core and dynamic: live user input plus live telemetry produce the plan. No canned text on the happy path.
- Zero-cost stack: Gemini free tier, Groq free tier, Open-Meteo (no key), Render free Docker hosting.
- Live URL with no login.
