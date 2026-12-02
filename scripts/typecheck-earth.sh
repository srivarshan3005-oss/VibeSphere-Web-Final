#!/usr/bin/env bash
# Type-checks the Mission Earth package (+ ContentHider SPI and HmContentHider) against tools/typecheck-stubs. Needs a JDK 21.
set -euo pipefail
cd "$(dirname "$0")/.."
J=backend/src/main/java/com/vibesphere/api
OUT=$(mktemp -d)
javac -proc:none -d "$OUT" $(find tools/typecheck-stubs -name '*.java') $J/security/Role.java $J/safety/ContentHider.java $J/earth/*.java $J/notify/*.java backend/src/test/java/com/vibesphere/api/notify/NotificationRulesTest.java backend/src/test/java/com/vibesphere/api/earth/MeServiceTest.java \
  $J/humanity/HmContentHider.java $J/humanity/HmRepositories.java $J/humanity/Hm{Entry,Comment,Vote,Source,Member,Space}.java
echo "TYPECHECK OK ($(find "$OUT" -name '*.class' | wc -l) classes)"
