#!/bin/sh
# Draws the terrain without the game. Run it from the project folder.
#   tools/preview/run.sh map  out.png <seed> <x> <z> <blocks across>
#   tools/preview/run.sh view out.png <seed> <x> <z> <eye height> <heading in degrees>
#   tools/preview/run.sh atlas out.png <seed> <x> <z> <chunks seen around there>
set -e
classes=build/preview
mkdir -p "$classes"
javac -d "$classes" src/shared/java/com/fjordsandfathoms/terrain/*.java \
    src/shared/java/com/fjordsandfathoms/atlas/Chart.java src/shared/java/com/fjordsandfathoms/client/MapPainter.java tools/preview/TerrainPreview.java
java -cp "$classes" TerrainPreview "$@"
