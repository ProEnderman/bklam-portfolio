# shellcheck shell=bash
# Sourced by other scripts from the repository root: loads .env without overriding variables that are already set.
if [[ -f .env ]]; then
  while IFS= read -r _line || [[ -n "$_line" ]]; do
    [[ "$_line" == *=* ]] || continue
    _key="${_line%%=*}"
    [[ "$_key" =~ ^[A-Za-z_][A-Za-z0-9_]*$ ]] || continue
    # Split on the first "=" only, so base64 padding at the end of a value is kept.
    [[ -n "${!_key+x}" ]] || export "$_key=${_line#*=}"
  done < .env
  unset _line _key
fi
export PGPASSWORD="${PGPASSWORD:-${DB_PASSWORD:-}}"
