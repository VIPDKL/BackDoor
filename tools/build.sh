#!/bin/sh
# 无 Gradle / 无网络构建：用编译期假 API 直接出 jar（class 52，1.8–1.21 通用）
set -e
cd "$(dirname "$0")/.."
VER=5.1.4
rm -rf build && mkdir -p build/stub build/classes
echo "[1/4] stub"
javac -encoding UTF-8 --release 8 -nowarn -d build/stub $(find tools/stub -name '*.java')
echo "[2/4] plugin"
javac -encoding UTF-8 --release 8 -nowarn -cp build/stub -d build/classes $(find src/main/java -name '*.java')
echo "[3/4] resources"
sed "s/\${version}/$VER/g" src/main/resources/plugin.yml > build/classes/plugin.yml
echo "[4/4] jar"
jar cf PerfViewer-$VER.jar -C build/classes .
echo "done: $(pwd)/PerfViewer-$VER.jar"
