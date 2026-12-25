#!/usr/bin/env bash
# Checks that pressing a material and a pattern makes the tool part in the basin's filter.
#
#   scripts/boot-profile keep=true && tools/harness/scenarios/pressed_parts.sh
source "$(dirname "$0")/lib.sh"

# The base only runs machines in a chunk with a fuelled hearth, so everything is in one chunk.
y=65
item() {
    echo "{Slot:$1,id:\"$2\",Count:${3}b}"
}
# station <z> <filter or ""> <items>: a powered press over a basin.
station() {
    local z=$1 filter=${2:+Filter:\{id:\"$2\",Count:1b\},} items=$3
    run "/setblock 4 $y $z create:basin{${filter}InputItems:{Size:9,Items:[$items]}}" >/dev/null
    run "/setblock 4 $((y + 2)) $z create:mechanical_press[facing=east]" >/dev/null
    run "/setblock 3 $((y + 2)) $z create:creative_motor[facing=east]{ScrollValue:256}" >/dev/null
}
contents() {
    run "/data get block 4 $y $1" | jq -r '.lines[-1].text' | jq -R .
}
expect_part() {
    expect "$1" "test($(jq -n --arg pattern "OutputItems.*id: \"$3\", tag: \\{Material: \"$4\"" '$pattern'))" "$(contents "$2")"
}

step "Seven presses"
run "/fill 2 $y 0 6 $((y + 3)) 15 minecraft:air" >/dev/null
run "/setblock 8 $y 8 feastcraft_expeditions:hearth" >/dev/null
station 1 tconstruct:pick_head "$(item 0 minecraft:oak_planks 10),$(item 1 tconstruct:pattern 4)"
station 3 tconstruct:pick_head "$(item 0 minecraft:bone 10),$(item 1 tconstruct:pattern 2)"
station 5 tconstruct:hammer_head "$(item 0 minecraft:bone 10),$(item 1 tconstruct:pattern 2)"
station 7 tconstruct:bowstring "$(item 0 minecraft:string 10),$(item 1 tconstruct:pattern 2)"
station 9 tconstruct:arrow_shaft "$(item 0 minecraft:bamboo_planks 4),$(item 1 tconstruct:pattern 2)"
station 11 "" "$(item 0 minecraft:bone 40)"
station 13 "" "$(item 0 minecraft:iron_nugget 18)"
run "/expeditions fuel 8 $y 8 set 200000" >/dev/null
stand 12 $y 7 90 15
call wait ticks=400 >/dev/null
shot pressed_parts

expect_part "planks and a pattern make a wooden pickaxe head" 1 tconstruct:pick_head tconstruct:wood
expect_part "bone makes a bone pickaxe head" 3 tconstruct:pick_head tconstruct:bone
expect_part "the hammer head filter makes a hammer head from the same bone" 5 tconstruct:hammer_head tconstruct:bone
expect_part "string makes a bowstring" 7 tconstruct:bowstring tconstruct:string
expect_part "bamboo planks make a bamboo arrow shaft" 9 tconstruct:arrow_shaft tconstruct:bamboo
expect "bone without a pattern makes no part" 'test("tconstruct:") | not' "$(contents 11)"
expect "an unfiltered basin still presses nuggets into ingots" 'test("minecraft:iron_ingot")' "$(contents 13)"
