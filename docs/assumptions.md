# VayuMitra AI — Assumptions, Constants & Sources

All numeric outputs in VayuMitra AI are computed deterministically by the Java engine using the constants below (configured in `backend/src/main/resources/application.yml`). The LLM never generates or alters numbers. All outputs are **estimates for household planning, not medical advice**, and telemetry is **modelled data (Open-Meteo), not a ground-level reference sensor**.

## 1. Exposure & Cigarette-Equivalents
- **Rule of thumb:** `1 cigarette/day ≈ 22 µg/m³` of 24-hour mean PM2.5.
  - Source: Berkeley Earth (Muller & Muller, 2015, *Air Pollution and Cigarette Equivalence*).
- **Indoor attenuation factors (heuristic estimates):**
  - Windows open: `1.0`
  - Windows closed without air purifier: `0.6`
  - Windows closed with right-sized air purifier: `0.3`
  - N95 respirator outdoors: `0.15`
- **Member risk weights (prioritizes advice, non-medical):**
  - Adult: `1.0`
  - Elderly (60+): `1.4`
  - Child: `1.5`
  - Asthma flag: `1.8` (plus `+0.1` per additional vulnerable flag in the household)

## 2. Transport Emission Factors
- **Petrol car:** `0.21 kg CO2/km`, `0.035 g PM2.5/km` (exhaust + non-exhaust brake/tyre wear).
- **Two-wheeler (petrol):** `0.08 kg CO2/km`, `0.025 g PM2.5/km`.
- **Public transit (bus/metro blended):** `0.045 kg CO2/km`, `0.008 g PM2.5/km`.
- **Electric vehicle (EV, India grid mix):** `0.065 kg CO2/km`, `0.012 g PM2.5/km` (non-exhaust PM).
- **Walk / Cycle / WFH:** `0.00 kg CO2/km`, `0.00 g PM2.5/km`.

> Note: Transport CO2 factors are aligned with India GHG Program / MoRTH & DEFRA passenger-km averages; PM2.5 factors include tailpipe and resuspension/brake-wear estimates and should be verified against your target city's emission inventory before final submission.

## 3. Cooking Fuel Factors (weekly household estimate, ~14 cooking hours/week)
- **Biomass (wood/dung/crop residue):** `18.0 kg CO2/week`, `22.0 g PM2.5/week`
- **LPG:** `7.5 kg CO2/week`, `1.2 g PM2.5/week`
- **PNG (piped natural gas):** `6.2 kg CO2/week`, `0.8 g PM2.5/week`
- **Induction (electric):** `4.0 kg CO2/week`, `0.1 g PM2.5/week`

## 4. Purifier Sizing & Ventilation
- **Required CADR (m³/h):** `roomVolumeM3 * 4.8` (derived from the AHAM 2/3 rule for 4.8 Air Changes per Hour).
- **Ventilation advisor:**
  - `OPEN` when outdoor US AQI < 100 and not rising.
  - `BRIEF_FLUSH` (10-minute flush) when US AQI is 100–149 and indoor cooking/moisture source is active.
  - `KEEP_CLOSED` otherwise.
- **Stagnation heuristic:** Wind speed `< 5 km/h` and relative humidity `> 70%` overnight.
