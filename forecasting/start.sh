#!/bin/bash
cd "$(dirname "$0")/.." || exit 1
# Shares the root .env with the backend (internal JWT secret). PORT belongs to the backend.
source scripts/lib/load-env.sh
unset PORT
cd forecasting || exit 1

if [ ! -d "venv" ]; then
    echo "Creating virtual environment..."
    "${PYTHON:-python3.11}" -m venv venv
    source venv/bin/activate
    pip install -r requirements.txt
else
    source venv/bin/activate
fi

echo "Starting Forecast Service v2 on port 8090..."
python api.py
