# Itadaki いただき

POC EPITA (cours Spring AI). Itadaki analyse la photo d'un plat : identification, macros
(glucides, lipides, protéines) et calories. L'utilisateur corrige l'IA (« ce n'est pas du
riz, c'est du quinoa ») et l'IA relance l'analyse de la même photo à partir de cette correction.
L'app garde l'historique des photos et des analyses, et suit la consommation dans le temps.

## Start Project

Prérequis : JDK 25, Docker, Ollama natif, Node.js ≥ 22 (détails dans [Prérequis](#prérequis)).
Toutes les commandes se lancent depuis la racine `itadaki/`.

```bash
# 0. Une seule fois : config locale
cp .env.example .env

# 1. Stockage des photos (RustFS) + création du bucket "itadaki-photos"
docker compose up -d
#    sans Ollama natif : docker compose --profile ollama up -d

# 2. Ollama (natif sur Mac) : il doit tourner, avec le modèle gemma4
ollama serve          # si l'app Ollama n'est pas déjà lancée
ollama pull gemma4    # une seule fois (sinon téléchargé au 1er démarrage du backend)

# 3. Backend → http://localhost:8080 (Swagger : /swagger-ui.html)
./mvnw spring-boot:run

# 4. Frontend → http://localhost:5173 (dans un autre terminal, /api est relayé vers :8080)
cd frontend && npm install && npm run dev
```

Tests : `./mvnw clean verify` (voir [Tests et couverture](#tests-et-couverture)). Garde le `clean`
après un changement d'arborescence, pour ne pas tester d'anciennes classes compilées restées dans `target/`.

Les URLs utiles sont listées dans [Lancement](#lancement).

## Stack

| Couche | Techno |
|---|---|
| Backend | Spring Boot 4.2 · Java 25 · Maven |
| IA | Spring AI 2.1 · Ollama · `gemma4` (vision + tool calling) |
| Données | Spring Data JPA · H2 (fichier `./data/h2`) |
| Référentiel nutritionnel | Open Food Facts (extrait filtré importé dans H2) |
| Photos | RustFS (stockage objet compatible S3), via Docker |
| API doc | springdoc-openapi 3.2 (Swagger UI) |
| Frontend | SvelteKit 3 (Svelte 5, TypeScript), en SPA statique |

## Fonctionnalités

**Cœur**
- **Analyse d'une photo** : plat, description, cuisine, ingrédients avec portions estimées, calories,
  protéines, glucides, lipides et fibres, niveau de confiance et plats alternatifs.
- **« Ce n'est pas ça, c'est … »** : correction en langage naturel (« ce n'est pas du riz, c'est du
  quinoa », « il n'y a pas de fromage », « la portion est deux fois plus petite »). L'IA reformule
  ce qu'elle a compris, relance l'analyse **de la même photo** en respectant toutes les corrections
  déjà faites, puis recalcule. Chaque tentative est conservée, avec l'écart par rapport à la
  précédente (ingrédients ajoutés, retirés ou modifiés, variation des kcal et des macros).
- **Correction manuelle** : quantités, ajout d'aliments depuis Open Food Facts, nom du plat.
- **Retour à une tentative** : on choisit l'analyse retenue pour les statistiques.
- **Historique** des photos et analyses par jour, **évolution** sur 7, 30 ou 90 jours (calories
  par rapport à l'objectif, macros empilées, répartition de l'énergie, plats fréquents, série de
  jours suivis).

**Bonus**
- Profil et **objectifs caloriques** : formule de Mifflin-St Jeor, niveau d'activité, objectif
  perte, maintien ou prise de poids, répartition des macros.
- **Score d'équilibre** A à E par repas, déterministe et expliqué (points gagnés ou perdus).
- **Conseils d'habitudes saines** générés par l'IA à partir des 7 derniers jours.
- **Coach en chat** : il consulte l'historique et le profil par tool calling et garde la
  mémoire de la conversation.
- **Indice à l'upload** (« c'est libanais »), affichage du modèle, de la durée et des tokens de
  chaque analyse, et **mémoire de l'IA visible** pour chaque repas.
- Gestion des erreurs : photo sans nourriture (422), Ollama arrêté (502), image illisible (400).

## Architecture Spring AI

Modèle ArchiMate des couches métier, application et technologie : [`docs/architecture`](docs/architecture/README.md)
(à importer dans Archi).

| Brique | Où | Usage |
|---|---|---|
| `ChatClient` ×4 | `ai/AiConfig` | `vision` (photo), `nutrition` (outils OFF), `assistant` (interprétation, conseils), `coach` |
| Entrée multimodale | `PlateVisionService` (`PlateVisionServiceImpl`) | photo jointe au message utilisateur (`Media`, JPEG) |
| Sortie structurée | `ai/output/*` | records Java : `PlateRecognition`, `CorrectionIntent`, `HealthInsights` |
| Prompts | `resources/prompts/*.st` | templates StringTemplate (système et utilisateur) |
| Mémoire | `SessionMemoryAdvisor` (session JDBC) | une session par photo (fil des tentatives, image comprise) et une pour le coach |
| Tool calling | `FoodTools`, `HistoryTools` | `searchFoods`, `getDailySummary`, `getMealsBetween`, `getProfileAndTargets` |
| Advisors | `AiConfig` | `StructuredOutputValidationAdvisor` (relance si le JSON est invalide), `AiCallMetricsAdvisor` (durée et tokens), `SimpleLoggerAdvisor` |

Principe : **le modèle perçoit et choisit, Java calcule.** Les totaux, les écarts, le score et la
cohérence kcal/macros (règle d'Atwater) sont calculés en Java, jamais par le LLM.

### Flux « ce n'est pas ça, c'est … » (`POST /api/meals/{id}/corrections`)

1. **Interprétation** (`CorrectionInterpreter`) : la phrase devient un `CorrectionIntent`
   (remplacements, ajouts, retraits, portions), affiché « Compris : … ».
2. **Ré-analyse** (`PlateVisionService`) : même session, donc même photo et tentatives précédentes
   en mémoire. **Toutes** les corrections accumulées sont envoyées comme contraintes.
3. **Garde-fou** (`CorrectionGuard`) : on vérifie en Java que les corrections sont appliquées. Si
   ce n'est pas le cas, on relance une fois en listant les problèmes.
4. **Ancrage nutritionnel** (`NutritionGrounder`) : seuls les ingrédients nouveaux ou modifiés
   repassent par les outils Open Food Facts. Les autres gardent leur référence.
5. **Calcul et historique** (`AnalysisAssembler`) : totaux, score et avertissements, puis
   enregistrement de la tentative n+1 et de l'écart avec la précédente.

## API REST

Documentation complète : Swagger UI (`/swagger-ui.html`).

| Domaine | Endpoints |
|---|---|
| Repas | `POST /api/meals` (multipart `photo`, `mealType`, `eatenAt`, `hint`) · `GET /api/meals` · `GET/PATCH/DELETE /api/meals/{id}` · `GET /api/meals/{id}/photo` |
| Correction | `POST /api/meals/{id}/corrections` · `PUT /api/meals/{id}/analyses/manual` · `POST /api/meals/{id}/analyses/{aid}/select` · `GET /api/meals/{id}/conversation` |
| Aliments | `GET /api/foods/search?q` · `GET /api/foods/{code}` |
| Suivi | `GET /api/stats/daily` · `GET /api/stats/trend` · `GET /api/stats/summary` |
| Profil | `GET/PUT /api/profile` |
| IA | `GET /api/insights` · `POST /api/coach/chat` · `GET/DELETE /api/coach/history` |

## Arborescence

```
itadaki/
├── pom.xml, mvnw, src/        # Backend Spring Boot (à la racine : projet généré par start.spring.io)
│   └── src/main/java/fr/epita/gitpushforce/itadaki/
│       ├── config/            # propriétés typées, S3, OpenAPI
│       ├── ai/                # ChatClients, prompts, advisor, outils
│       │   ├── output/        #   records de sortie structurée
│       │   ├── tool/          #   @Tool Open Food Facts et historique
│       │   └── advisor/       #   advisor de métriques (durée, tokens)
│       ├── controller/        # contrôleurs REST (Meal, Food, Stats, Insight, Profile)
│       ├── service/           # interfaces des services (couche métier)
│       │   └── impl/          #   implémentations (*Impl) : transactions, appels Spring AI
│       ├── repository/        # Spring Data JPA
│       ├── model/             # entités JPA et valeur nutritionnelle
│       │   └── enums/         #   énumérations du domaine
│       ├── dto/               # objets de l'API REST
│       ├── mapper/            # entités ↔ DTO, calculs d'une analyse
│       ├── component/         # composants transverses (image, import des aliments, score santé)
│       ├── client/            # client Open Food Facts
│       ├── util/              # utilitaires sans état (texte, Markdown, garde-fou des corrections)
│       └── exception/         # erreurs métier et handler HTTP
├── src/main/resources/
│   ├── application.properties
│   ├── prompts/               # prompts système (.st)
│   └── data/                  # extrait Open Food Facts (csv.gz) + aliments génériques cuisinés
├── frontend/                  # SvelteKit (npm)
├── tools/off-import/          # script d'extraction Open Food Facts (Python + DuckDB)
├── docker-compose.yml         # RustFS (+ Ollama en option)
└── .env.example               # config locale partagée par docker compose et Spring
```

Le backend reste à la racine : c'est la structure attendue par le sujet
(`src/main/resources/application.properties`) et par IntelliJ et `mvnw`. Le front, qui
a son propre outillage (npm), vit dans `frontend/`.

## Prérequis

- **JDK 25** (Temurin conseillé)
- **Docker** (Docker Desktop ou Engine + Compose v2)
- **Ollama** ≥ 0.30, installé nativement (recommandé sur macOS pour l'accélération GPU Metal).
  Les modèles sont téléchargés automatiquement au premier démarrage du backend ; on peut aussi
  le faire à la main :
  ```bash
  ollama pull gemma4      # variante e4b : vision + tool calling (~6,6 Go)
  ```
- **Node.js ≥ 22** et npm
- (optionnel) **uv**, pour régénérer l'extrait Open Food Facts

## Lancement

Les commandes de démarrage sont dans [Start Project](#start-project). Une fois l'app lancée :

| URL | Quoi |
|---|---|
| http://localhost:5173 | Front Svelte |
| http://localhost:8080/swagger-ui.html | Swagger UI |
| http://localhost:8080/api/docs | OpenAPI JSON |
| http://localhost:8080/api/actuator/health | Santé de l'application (base H2, disque) |
| http://localhost:8080/h2-console | Console H2 (`jdbc:h2:file:./data/h2/itadaki`, user `sa`, sans mot de passe) |
| http://localhost:9101/rustfs/console/ | Console RustFS (`itadaki` / `itadaki-secret`) |

## Commandes utiles

```bash
./mvnw clean verify                 # build + tests + rapport de couverture (sans Docker ni Ollama)
cd frontend && npm run check        # typage Svelte/TS
cd frontend && npm run lint         # prettier + eslint
cd frontend && npm run build        # build statique dans frontend/build
docker compose down                 # stop (les données RustFS restent dans un volume)
docker compose down -v              # stop + suppression des photos
rm -rf data/                        # réinitialise la base H2
uv run tools/off-import/extract_off.py   # régénère l'extrait Open Food Facts
```

## Tests et couverture

```bash
./mvnw clean verify                  # tests unitaires + rapport JaCoCo
open target/site/jacoco/index.html   # rapport de couverture détaillé (ligne par ligne)
```

Plus de 250 tests, qui tournent **sans Docker, sans Ollama et sans réseau** (profil `test` : H2 en
mémoire, import Open Food Facts désactivé). JaCoCo mesure environ **97 % des lignes** et
**88 % des branches** du backend.

| Zone | Ce qui est vérifié |
|---|---|
| Calculs (Java, jamais le LLM) | `Nutrients` (échelle, Atwater, arrondis), `AnalysisAssembler` (valeurs de la base × grammes, kcal incohérentes recalculées, référence « riz sec » écartée, plafonds, avertissements), `MealScoreCalculator` (notes A à E), objectifs Mifflin-St Jeor |
| Corrections | `CorrectionGuard`, `CorrectionIntent` (contraintes rejouées), `AnalysisMapper.diff` (ingrédients ajoutés, retirés, modifiés entre deux tentatives) |
| Orchestration | `MealServiceImpl` : analyse initiale, correction avec relance du garde-fou, édition manuelle, sélection d'une tentative, suppression et nettoyage en cas d'échec |
| Services IA | `PlateVisionServiceImpl`, `CorrectionInterpreterImpl`, `NutritionGrounderImpl`, `CoachServiceImpl`, `InsightServiceImpl`, outils `@Tool`, advisor de métriques |
| Données | `FoodImporter` (CSV, lots, lignes invalides), `FoodSearchServiceImpl` (classement), `StatsServiceImpl` (jour, évolution, série), client Open Food Facts, stockage S3, `ImageProcessor` |
| API REST | contrôleurs testés avec `MockMvc` (validation, bornes des paramètres, codes HTTP) et `GlobalExceptionHandler` (404, 400, 413, 422, 502) |

**Comment l'IA est testée sans modèle.** `support/FakeChatModel` est un faux `ChatModel` qui renvoie
des réponses prévues et garde les prompts reçus. Un vrai `ChatClient` est construit dessus : les
templates `.st`, le schéma JSON de la sortie structurée, la conversion en records et l'envoi de
l'image sont exercés pour de vrai. Seul le modèle est remplacé.

**Ce que les tests ne couvrent pas** : la qualité des réponses de gemma4 (non déterministe), qui se
juge à la main sur des photos, et le frontend (`npm run check` et `npm run lint` seulement).

## Configuration

Tout se règle dans `.env` (lu par docker compose **et** par Spring) ou par variables
d'environnement :

| Variable | Défaut | Rôle |
|---|---|---|
| `OLLAMA_BASE_URL` | `http://localhost:11434` | URL d'Ollama |
| `OLLAMA_MODEL` | `gemma4` | modèle vision (et outils par défaut) |
| `RUSTFS_ACCESS_KEY` / `RUSTFS_SECRET_KEY` | `itadaki` / `itadaki-secret` | identifiants S3 |
| `RUSTFS_API_PORT` / `RUSTFS_CONSOLE_PORT` | `9100` / `9101` | ports hôte de RustFS |
| `S3_BUCKET` | `itadaki-photos` | bucket des photos |

RustFS écoute sur 9100/9101 et non sur 9000/9001, ports souvent déjà pris (MinIO, autres projets).

## Données Open Food Facts

Voir [`tools/off-import/README.md`](tools/off-import/README.md). En bref : on embarque un extrait
de 50 000 produits courants en France (quelques Mo), importé dans H2 au premier démarrage.
L'API OFF ne sert qu'aux vignettes des produits. Données sous licence ODbL.

## Limites connues

- **gemma4 et la sortie structurée native** : Ollama renvoie HTTP 501 sur le paramètre `format`
  avec gemma4. Le schéma JSON passe donc par les instructions du prompt, et
  `StructuredOutputValidationAdvisor` relance l'appel si la réponse est invalide.
- **Appels d'outils parallèles** : avec Spring AI et Ollama, plusieurs appels d'outils dans la
  même réponse peuvent revenir vides. Les prompts demandent donc un appel à la fois, et l'outil
  `searchFoods` accepte une liste de termes.
- **Plats maison** : Open Food Facts recense surtout des produits emballés. On le complète avec
  125 aliments génériques cuisinés (`data/generic_foods.csv`, valeurs moyennes de type Ciqual).
- Les estimations de portions par l'IA restent approximatives : c'est précisément le rôle des
  corrections.
- Durée d'une analyse sur Apple M4 Pro : environ 10 s pour l'analyse initiale, 10 à 15 s pour une
  correction.
