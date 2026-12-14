# Changelog

Toutes les modifications notables de ce projet seront documentées dans ce fichier.
Le format est basé sur [Keep a Changelog](https://keepachangelog.com/fr/1.0.0/), et ce projet adhère au [Semantic Versioning](https://semver.org/lang/fr/).

## [Unreleased]

## [1.1.0] - 2026-12-13

### Ajouté
- Assignation automatique d'un technicien à la création d'un incident (**F1 — Assignation automatique**).
- Indication de la mise hors service automatique d'un poste lorsque le seuil configuré d'incidents haute priorité non résolus est atteint (**F4 — Mise hors service automatique**).
- Téléchargement de l'export CSV des incidents depuis la liste (**F5 — Export CSV**).
- Ajout des manifestes Kubernetes autonomes (`k8s/` : Namespace, Deployment, Service, ConfigMap, Secret, Ingress) et du chart Helm (`charts/incidents-labo-backend/`) pour le déploiement sur AKS.

### Modifié
- Adaptation du pipeline CI/CD GitHub Actions et de la construction Docker pour prendre en charge les architectures multi-plateformes (`linux/amd64` et `linux/arm64`) sur GHCR.

## [1.0.0] - 2026-12-09

### Ajouté
- Initialisation du projet Spring Boot (`incidents-labo-api`) et configuration Gitflow.
- Ajout du `Dockerfile` (`eclipse-temurin:21-jre-alpine`) et du `.dockerignore`.
- Mise en place du pipeline CI/CD GitHub Actions (build et tests Maven sur JDK 21 et 25, publication d'image Docker sur GHCR et création automatique de GitHub Release avec le `.jar` sur tag `v*.*.*`).
- Ajout du `CHANGELOG.md` et du badge de statut CI dans le `README.md`.

### Modifié
- Passage de la version Java à **21** dans `pom.xml`.