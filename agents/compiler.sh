#!/bin/sh
mkdir -p out && javac --release 11 -encoding UTF-8 -d out src/agent/*.java src/test/*.java && echo "Compilation reussie"
