# Task editor configuration-retention verification

Baseline product source: public main `66f13a6d6671dac90082bd491ee590d859e77b28`.
Earlier observation run 50468030050 proved a lost draft on the actual API 33
screen both without Save and while Save was held before its disk write.
Use only the temporary `qa/task-editor-retention` branch. The matrix uses a
fresh verification package with no Internet/installer permissions, writes only
synthetic local tasks, and uses no reminder permissions or notifications.

- **idle:** type and rotate. A distinct Activity must show the same draft with
  original storage bytes unchanged.
- **pending:** hold the actual AppStore mutex, press Save, rotate with the UI
  busy, press Save again, release the mutex. Store must commit the same task
  exactly once; rotating after acknowledgement must not reuse the old launch
  intent, and a fresh explicit task intent must still open a new editor.
- **persisted:** call the same retained save owner and actual AppStore write,
  but pause the fixture writer's return after durable storage. Recreate before
  acknowledgement; same task ID and timestamp remain and its result is consumed
  once after the writer returns. The latch is in the fixture, not product code.
- **new:** begin a new task via the UI, hold the store, rotate during Save and
  activate Save again. Exactly one stable task ID is committed. Deliberately open
  another editor with identical content; it gets another distinct ID.

This verifies Android **configuration changes**, not OS process death. No draft
persistence was added. There is no automatic replay on recreation. If the
entire process dies around a write, this matrix does not recover an unsaved form
or establish durable acknowledgement semantics.
