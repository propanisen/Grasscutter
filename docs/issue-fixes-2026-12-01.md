# 2026-12-01: fixes and re-tests for open issues

Issue numbers refer to the upstream tracker, [MeChen618/AstaPS](https://github.com/MeChen618/AstaPS/issues).

Code baseline: Grasscutter `2f959383`, client target version 7.2.0.
No game client was run for this round, so passing server tests do not prove the frame rate or
every quest flow in the game.

## Changes in this round

### #270: quests disabled by default in new configurations

The default of `server.game.gameOptions.questing.enabled` is now `true`.
Open-world scripts were already on by default; `triggerAllOnLogin` stays off, so logging in does
not accept quests in bulk. New-account setup and the prologue still go through
`QuestManager.onPlayerBorn()`.

An explicit `false` in an existing configuration is kept. Stop the server, edit the `config.json`
in the directory the server actually runs from, and make sure it contains:

```json
{
  "server": {
    "game": {
      "enableScriptInBigWorld": true,
      "gameOptions": {
        "questing": {
          "enabled": true,
          "triggerAllOnLogin": false
        }
      }
    }
  }
}
```

This shows only the relevant part; do not overwrite the whole file with it. Restart after editing.
Check prologue setup with a new account first; this round does not rewrite quest state already
saved for existing accounts.

### #283: frame rate drops to about 1 FPS while healing (needs client confirmation)

The resources confirm that the heal action of `Avatar_Vodyanitsa_ElementalArt_Heal_Handler`
targets `CurLocalAvatar` explicitly, and the signature weapon `Weapon_Bludnye` has an
`onBeingHealed` callback. Reproduce with a character that is missing HP and is actually healed;
using the skill at full HP does not test it.

Server-side problems that could be shown directly are fixed:

- `HealHP` resolves the target declared by the action before healing and before the Bond of Life
  check. An off-field caster is no longer healed by mistake just because an outer conditional
  action passed the caster in; named targets also accept an empty original target.
- The heal tag is passed from the action into the notification. In 7.2, `heal_tag` of the
  notification is field 2 and `is_mute` is field 13.
- The heal notification for this action is only broadcast to the scene of the target, so other
  scenes do not receive events for entities they do not have.
- A heal at full HP that restores nothing still sends no regular heal event; the signature weapon
  and the heal callback were left in place.

**The frame drop cannot be declared fixed in this round.** The two float fields of
`EvtBeingHealedNotify` are still parked at 20001/20003. The 7.2 reference protocol confirms that
the real float slots are 9 and 12, but their types alone do not tell which one is the requested
heal amount and which one the HP actually restored. They were not guessed, so the client may
still be missing these two values.

Next step: capture valid heal notifications from a test session of the same version under our
control, with two different values (for example "requested 1500, restored 500"), and map fields 9
and 12. Samples where both values are equal cannot resolve it. With that evidence, change the two
field numbers, run `generateProtocolJava`, add separate wire-field assertions, and measure the
frame rate again.

Suggested client test matrix:

1. Vodyanitsa with the signature weapon, active character missing HP, use the skill; record FPS
   before and after reaching full HP.
2. Same team with a regular weapon; then remove Qiqi and Vesna in turn and compare the triggers.
3. Switch characters after casting; check that the active character is healed and the off-field
   caster's HP does not change.
4. Heal close to full HP to separate the theoretical heal from the HP restored; check whether the
   weapon's stacks grow unexpectedly.
5. Keep client logs, server exceptions and the number of heal notifications per second. So far
   there is only static analysis and server regression evidence.

## Existing fixes that were checked

| Issue | Result of this check | Limits |
| --- | --- | --- |
| #274 Mt. Aocang stuck | The resource script `condition_EVENT_GADGET_CREATE_157005` really checks `evt.param1 == 157001` and then refreshes suite 1 of group 133103157. The existing recursion guard matches this; the gadget ID does not need to change to 157005. | The three mechanisms, the timer reset and the chest still need checking in the client. |
| #272 trial characters replace owned characters | main already isolates the trial team and refuses to persist trial characters; the related selection regression tests pass. | Account data that was damaged earlier is not repaired automatically. |
| #271 Paimon / Windrise quest stuck | main already restores native dialogue-completion records; the related regression tests pass. | Only dialogue records that really exist are restored, none are faked. The full flow with an Oculus collected early still needs testing in the game. |

## Other open issues

| Issue | Current direction |
| --- | --- |
| #223 quest videos | The protocol types and loading of the external video key table are fixed. A real `ParentQuestVideoKeys.json` for the matching client version is still needed; keys cannot be invented. |
| #266 missing character resources | The reporter used old resources. Update to matching resources first; no character-specific hard-coding was added. |
| #253, #245 quest coverage | Several missing pieces are implemented, but gaps remain in quest conditions/executors and in matching resources. Run `tools/quest-coverage.py` against the actual resource tables; the number of registered handlers does not mean a quest can be completed. |
| #250 quest command has no effect | Rule out #270 first, then collect the sub-quest ID, state, server log and quest notifications. The original report does not identify a single root cause. |
| #247 Windows build | The attached report shows Gradle deprecation warnings but no stack trace that locates the failure. The Linux/JDK 21 build was verified separately; that is not a claim that Windows is fixed. |
| #112 Phlogiston | Pickup restore and sync are implemented; regional, statue/anchor restore and character consumption paths are incomplete. |
| #174 Ley Line Outcrops | main has later fixes. Combat, stamina cost, rewards and refresh still need testing with matching resources. |
| #218, #242 | These combine damage-over-time, resources and several older issues; reproduce them one by one per character action, command or quest on the current version. |

## Evidence and regression tests

Resource source: [MeChen618/AstaPS-Resource](https://github.com/MeChen618/AstaPS-Resource). Files checked in this round:

| File | Git blob / SHA-256 |
| --- | --- |
| `BinOutput/Ability/Temp/AvatarAbilities/ConfigAbility_Avatar_Vodyanitsa.json` | SHA-256 `2e525fa7c987da8b5b40173512f25feba3e8c3925ab1eb55c1bd0a9b68a9b273` |
| `BinOutput/Ability/Temp/EquipAbilities/ConfigAbility_Weapon_Catalyst2.json` | SHA-256 `cb05c5f52ea87ccaf708aec1e20489949ceb461697af584c4d08925d74052fae` |
| `Scripts/Scene/3/scene3_group133103157.lua` | Git blob `e304370c70617712d42b56cd97495f45da03eb56` |

7.2 protocol reference: `EvtBeingHealedNotify` in `go_proto/7.2.0/deobf-7.2.0.proto`.
Android sample `libyuanshen.so` SHA-256:
`e6aee61ab16f6eef534360024960f43df64b5705d79e3960d4194164e123a9f2`.
Its CmdID 1642 method is at `0x0da7c88c`; the native receive path at `0x09629844` reads two float
slots of the object. This cross-checks the structure but cannot on its own give the two heal
values a readable meaning.

49 targeted regression tests pass, covering healing, Bond of Life, default configuration,
Mt. Aocang, trial characters and native quest recovery. Full regression run: 1992 tests, 1985
passed, 7 skipped, 0 failed; the strict generated-protocol check and the JAR build pass.
Command:

```sh
./gradlew test lintGeneratedProtocolJava jar -PexcludeTags=integration -PskipHandbook=1
```

The `integration` resource audit needs the complete external resource pack; the minimal test
fixture cannot replace it.
