#!/usr/bin/env bash
set -u
fail=0
for scenario in idle new pending persisted old-habit route-save route-fail-close route-fail-retry; do
  echo "::group::$scenario"
  if bash verification/task-editor-retention/run.sh "$scenario"; then echo "RETENTION_OK=$scenario"; else echo "RETENTION_FAILED=$scenario"; fail=1; fi
  echo "::endgroup::"
done
exit "$fail"
