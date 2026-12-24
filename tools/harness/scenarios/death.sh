#!/usr/bin/env bash
# Staying on the death screen, or quitting and rejoining while dead, doesn't crash the game. Needs the
# full pack: run it in an ATLauncher instance with the harness jar in its mods folder.
source "$(dirname "$0")/lib.sh"

die() {
    run "/kill @s" >/dev/null
    wait_until "the death screen opens" '.screen == "DeathScreen"' 100
    # The server removes a dead player after 20 ticks.
    call wait ticks=60 >/dev/null
    expect "the game is still running" '.inWorld and .screen == "DeathScreen"' "$(call status)"
}

step "Death"
die
respawn

step "Rejoining while dead"
die
click_when_ready "Title Screen"
wait_until "the game asks to confirm" '.screen == "TitleConfirmScreen"' 100
click_when_ready "Title Screen"
until call status | jq -e '.inWorld | not' >/dev/null; do sleep 1; done
click_when_ready Singleplayer
sleep 3
# The newest world is first in the list, and Tab moves there from the search box.
call key key=tab >/dev/null
click_when_ready "Play Selected World"
until call status | jq -e '.inWorld' >/dev/null; do sleep 1; done
wait_until "the player rejoins on the death screen" '.screen == "DeathScreen"' 1200
call wait ticks=60 >/dev/null
expect "the game is still running" '.inWorld and .screen == "DeathScreen"' "$(call status)"
respawn
