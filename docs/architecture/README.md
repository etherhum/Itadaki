# Architecture (ArchiMate)

`itadaki-archimate.xml` : le modèle ArchiMate du projet, au format d'échange Open Group.

Pour l'ouvrir dans [Archi](https://www.archimatetool.com/) : **File › Import › Open Exchange XML Model…**,
puis **Window › Models** et double-clic sur une vue (dossier *Views*).

| Vue | Contenu |
|---|---|
| 1 · Motivation | parties prenantes, objectifs, exigences et principe « le LLM perçoit, Java calcule », réalisés par les services |
| 2 · Vue en couches | métier → application → technologie, de l'utilisateur jusqu'à Ollama, H2 et RustFS |
| 3 · Pipeline IA | enchaînement analyse / correction, processus assignés au module Spring AI, relance du contrôle |
| 4 · Données | objets métier, objets de données (entités JPA, session Spring AI) et artefacts qui les fournissent |
| 5 · Déploiement local | poste, JVM, Node, Ollama, Docker / RustFS, API Open Food Facts |

Chaque élément a une description (onglet *Properties*) : classe Java, endpoint ou rôle.

Le fichier est généré par `generate_archimate.py`, qui vérifie chaque relation contre la table des relations
autorisées d'Archi :

```bash
python3 generate_archimate.py itadaki-archimate.xml \
  /Applications/Archi.app/Contents/Eclipse/plugins/com.archimatetool.model_*/model/relationships.xml
```
