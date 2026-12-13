#!/usr/bin/env bash
# Colors belong in themes/<id>/theme.json only, so a redesign never touches code.
if grep -rnE 'Color\(0x|Color\(red:|"#[0-9A-Fa-f]{6}|Color\.(red|blue|green|white|black|yellow|Red|Blue|Green|White|Black|Yellow)\b|\(\.(red|blue|green|white|black|yellow)\b' \
  --include='*.kt' --include='*.swift' android ios ui/src 2>/dev/null; then
  echo "Hard-coded color found. Move it to the theme." >&2
  exit 1
fi
