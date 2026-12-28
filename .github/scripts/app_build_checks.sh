#!/usr/bin/env bash
# My Lift Squad's extra build check: R8 must keep the Gson model fields that
# backups and shared squads are read into.
set -euo pipefail
python3 .github/scripts/check_r8_keeps.py android/app/build/outputs/mapping/release/mapping.txt \
  'com.gooseco.myliftsquad.ui.viewmodel.BackupData:version,squads,orphanedFavourites' \
  'com.gooseco.myliftsquad.ui.viewmodel.BackupSquad:id,name,athletes' \
  'com.gooseco.myliftsquad.data.db.Athlete:id,squadId,name,slug,bestTotal,isFavourite,dataSource'
