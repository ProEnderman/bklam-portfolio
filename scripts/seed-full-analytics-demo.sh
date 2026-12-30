#!/usr/bin/env bash
# Booking analytics + optional menu orders (ML revenue) in one call.
#
# Usage:
#   DEMO_BOOKING_SEED_ENABLED=true DEMO_ORDER_SEED_ENABLED=true ./scripts/seed-full-analytics-demo.sh
#   BOOKING_COUNT=5000 ORDER_COUNT=5000 DAYS=180 RESTAURANT_ID=2 EMAIL=... PASS=... ./scripts/seed-full-analytics-demo.sh
#
set -euo pipefail
cd "$(dirname "$0")/.."
# shellcheck source=scripts/lib/load-env.sh
source scripts/lib/load-env.sh

BASE="${API_BASE:-http://localhost:8080}"
BOOKING_COUNT="${BOOKING_COUNT:-5000}"
ORDER_COUNT="${ORDER_COUNT:-5000}"
DAYS="${DAYS:-180}"
RESET="${RESET:-false}"
SEED_MENU_ORDERS="${SEED_MENU_ORDERS:-true}"
RESTAURANT_ID="${RESTAURANT_ID:-}"
EMAIL="${EMAIL:-admin@demo.test}"
PASS="${PASS:-${SEED_DEMO_USERS_PASSWORD:?Set PASS or SEED_DEMO_USERS_PASSWORD (see scripts/init-env.sh --demo)}}"
COOKIE_JAR="${COOKIE_JAR:-/tmp/seed_full_analytics_demo.txt}"
KNOWN_CODE="${KNOWN_CODE:-123456}"
DB="${PGDATABASE:-restaurant_db_dev}"
DBU="${PGUSER:-postgres}"
DBH="${PGHOST:-localhost}"
DBP="${PGPORT:-5433}"

# Local demo only: the emailed login code is replaced with KNOWN_CODE directly in the local database.
psql -h "$DBH" -p "$DBP" -U "$DBU" -d "$DB" -q -c "CREATE EXTENSION IF NOT EXISTS pgcrypto;" >/dev/null 2>&1 || true

code() { echo "$1" | tail -1; }
body() { echo "$1" | sed '$d'; }

warmup_csrf() {
  curl -s -o /dev/null "${BASE}/api/auth/csrf" -b "$COOKIE_JAR" -c "$COOKIE_JAR" 2>/dev/null || true
}

refresh_csrf_cookie() {
  curl -s -o /dev/null "${BASE}/api/auth/csrf" -b "$COOKIE_JAR" -c "$COOKIE_JAR" 2>/dev/null || true
}

xsrf_token() {
  refresh_csrf_cookie
  local raw
  raw=$(grep XSRF-TOKEN "$COOKIE_JAR" 2>/dev/null | awk '{print $NF}' | tail -1)
  if [ -z "$raw" ]; then
    return 1
  fi
  python3 -c "import urllib.parse,sys; print(urllib.parse.unquote(sys.argv[1]))" "$raw"
}

login() {
  rm -f "$COOKIE_JAR"
  warmup_csrf
  psql -h "$DBH" -p "$DBP" -U "$DBU" -d "$DB" -q -c \
    "DELETE FROM verification_codes WHERE email='$EMAIL';" 2>/dev/null || true
  local r rc rb cid
  r=$(curl -s -w "\n%{http_code}" -X POST -H "Content-Type: application/json" \
    -b "$COOKIE_JAR" -c "$COOKIE_JAR" \
    -d "{\"email\":\"$EMAIL\",\"password\":\"$PASS\"}" \
    "${BASE}/api/auth/login/request-code")
  rc=$(code "$r")
  rb=$(body "$r")
  [ "$rc" = "200" ] || { echo "Login request-code failed: $rb" >&2; exit 1; }
  cid=$(echo "$rb" | python3 -c "import sys,json; print(json.load(sys.stdin).get('challengeId',''))")
  psql -h "$DBH" -p "$DBP" -U "$DBU" -d "$DB" -q -c \
    "UPDATE verification_codes SET code_hash=crypt('$KNOWN_CODE', gen_salt('bf', 10)), attempts_left=5 WHERE challenge_id='$cid';" 2>/dev/null || true
  r=$(curl -s -w "\n%{http_code}" -X POST -H "Content-Type: application/json" \
    -b "$COOKIE_JAR" -c "$COOKIE_JAR" \
    -d "{\"challengeId\":\"$cid\",\"code\":\"$KNOWN_CODE\"}" \
    "${BASE}/api/auth/login/verify")
  rc=$(code "$r")
  rb=$(body "$r")
  [ "$rc" = "200" ] || { echo "Login verify failed: $rb" >&2; exit 1; }
  refresh_csrf_cookie
}

