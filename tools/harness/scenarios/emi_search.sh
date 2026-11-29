#!/usr/bin/env bash
# A player reported that typing "@tinkers' @" into EMI's search froze the screen. This types it and
# checks the inventory still closes. It hasn't reproduced the freeze.
#
#   scripts/harness up mod=smithy && tools/harness/scenarios/emi_search.sh ["query"]
source "$(dirname "$0")/lib.sh"

query=${1:-"@tinkers' @"}

step "Search EMI for $query"
until [[ $(call status | jq -r .screen) == null ]]; do call key key=escape >/dev/null; done
expect "the inventory opens" '.screen != null' "$(call key key=e)"
# EMI's search bar, at the harness's window size
call press x=640 y=695 >/dev/null
call type text="$query" >/dev/null
call wait ticks=40 >/dev/null
shot emi_searched hud=true

step "Close the inventory"
call key key=escape >/dev/null
expect "the inventory closes" '.screen == null' "$(call key key=escape)"
call wait ticks=20 >/dev/null
shot emi_closed hud=true
