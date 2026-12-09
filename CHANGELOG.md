# Changelog

Toutes les modifications notables de ce projet seront documentées dans ce fichier.
Le format est basé sur [Keep a Changelog](https://keepachangelog.com/fr/1.0.0/), et ce projet adhère au [Semantic Versioning](https://semver.org/lang/fr/).

## [Unreleased]

## [1.0.0] - 2026-12-09

### Ajouté
- Initialisation du projet Spring Boot (`incidents-labo-api`) et configuration Gitflow.
- Ajout du `Dockerfile` (`eclipse-temurin:21-jre-alpine`) et du `.dockerignore`.
- Mise en place du pipeline CI/CD GitHub Actions (build et tests Maven sur JDK 21 et 25, publication d'image Docker sur GHCR et création automatique de GitHub Release avec le `.jar` sur tag `v*.*.*`).
- Ajout du `CHANGELOG.md` et du badge de statut CI dans le `README.md`.

### Modifié
- Passage de la version Java à **21** dans `pom.xml`.