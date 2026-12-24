#!/usr/bin/env bash
# Flies in a straight line over new terrain and reports how far around the player chunks are loaded.
#
#   worldgen_travel.sh [speed in blocks a second=5.6, a sprint] [seconds=60]
source "$(dirname "$0")/lib.sh"

speed=${1:-5.6}
seconds=${2:-60}

run "/gamemode spectator" >/dev/null
step "traveling at $speed blocks a second for $seconds seconds"
start=$SECONDS
smallest=99
for ((i = 1; i <= seconds; i++)); do
    run "/tp @s ~$speed 200 ~" >/dev/null
    status=$(call status)
    radius=$(jq .chunks.completeRadius <<<"$status")
    ((radius >= smallest)) || smallest=$radius
    ((i % 10)) || jq -r --arg t "$i" '"\($t)s  complete radius \(.chunks.completeRadius) of \(.chunks.renderDistance), \(.chunks.missing) missing, \(.fps) fps"' <<<"$status"
    while ((SECONDS - start < i)); do sleep 0.05; done
done
echo "smallest complete radius: $smallest, in $((SECONDS - start)) seconds"
wait_until "every chunk in render distance arrives" '.chunks.missing == 0' 1200
