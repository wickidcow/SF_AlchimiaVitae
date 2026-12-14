# v84 workbench: Osmosis same-hand settlement and entity scheduler

Unreleased independent workbench. This change is NOT on the qualified AV v1.0.9 native test source and has no corresponding Folia/live-owner test receipt. Keep official AV v1.0.8 and v1.0.9 development artifact unchanged.

The original Potion of Osmosis cancels the consume event, removes a similar item from anywhere in a player inventory, removes effects, and delays the transformed potion for three visual ticks. A logout or server stop before the timer risks losing the paid-for potion. If a partial inventory insert occurs, dropping the full result can duplicate it.

The proposed code prepares output from an immutable effect snapshot; checks the consume event's exact main/offhand source, decrements exactly one item, settles only the real resulting potion and precise leftovers in the owning callback, and uses the player entity scheduler exclusively for visual effects. Paper 1.21.11 exposes both PlayerItemConsumeEvent.getHand() and EntityScheduler.runAtFixedRate.

Remaining release gates: source tests, JDK21 build, Paper native real-player main/offhand/inventory-full & effect conservation, restart/quit/interrupt, Folia moving-owner behavior, external plugin callbacks. It is NOT a durable atomic multi-owner database transaction and no wider Folia support is claimed.
