#!/bin/sh
# -sourcepath : javac trouve seul les autres classes du serveur
mkdir -p out && javac --release 11 -encoding UTF-8 -sourcepath src -d out src/serveur/ServeurCentral.java src/client/ClientRmi.java src/test/*.java && echo "Compilation reussie"