# Does not write the cookie jar: authenticated responses clear the XSRF-TOKEN cookie.
api() { # METHOD PATH [JSON]
  curl -fsS -X "$1" -H "Content-Type: application/json" -H "X-XSRF-TOKEN: $CSRF" \
    -b "$COOKIE_JAR" ${3:+-d "$3"} "${BASE}$2"
}
json_id() { python3 -c "import sys,json; print(json.load(sys.stdin)['id'])"; }

# The order generator needs dishes with recipes. Creates a small fictional menu when the tenant has no ingredients.
ensure_menu() {
  local total
  total=$(api GET "/api/ingredients?page=0&size=1" | python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('totalElements', d.get('page',{}).get('totalElements',0)))")
  [ "$total" = "0" ] || return 0
  echo "Creating demo menu..."
  local ids=() name cat dish price dish_id ing_id n=0
  for name in "Demo Flour" "Demo Tomatoes" "Demo Cheese" "Demo Chicken" "Demo Rice" "Demo Coffee"; do
    # Assign first: bash 3.2 (macOS) brace-expands JSON inside an array append.
    ing_id=$(api POST /api/ingredients "{\"name\":\"$name\",\"unit\":\"G\",\"minQty\":5000,\"stockQty\":9000000}" | json_id)
    ids+=("$ing_id")
  done
  cat=$(api POST /api/categories '{"name":"Demo Kitchen","displayOrder":1}' | json_id)
  while IFS='|' read -r dish price; do
    dish_id=$(api POST /api/dishes "{\"name\":\"$dish\",\"price\":$price,\"categoryId\":$cat}" | json_id)
    api PUT "/api/dishes/$dish_id/recipe" "{\"ingredients\":[{\"ingredientId\":${ids[$((n % 6))]},\"qtyPerDish\":150},{\"ingredientId\":${ids[$(((n + 1) % 6))]},\"qtyPerDish\":60}]}" >/dev/null
    n=$((n + 1))
  done <<'MENU'
Demo Margherita|550
Demo Chicken Rice Bowl|620
Demo Tomato Soup|350
Demo Caesar Salad|480
Demo Cheesecake|390
Demo Latte|250
MENU
}

qs="bookingCount=${BOOKING_COUNT}&orderCount=${ORDER_COUNT}&daysBack=${DAYS}&reset=${RESET}&seedMenuOrders=${SEED_MENU_ORDERS}"
if [ -n "$RESTAURANT_ID" ]; then
  qs="${qs}&restaurantId=${RESTAURANT_ID}"
fi

echo "Full analytics demo: bookings=$BOOKING_COUNT orders=$ORDER_COUNT days=$DAYS menuOrders=$SEED_MENU_ORDERS"
login
# Fetched once: /api/auth/csrf belongs to the strict "auth" rate-limit group.
CSRF=$(xsrf_token)
[ "$SEED_MENU_ORDERS" = "true" ] && ensure_menu

xsrf="$CSRF" || true
if [ -n "${xsrf:-}" ]; then
  resp=$(curl -s -w "\n%{http_code}" -X POST \
    -H "X-XSRF-TOKEN: $xsrf" \
    -b "$COOKIE_JAR" -c "$COOKIE_JAR" \
    "${BASE}/api/demo/seed-full-analytics-demo?${qs}")
else
  resp=$(curl -s -w "\n%{http_code}" -X POST \
    -b "$COOKIE_JAR" -c "$COOKIE_JAR" \
    "${BASE}/api/demo/seed-full-analytics-demo?${qs}")
fi

rc=$(code "$resp")
rb=$(body "$resp")
if [ "$rc" != "200" ]; then
  echo "Failed HTTP $rc: $rb" >&2
  exit 1
fi
echo "$rb" | python3 -m json.tool 2>/dev/null || echo "$rb"
