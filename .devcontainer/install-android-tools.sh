#!/usr/bin/env bash
set -euo pipefail

tools_dir="$ANDROID_HOME/cmdline-tools"
if [[ -x "$tools_dir/latest/bin/sdkmanager" ]]; then
  exit 0
fi

scratch="$(mktemp -d)"
trap 'rm -rf -- "$scratch"' EXIT
archive="$scratch/android-tools.zip"
curl --fail --show-error --silent --location --retry 3 \
  https://dl.google.com/android/repository/commandlinetools-linux-15859902_latest.zip \
  --output "$archive"
printf '%s  %s\n' '4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583' "$archive" | sha256sum --check
unzip -q "$archive" -d "$scratch"
mkdir -p "$tools_dir"
mv -- "$scratch/cmdline-tools" "$tools_dir/latest"
"$tools_dir/latest/bin/sdkmanager" --version
