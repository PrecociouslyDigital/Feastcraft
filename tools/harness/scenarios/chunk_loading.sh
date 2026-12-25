#!/usr/bin/env bash
# Jumps to new land and times how long the chunks around the player take to arrive.
#
#   chunk_loading.sh <x> <z> [radius=8] [timeout in seconds=120]
#
# Run it from the Overworld; teleports can't leave the base.
source "$(dirname "$0")/lib.sh"

x=$1
z=$2
radius=${3:-8}
timeout=${4:-120}

run "/gamemode spectator" >/dev/null
run "/tp @s $x 200 $z 0 25" >/dev/null
start=$SECONDS
# For a moment the client still counts the chunks around the old position.
call wait ticks=20 >/dev/null
loaded=0
while ((loaded < radius)); do
    ((SECONDS - start < timeout)) || expect "chunks load to radius $radius in ${timeout}s" false "$(call status | jq .chunks)"
    sleep 0.5
    status=$(call status)
    loaded=$(jq --argjson x "$x" 'if .pos[0] == $x or .pos[0] == $x + 0.5 then .chunks.completeRadius else 0 end' <<<"$status")
done
echo "$x,$z: radius $radius in $((SECONDS - start)) s"
