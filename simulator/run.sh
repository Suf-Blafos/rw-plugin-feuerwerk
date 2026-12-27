#!/bin/bash
# Baut das Plugin und spielt es ohne Spiel durch. Aufruf: simulator/run.sh /pfad/zu/RisingWorld/Data/SDK/PluginAPI.jar
# Builds the plugin and runs it without the game. Usage: simulator/run.sh /path/to/RisingWorld/Data/SDK/PluginAPI.jar
set -e
API=$(realpath "${1:?Pfad zur PluginAPI.jar fehlt / path to PluginAPI.jar missing}"); cd "$(dirname "$0")/.."; R=$PWD
rm -rf build; mkdir -p build/plugin build/lader build/probe build/lauf/sim/daten
javac --release 21 -nowarn -cp "$API" -d build/plugin plugin/src/feuerwerk/*.java
cp -r plugin/resources build/plugin/
jar --create --file build/Feuerwerk.jar -C build/plugin .
cp build/Feuerwerk.jar build/lauf/sim/daten/
javac -nowarn --add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED -d build/lader simulator/Lader.java simulator/Rec.java
javac -nowarn -cp "$API:build/plugin:build/lader" -d build/probe simulator/Probe.java
cd build/lauf
java -Djava.awt.headless=true --add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED -cp "$R/build/lader" Lader "$API" "$R/build/plugin" "$R/build/probe" "$PWD/sim/daten"
