#!/usr/bin/env bash
set -u
fail=0
for pass in 1 2; do
for scenario in idle new pending persisted old-habit route-save route-fail-close route-fail-retry; do
  echo "::group::pass-$pass/$scenario"
  if bash verification/task-editor-retention/run.sh "$scenario"; then echo "RETENTION_OK=$pass/$scenario"; else echo "RETENTION_FAILED=$pass/$scenario"; fail=1; fi
  echo "::endgroup::"
done
done
exit "$fail"
