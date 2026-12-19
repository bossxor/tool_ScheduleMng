#!/usr/bin/env bash
set -euo pipefail
case "$1" in
  previous-code) bash verification/task-editor-retention/run.sh old-habit-control ;;
  candidate) bash verification/task-editor-retention/all.sh ;;
  *) exit 2 ;;
esac
