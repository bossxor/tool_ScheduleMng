# Task draft recreation: Android observation only

Baseline: public main `66f13a6d6671dac90082bd491ee590d859e77b28`.
The `qa/task-draft-recreation` workflow does not change product sources. Its two
Android 13 jobs launch the real task editor in a fresh, dedicated debug app
without Internet or installer permissions. Each job seeds one synthetic task
with no reminders, types an unsaved title, and checks that a distinct landscape
activity replaces the portrait activity after a configuration change.

- `idle`: no Save tapped. Observe whether the prior draft remains visible or
  the editor reopens the original task, and compare the on-disk bytes.
- `pending`: hold the real store mutex, tap Save, verify the real editor is
  busy and the original bytes are still on disk, then rotate while the mutex
  still blocks the write. Observe the new editor/draft and compare the disk
  after releasing the gate. The same task ID must remain.

`DRAFT_RECREATION_OBSERVED` reports that the experiment ran, not that draft
recovery passed; record the separate `draft`, `saving_after_rotation`, `disk`
and `boundary` fields. A failure to reach a real editor or prove activity
recreation is a fixture hold, not an app result.

## Explicitly unresolved

The pending job tests rotation **before** a delayed write is released. It does
not establish what happens if disk commit succeeds but the Activity is lost
before receiving its acknowledgement, nor is it a process-death test. Do not
treat an unchanged file in this probe as evidence for those boundaries.

A future fix should retain editor route, draft and save outcome under one
configuration-retained owner, rather than independently saving the form and
resubmitting on recreation. For creation, use a stable mutation/task identity
and reconcile with the durable result before offering retry, so a late
acknowledgement cannot create a duplicate. Prove idle, pre-commit interruption,
and post-commit acknowledgement recovery separately before altering product
behavior.
