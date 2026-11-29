#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${1:-http://localhost:8080}"

echo "1. Checking /api/health..."
curl -fsS "${BASE_URL}/api/health"
echo ""

echo "2. Checking valid city /api/aqi?city=Delhi..."
curl -fsS "${BASE_URL}/api/aqi?city=Delhi" | head -c 300
echo ""

echo "3. Checking unknown city returns 404..."
STATUS=$(curl -s -o /dev/null -w "%{http_code}" "${BASE_URL}/api/aqi?city=AtlantisUnknownCity99")
echo "HTTP status: ${STATUS}"
[ "${STATUS}" -eq 404 ]

echo "4. Checking blank city returns 400..."
STATUS_BLANK=$(curl -s -o /dev/null -w "%{http_code}" "${BASE_URL}/api/aqi?city=")
echo "HTTP status: ${STATUS_BLANK}"
[ "${STATUS_BLANK}" -eq 400 ]

echo "Smoke test passed."
