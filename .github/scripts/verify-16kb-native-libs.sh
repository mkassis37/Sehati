#!/usr/bin/env bash
# Verify ELF PT_LOAD segment alignment for native libraries packaged in an APK or AAB.
# Google Play's 16 KB page-size requirement applies to 64-bit device ABIs.
set -euo pipefail

if [[ $# -lt 1 ]]; then
  echo "Usage: $0 <apk-or-aab> [apk-or-aab ...]" >&2
  exit 2
fi

command -v unzip >/dev/null || { echo "unzip is required" >&2; exit 2; }
command -v readelf >/dev/null || { echo "readelf is required" >&2; exit 2; }

tmp_dir="$(mktemp -d)"
trap 'rm -rf "$tmp_dir"' EXIT

checked=0
for artifact in "$@"; do
  [[ -s "$artifact" ]] || { echo "Missing or empty artifact: $artifact" >&2; exit 1; }
  echo "Checking 16 KB ELF alignment: $artifact"

  mapfile -t libraries < <(unzip -Z1 "$artifact" | grep -E '(^|/)lib/(arm64-v8a|x86_64)/[^/]+\.so$' || true)
  if [[ ${#libraries[@]} -eq 0 ]]; then
    echo "No 64-bit native libraries found in $artifact" >&2
    exit 1
  fi

  index=0
  for entry in "${libraries[@]}"; do
    index=$((index + 1))
    library="$tmp_dir/library-$index.so"
    unzip -p "$artifact" "$entry" > "$library"
    [[ -s "$library" ]] || { echo "Could not extract $entry" >&2; exit 1; }

    alignments="$(readelf -lW "$library" | awk '$1 == "LOAD" { print $NF }')"
    [[ -n "$alignments" ]] || { echo "No PT_LOAD segments found: $entry" >&2; exit 1; }

    while IFS= read -r alignment; do
      hex="${alignment#0x}"
      value=$((16#$hex))
      if (( value < 16384 )); then
        echo "FAIL: $entry has PT_LOAD alignment $alignment (requires at least 0x4000)" >&2
        readelf -lW "$library" | grep 'LOAD' >&2 || true
        exit 1
      fi
    done <<< "$alignments"

    echo "PASS: $entry"
    checked=$((checked + 1))
  done
done

echo "16 KB ELF alignment verified for $checked native libraries."
