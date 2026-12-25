#!/usr/bin/env bash
# Tinkers modifiers and vanilla enchantments work together on tools and armor.
#
#   scripts/boot-profile keep=true && tools/harness/scenarios/tinkers_enchanting.sh
source "$(dirname "$0")/lib.sh"

y=151
held() {
    run "/data get entity @s SelectedItem" | jq -r '.lines[-1].text'
}
expect_held() {
    expect "$1" "test($(jq -n --arg pattern "$2" '$pattern'))" "$(held | jq -R .)"
}
# Empties the inventory first.
hold_item() {
    run "/clear @s" >/dev/null
    run "/item replace entity @s hotbar.0 with $1" >/dev/null
    call select slot=0 >/dev/null
    call wait ticks=5 >/dev/null
}

step "Platform"
for c in "/gamerule doMobSpawning false" "/time set noon" "/difficulty easy" "/gamerule keepInventory true" \
    "/fill 0 $((y - 1)) 0 40 $((y - 1)) 40 minecraft:stone" "/fill 0 $y 0 40 $((y + 15)) 40 minecraft:air"; do
    run "$c" >/dev/null
done
run "/tp @s 20.5 $y 18.5 0 0" >/dev/null
call wait ticks=20 >/dev/null
expect "the player stands on the platform" ".alive and .pos[1] == $y" "$(call status)"

iron='"tconstruct:iron","tconstruct:wood","tconstruct:wood"'

step "Modifiers, then enchantments, then another modifier"
hold_item "tconstruct:pickaxe{tic_materials:[$iron],tic_upgrades:[{name:\"tconstruct:diamond\",level:1}]}"
run "/enchant @s minecraft:efficiency 3" | jq -r '.lines[].text'
run "/enchant @s minecraft:unbreaking 3" | jq -r '.lines[].text'
run "/tconstruct modifiers @s add tconstruct:reinforced 2" | jq -r '.lines[].text'
expect_held "it still has the first modifier" 'tconstruct:diamond'
expect_held "it has the second modifier" 'tconstruct:reinforced'
expect_held "it still has both enchantments" 'minecraft:efficiency.*minecraft:unbreaking'
shot tinkers_enchanted_pickaxe

step "Which enchantments each tool takes"
for pair in pickaxe:fortune pickaxe:silk_touch hand_axe:efficiency hand_axe:sharpness kama:fortune \
    sword:sharpness sword:looting sword:fire_aspect sword:mending dagger:sharpness longbow:power longbow:infinity \
    crossbow:quick_charge crossbow:piercing fishing_rod:lure; do
    tool=${pair%%:*} enchantment=${pair#*:}
    hold_item "tconstruct:$tool"
    run "/enchant @s minecraft:$enchantment 1" >/dev/null
    expect_held "$tool takes $enchantment" "minecraft:$enchantment"
done
hold_item "tconstruct:sword"
run "/enchant @s minecraft:power 1" >/dev/null
expect "a sword refuses power" 'test("minecraft:power") | not' "$(held | jq -R .)"

step "Silk Touch and Fortune change what a pickaxe drops"
run "/setblock 20 $y 22 minecraft:diamond_ore" >/dev/null
drops() {
    hold_item "$1"
    run "/loot replace entity @s inventory.0 26 mine 20 $y 22 mainhand" >/dev/null
    run "/data get entity @s Inventory" | jq -r '.lines[-1].text'
}
diamond_pick="tic_materials:[$iron],tic_upgrades:[{name:\"tconstruct:diamond\",level:1}]"
expect "Silk Touch drops the ore" 'test("minecraft:diamond_ore")' \
    "$(drops "tconstruct:pickaxe{$diamond_pick,Enchantments:[{id:\"minecraft:silk_touch\",lvl:1s}]}" | jq -R .)"
most=0
for _ in 1 2 3 4 5 6 7 8; do
    count=$(drops "tconstruct:pickaxe{$diamond_pick,Enchantments:[{id:\"minecraft:fortune\",lvl:3s}]}" |
        grep -oE 'id: "minecraft:diamond", Count: [0-9]+' | grep -oE '[0-9]+$' || echo 0)
    ((count <= most)) || most=$count
done
expect "Fortune III drops more than one diamond in eight tries (most: $most)" '. > 1' "$most"

step "Sharpness from an enchantment adds to Sharpness from quartz"
# A cow, because the full pack starts in its base, which is always Peaceful.
damage_dealt() {
    run "/kill @e[type=!player]" >/dev/null
    run "/tp @s 20.5 $y 18.5 0 20" >/dev/null
    run "/summon cow 20.5 $y 20.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:500f,Attributes:[{Name:\"generic.max_health\",Base:500d},{Name:\"generic.armor\",Base:0d}]}" >/dev/null
    hold_item "$1"
    call wait ticks=30 >/dev/null
    call look x=20.5 y=$((y + 1)) z=20.5 >/dev/null
    call attack >/dev/null
    call wait ticks=5 >/dev/null
    run "/data get entity @e[type=cow,limit=1] Health" | jq -r '.lines[-1].text' | grep -oE '[0-9.]+f?$' | tr -d f | awk '{print 500 - $1}'
}
sharp='tic_upgrades:[{name:"tconstruct:sharpness",level:2}]'
edge='Enchantments:[{id:"minecraft:sharpness",lvl:5s}]'
plain=$(damage_dealt "tconstruct:sword{tic_materials:[$iron]}")
modified=$(damage_dealt "tconstruct:sword{tic_materials:[$iron],$sharp}")
enchanted=$(damage_dealt "tconstruct:sword{tic_materials:[$iron],$edge}")
both=$(damage_dealt "tconstruct:sword{tic_materials:[$iron],$sharp,$edge}")
echo "     damage: plain $plain, quartz $modified, enchanted $enchanted, both $both"
expect "both beat either alone" ".[3] > .[1] and .[3] > .[2] and .[1] > .[0] and .[2] > .[0]" "[$plain,$modified,$enchanted,$both]"

step "Protection on Tinkers armor"
run "/kill @e[type=!player]" >/dev/null
hurt_in() {
    run "/effect give @s minecraft:instant_health 1 10 true" >/dev/null
    for piece in helmet:head chestplate:chest leggings:legs boots:feet; do
        run "/item replace entity @s armor.${piece#*:} with tconstruct:plate_${piece%%:*}{tic_materials:[\"tconstruct:iron\",\"tconstruct:chain\"]$1}" >/dev/null
    done
    call wait ticks=30 >/dev/null
    local before after
    before=$(call status | jq .health)
    run "/damage @s 15 minecraft:magic" >/dev/null
    after=$(call status | jq .health)
    awk "BEGIN { print $before - $after }"
}
bare=$(hurt_in '')
protected=$(hurt_in ',Enchantments:[{id:"minecraft:protection",lvl:4s}]')
echo "     15 magic damage: $bare plain, $protected with Protection IV"
expect "Protection cuts the damage" ".[1] < .[0]" "[$bare,$protected]"
expect "the player is still alive" '.alive' "$(call status)"
