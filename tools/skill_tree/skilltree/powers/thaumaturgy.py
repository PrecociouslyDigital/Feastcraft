"""Thaumaturge notables, run through Thaumaturge's own /thaumaturge command.

The command tells the player in chat each time, so these run rarely.
"""

from ..model import Notable
from . import power

TICKS_PER_MINUTE = 1200
WARP_MINUTES = 20
WARP_REMOVED = 1
NOTES_MINUTES = 30


def _every(minutes: int, command: str) -> dict[str, object]:
    return {"interval": minutes * TICKS_PER_MINUTE, "entity_action": {"type": "origins:execute_command", "command": command}}


CLEAR_MIND = Notable(
    "Clear Mind",
    (
        power(
            "clear_mind",
            f"Every {WARP_MINUTES} minutes, {WARP_REMOVED} Warp fades",
            "action_over_time",
            **_every(WARP_MINUTES, f"thaumaturge warp remove normal {WARP_REMOVED}"),
        ),
    ),
    "thaumaturge:sanity_soap",
)
INITIATES_NOTES = Notable(
    "Initiate's Notes",
    (
        power(
            "initiates_notes",
            f"Every {NOTES_MINUTES} minutes, +1 observation in every research category",
            "action_over_time",
            **_every(NOTES_MINUTES, "thaumaturge knowledge @s add observation all 1"),
        ),
    ),
    "thaumaturge:thaumonomicon",
)
