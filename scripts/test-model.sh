#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/model-tests
javac -d build/model-tests app/src/main/java/info/kolsms/hadoorcontrol/DoorAction.java app/src/main/java/info/kolsms/hadoorcontrol/HaCredentials.java app/src/main/java/info/kolsms/hadoorcontrol/HaEntity.java app/src/main/java/info/kolsms/hadoorcontrol/DoorProfile.java app/src/main/java/info/kolsms/hadoorcontrol/DoorList.java app/src/main/java/info/kolsms/hadoorcontrol/PullRefresh.java app/src/main/java/info/kolsms/hadoorcontrol/AccessStatus.java app/src/main/java/info/kolsms/hadoorcontrol/ServerProfiles.java app/src/main/java/info/kolsms/hadoorcontrol/LiveConnectionLifetime.java app/src/main/java/info/kolsms/hadoorcontrol/LiveUpdateQueue.java app/src/main/java/info/kolsms/hadoorcontrol/LiveReconnectPolicy.java app/src/main/java/info/kolsms/hadoorcontrol/DiagnosticHistory.java app/src/main/java/info/kolsms/hadoorcontrol/BackupCrypto.java app/src/main/java/info/kolsms/hadoorcontrol/BackupConfig.java tests/DoorListTest.java
java -cp build/model-tests info.kolsms.hadoorcontrol.DoorListTest
