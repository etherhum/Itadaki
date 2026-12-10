"""Génère docs/architecture/itadaki-archimate.xml (format d'échange Open Group, importable dans Archi)."""
import sys
import re
from xml.sax.saxutils import escape as e

OUT, ARCHI_REL = sys.argv[1], sys.argv[2]

# ---------------------------------------------------------------- éléments
E = {}
def el(i, t, name, doc=''):
    E[i] = (t, name, doc)

# Motivation
el('st-user', 'Stakeholder', 'Utilisateur soucieux de son alimentation')
el('st-jury', 'Stakeholder', 'Équipe pédagogique EPITA')
el('dr-saisie', 'Driver', 'Saisie manuelle des repas fastidieuse', 'Peser et saisir chaque aliment décourage le suivi.')
el('as-erreurs', 'Assessment', "L'IA confond des plats proches", 'Riz / quinoa, burger / kebab… : la photo seule ne suffit pas toujours.')
el('go-suivi', 'Goal', 'Suivre son alimentation à partir d’une photo')
el('go-fiable', 'Goal', 'Des estimations fiables et corrigeables')
el('co-sujet', 'Constraint', 'Stack imposée : Spring AI, JPA + H2, modèle local', 'Spring AI + Ollama (gemma4), Spring Data JPA, H2, stockage S3, Swagger.')
el('rq-analyse', 'Requirement', 'Estimer plat, calories et macros depuis une photo')
el('rq-historique', 'Requirement', 'Historique des repas et évolution')
el('rq-sources', 'Requirement', 'Valeurs issues d’une base nutritionnelle')
el('rq-correction', 'Requirement', 'Corriger l’IA en langage naturel', '« Ce n’est pas du riz, c’est du quinoa » : nouvelle tentative, historique conservé.')
el('pr-calc', 'Principle', 'Le LLM perçoit, Java calcule', 'Le modèle identifie les aliments et estime les grammes ; les calories et macros sont calculées en Java (règle d’Atwater).')

# Métier
el('ba-user', 'BusinessActor', 'Utilisateur')
el('be-photo', 'BusinessEvent', 'Repas photographié')
el('bp-analyser', 'BusinessProcess', 'Analyser un repas')
el('bp-corriger', 'BusinessProcess', 'Corriger l’analyse', '« Ce n’est pas ça, c’est … », ou ajout / retrait d’aliments à la main.')
el('bp-suivre', 'BusinessProcess', 'Suivre sa consommation', 'Historique, évolution, objectifs, coach.')
el('bo-repas', 'BusinessObject', 'Repas')
el('bo-analyse', 'BusinessObject', 'Analyse nutritionnelle')
el('bo-aliment', 'BusinessObject', 'Aliment de référence')
el('bo-profil', 'BusinessObject', 'Profil et objectifs')

# Application
el('as-analyse', 'ApplicationService', 'Analyse de photo', 'POST /api/meals')
el('as-correction', 'ApplicationService', 'Correction d’analyse', 'POST /api/meals/{id}/corrections, PUT …/analyses/manual, POST …/analyses/{aid}/select')
el('as-suivi', 'ApplicationService', 'Suivi, statistiques et coach', '/api/stats, /api/insights, /api/coach')
el('as-recherche', 'ApplicationService', 'Recherche d’aliments', 'GET /api/foods/search : « poulet carrefour », « skyr myrtille »…')
el('ac-front', 'ApplicationComponent', 'Front Svelte', 'SvelteKit (SPA), proxy Vite vers /api.')
el('ai-ui', 'ApplicationInterface', 'Interface web')
el('ac-api', 'ApplicationComponent', 'Backend Itadaki (Spring Boot)', 'Architecture en couches : controller → service (interfaces) → service.impl → repository → model ; dto, mapper, component, client, util, exception, config ; ai (Spring AI).')
el('ai-rest', 'ApplicationInterface', 'API REST (Swagger)', '/swagger-ui.html')
el('ac-analysis', 'ApplicationComponent', 'Pipeline d’analyse', 'MealController → MealService (MealServiceImpl), PlateVisionService, NutritionGrounder (interfaces + *Impl), AnalysisAssembler (mapper)')
el('ac-correction', 'ApplicationComponent', 'Pipeline de correction', 'CorrectionInterpreter (interface + CorrectionInterpreterImpl), CorrectionGuard (util)')
el('ac-suivi', 'ApplicationComponent', 'Suivi et coach', 'StatsController, InsightController → StatsService, InsightService, CoachService (interfaces + *Impl), HistoryTools (ai.tool)')
el('ac-jpa', 'ApplicationComponent', 'Spring Data JPA')
el('ac-s3', 'ApplicationComponent', 'Stockage photos (S3)', 'PhotoStorageService (interface + PhotoStorageServiceImpl), ImageProcessor (component)')
el('ac-ia', 'ApplicationComponent', 'Module IA – Spring AI', '4 ChatClient (vision, nutrition, assistant, coach), Media, sortie structurée, @Tool, SessionMemoryAdvisor, advisors.')
el('ac-offapi', 'ApplicationComponent', 'API Open Food Facts (externe)', 'Utilisée uniquement pour les vignettes produits.')
el('ev-photo', 'ApplicationEvent', 'Photo reçue')
el('ev-corr', 'ApplicationEvent', 'Phrase de correction reçue')
el('ap-store', 'ApplicationProcess', 'Normaliser et stocker la photo', 'ImageProcessor (component) + PhotoStorageService / PhotoStorageServiceImpl (RustFS)')
el('ap-vision', 'ApplicationProcess', 'Reconnaître le plat (vision)', 'PlateVisionService / PlateVisionServiceImpl : image via Media → record PlateRecognition')
el('ap-ground', 'ApplicationProcess', 'Ancrer sur la base (tool calling)', 'NutritionGrounder / NutritionGrounderImpl : le modèle appelle @Tool searchFoods')
el('ap-calc', 'ApplicationProcess', 'Calculer nutriments et score (Java)', 'AnalysisAssembler (package mapper) : grammes × valeurs /100 g, Atwater, score A–E')
el('ap-interpret', 'ApplicationProcess', 'Interpréter la correction', 'CorrectionInterpreter / CorrectionInterpreterImpl → record CorrectionIntent (« Compris : … »)')
el('ap-revision', 'ApplicationProcess', 'Ré-analyser avec contraintes', 'Même photo, session du repas, toutes les corrections accumulées')
el('ap-guard', 'ApplicationProcess', 'Vérifier les corrections', 'CorrectionGuard (package util, Java) : une relance si une correction est ignorée')
el('do-meal', 'DataObject', 'Meal', 'photoKey, eatenAt, mealType, aiSessionId, currentAnalysis')
el('do-analysis', 'DataObject', 'Analysis (tentative)', 'attemptNumber, trigger, userFeedback, correctionIntentJson, dishName, totaux, healthScore')
el('do-item', 'DataObject', 'AnalysisItem', 'name, grams, nutriments, source, foodCode')
el('do-food', 'DataObject', 'FoodReference', 'code, name, brands, valeurs /100 g, Nutri-Score, source')
el('do-profile', 'DataObject', 'UserProfile')
el('do-session', 'DataObject', 'Session IA (AI_SESSION)', 'Tables créées par Spring AI : une session par photo + une pour le coach')
el('do-photo', 'DataObject', 'Photo du repas')

# Technologie
el('dv-poste', 'Device', 'Poste local (macOS)')
el('ss-browser', 'SystemSoftware', 'Navigateur web')
el('ss-node', 'SystemSoftware', 'Node.js · Vite (dev :5173)')
el('ss-jvm', 'SystemSoftware', 'JVM 25 · Spring Boot 4.2 (:8080)')
el('ss-h2', 'SystemSoftware', 'H2 (embarqué, mode fichier)')
el('ss-ollama', 'SystemSoftware', 'Ollama (:11434)')
el('ss-docker', 'SystemSoftware', 'Docker')
el('ss-rustfs', 'SystemSoftware', 'RustFS (S3 :9100)')
el('nd-off', 'Node', 'Serveurs Open Food Facts (Internet)')
el('ts-sql', 'TechnologyService', 'Persistance SQL (JDBC)')
el('ts-s3', 'TechnologyService', 'Stockage objet S3')
el('ts-llm', 'TechnologyService', 'Inférence LLM (vision + outils)')
el('ar-frontend', 'Artifact', 'frontend (SvelteKit)')
el('ar-backend', 'Artifact', 'itadaki (application Spring Boot)')
el('ar-off', 'Artifact', 'off_foods.csv.gz (50 000 produits)', 'Extrait filtré du dump Open Food Facts, importé dans H2 au premier démarrage.')
el('ar-generic', 'Artifact', 'generic_foods.csv (aliments cuisinés)')
el('ar-db', 'Artifact', 'data/h2/itadaki.mv.db')
el('ar-gemma', 'Artifact', 'Modèle gemma4')
el('ar-photos', 'Artifact', 'Bucket itadaki-photos')

# Regroupements (fonds colorés)
el('g-biz', 'Grouping', 'Couche métier')
el('g-app', 'Grouping', 'Couche application')
el('g-tech', 'Grouping', 'Couche technologie')
el('g-h2', 'Grouping', 'Persisté dans H2 (data/h2/itadaki.mv.db)')

# ---------------------------------------------------------------- relations
R = {}
def rel(t, s, d, name='', access=None):
    rid = f'r-{t[:3].lower()}-{s}-{d}'
    assert rid not in R, rid
    R[rid] = (t, s, d, name, access)
    return rid

# Motivation
rel('Association', 'st-user', 'dr-saisie')
rel('Association', 'st-jury', 'co-sujet')
rel('Influence', 'dr-saisie', 'go-suivi')
rel('Influence', 'as-erreurs', 'go-fiable')
for r_, g in [('rq-analyse', 'go-suivi'), ('rq-historique', 'go-suivi'), ('rq-sources', 'go-fiable'),
              ('rq-correction', 'go-fiable'), ('pr-calc', 'go-fiable')]:
    rel('Realization', r_, g)
for s_, r_ in [('as-analyse', 'rq-analyse'), ('as-suivi', 'rq-historique'), ('as-recherche', 'rq-sources'),
               ('as-correction', 'rq-correction'), ('ap-calc', 'pr-calc')]:
    rel('Realization', s_, r_)
# Métier
for p in ['bp-analyser', 'bp-corriger', 'bp-suivre']:
    rel('Assignment', 'ba-user', p)
rel('Triggering', 'be-photo', 'bp-analyser')
rel('Triggering', 'bp-analyser', 'bp-corriger', 'si l’IA se trompe')
rel('Composition', 'bo-repas', 'bo-analyse', '1..* tentatives')
# Application ↔ métier
rel('Serving', 'as-analyse', 'bp-analyser')
rel('Serving', 'as-correction', 'bp-corriger')
rel('Serving', 'as-suivi', 'bp-suivre')
rel('Serving', 'ai-ui', 'ba-user')
rel('Realization', 'ac-analysis', 'as-analyse')
rel('Realization', 'ac-correction', 'as-correction')
rel('Realization', 'ac-suivi', 'as-suivi')
rel('Serving', 'ai-rest', 'ac-front', 'JSON /api')
rel('Serving', 'ac-offapi', 'ac-api', 'vignettes')
rel('Composition', 'ac-front', 'ai-ui')
for c in ['ai-rest', 'ac-analysis', 'ac-correction', 'ac-suivi', 'ac-jpa', 'ac-s3', 'ac-ia']:
    rel('Composition', 'ac-api', c)
# Pipeline
for p in ['ap-vision', 'ap-ground', 'ap-interpret', 'ap-revision']:
    rel('Assignment', 'ac-ia', p)
rel('Triggering', 'ev-photo', 'ap-store')
rel('Triggering', 'ap-store', 'ap-vision')
rel('Triggering', 'ap-vision', 'ap-ground')
rel('Triggering', 'ap-ground', 'ap-calc')
rel('Triggering', 'ev-corr', 'ap-interpret')
rel('Triggering', 'ap-interpret', 'ap-revision')
rel('Triggering', 'ap-revision', 'ap-guard')
rel('Triggering', 'ap-guard', 'ap-ground', 'corrections respectées')
rel('Flow', 'ap-guard', 'ap-revision', 'écart : 1 relance')
rel('Access', 'ap-store', 'do-photo', access='Write')
rel('Access', 'ap-ground', 'do-food', access='Read')
rel('Access', 'ap-calc', 'do-analysis', 'tentative n+1 + écart', access='Write')
rel('Access', 'ap-revision', 'do-session', 'relit les tentatives', access='ReadWrite')
# Données
rel('Realization', 'do-meal', 'bo-repas')
rel('Realization', 'do-analysis', 'bo-analyse')
rel('Realization', 'do-food', 'bo-aliment')
rel('Realization', 'do-profile', 'bo-profil')
rel('Composition', 'do-meal', 'do-analysis', '1..* tentatives')
rel('Composition', 'do-analysis', 'do-item', '1..* ingrédients')
rel('Association', 'do-item', 'do-food', 'foodCode')
rel('Association', 'do-session', 'do-meal', 'aiSessionId')
rel('Association', 'do-meal', 'do-photo', 'photoKey')
rel('Realization', 'ar-off', 'do-food')
rel('Realization', 'ar-generic', 'do-food')
rel('Realization', 'ar-photos', 'do-photo')
# Technologie
rel('Serving', 'ts-sql', 'ac-jpa')
rel('Serving', 'ts-s3', 'ac-s3')
rel('Serving', 'ts-llm', 'ac-ia')
rel('Realization', 'ss-h2', 'ts-sql')
rel('Realization', 'ss-rustfs', 'ts-s3')
rel('Realization', 'ss-ollama', 'ts-llm')
rel('Association', 'ar-off', 'ss-h2', 'importé dans')
rel('Assignment', 'ss-ollama', 'ar-gemma')
rel('Realization', 'ar-backend', 'ac-api')
rel('Realization', 'ar-frontend', 'ac-front')
for c in ['ss-browser', 'ss-node', 'ss-jvm', 'ss-ollama', 'ss-docker']:
    rel('Aggregation', 'dv-poste', c)
rel('Aggregation', 'ss-jvm', 'ss-h2')
rel('Aggregation', 'ss-docker', 'ss-rustfs')
rel('Assignment', 'ss-node', 'ar-frontend')
rel('Assignment', 'ss-jvm', 'ar-backend')
rel('Assignment', 'ss-jvm', 'ar-off')
rel('Assignment', 'ss-h2', 'ar-db')
rel('Assignment', 'ss-rustfs', 'ar-photos')
rel('Serving', 'ss-node', 'ss-browser', 'pages + proxy /api')
rel('Serving', 'ss-jvm', 'ss-node', 'API REST /api')
rel('Serving', 'ss-ollama', 'ss-jvm', 'HTTP :11434')
rel('Serving', 'ss-rustfs', 'ss-jvm', 'S3 :9100')
rel('Serving', 'nd-off', 'ss-jvm', 'HTTPS : vignettes')

# ---------------------------------------------------------------- validation contre la table d'Archi
keys = dict(c='Composition', f='Flow', g='Aggregation', i='Assignment', n='Influence', o='Association',
            r='Realization', s='Specialization', t='Triggering', v='Serving', a='Access')
allowed = {}
for src, body in re.findall(r'<source concept="(\w+)">(.*?)</source>', open(ARCHI_REL).read(), re.S):
    for tgt, letters in re.findall(r'<target concept="(\w+)" relations="(\w*)"', body):
        allowed[(src, tgt)] = {keys[ch] for ch in letters}
assert len(allowed) > 1000
for rid, (t, s, d, *_) in R.items():
    ok = t in allowed.get((E[s][0], E[d][0]), set())
    assert ok, f'relation invalide : {t} {E[s][0]} → {E[d][0]} ({rid})'

# ---------------------------------------------------------------- vues
W, H = 240, 70
X = [40 + 300 * i for i in range(6)]
cx = lambda i: X[i] + W // 2
VIEWS = []

def view(name, nodes, conns):
    """nodes : (id, x, y, w, h, enfants, couleur) ; conns : (relation, [points de passage])"""
    VIEWS.append((name, nodes, conns))

def N(i, x, y, w=W, h=H, kids=(), fill=None):
    return (i, x, y, w, h, list(kids), fill)

def C(t, s, d, bps=()):
    rid = f'r-{t[:3].lower()}-{s}-{d}'
    assert rid in R, rid
    return (rid, list(bps))

# 1 · Motivation
view('1 · Motivation : pourquoi Itadaki', [
    N('st-user', X[0], 40), N('dr-saisie', X[1], 40), N('as-erreurs', X[3], 40), N('st-jury', X[5], 40),
    N('go-suivi', X[1], 200), N('go-fiable', X[3], 200), N('co-sujet', X[5], 200),
    N('rq-analyse', X[0], 360), N('rq-historique', X[1], 360), N('rq-sources', X[2], 360),
    N('rq-correction', X[3], 360), N('pr-calc', X[4], 360),
    N('as-analyse', X[0], 520), N('as-suivi', X[1], 520), N('as-recherche', X[2], 520),
    N('as-correction', X[3], 520), N('ap-calc', X[4], 520),
], [
    C('Association', 'st-user', 'dr-saisie'), C('Association', 'st-jury', 'co-sujet'),
    C('Influence', 'dr-saisie', 'go-suivi'), C('Influence', 'as-erreurs', 'go-fiable'),
    C('Realization', 'rq-analyse', 'go-suivi'), C('Realization', 'rq-historique', 'go-suivi'),
    C('Realization', 'rq-sources', 'go-fiable'), C('Realization', 'rq-correction', 'go-fiable'),
    C('Realization', 'pr-calc', 'go-fiable'),
    C('Realization', 'as-analyse', 'rq-analyse'), C('Realization', 'as-suivi', 'rq-historique'),
    C('Realization', 'as-recherche', 'rq-sources'), C('Realization', 'as-correction', 'rq-correction'),
    C('Realization', 'ap-calc', 'pr-calc'),
])

# 2 · Vue en couches
view('2 · Vue en couches (vue d’ensemble)', [
    N('g-biz', 20, 20, 1840, 160, fill=(255, 255, 220), kids=[
        N('ba-user', X[0], 80), N('be-photo', X[1], 80), N('bp-analyser', X[2], 80),
        N('bp-corriger', X[3], 80), N('bp-suivre', X[4], 80)]),
    N('g-app', 20, 200, 1840, 460, fill=(225, 247, 247), kids=[
        N('as-analyse', X[2], 240), N('as-correction', X[3], 240), N('as-suivi', X[4], 240),
        N('ac-front', 40, 490, 240, 170 - 0, kids=[N('ai-ui', 55, 540, 210, 70)]),
        N('ac-api', 340, 400, 1180, 240, kids=[
            N('ac-analysis', X[2], 430), N('ac-correction', X[3], 430), N('ac-suivi', X[4], 430),
            N('ai-rest', 360, 540, 200, 70), N('ac-jpa', 590, 540, 220, 70),
            N('ac-s3', 830, 540, 220, 70), N('ac-ia', 1080, 540, 420, 70)]),
        N('ac-offapi', 1580, 485)]),
    N('g-tech', 20, 680, 1840, 270, fill=(234, 244, 227), kids=[
        N('ts-sql', 590, 740, 220, 70), N('ts-s3', 830, 740, 220, 70), N('ts-llm', 1180, 740, 220, 70),
        N('ar-off', 340, 860, 220, 70), N('ss-h2', 590, 860, 220, 70), N('ss-rustfs', 830, 860, 220, 70),
        N('ss-ollama', 1180, 860, 220, 70), N('ar-gemma', 1430, 860, 220, 70)]),
], [
    C('Assignment', 'ba-user', 'bp-analyser', [(cx(0), 64), (cx(2), 64)]),
    C('Assignment', 'ba-user', 'bp-corriger', [(cx(0), 54), (cx(3), 54)]),
    C('Assignment', 'ba-user', 'bp-suivre', [(cx(0), 44), (cx(4), 44)]),
    C('Triggering', 'be-photo', 'bp-analyser'), C('Triggering', 'bp-analyser', 'bp-corriger'),
    C('Serving', 'as-analyse', 'bp-analyser'), C('Serving', 'as-correction', 'bp-corriger'),
    C('Serving', 'as-suivi', 'bp-suivre'), C('Serving', 'ai-ui', 'ba-user'),
    C('Realization', 'ac-analysis', 'as-analyse'), C('Realization', 'ac-correction', 'as-correction'),
    C('Realization', 'ac-suivi', 'as-suivi'),
    C('Serving', 'ai-rest', 'ac-front'), C('Serving', 'ac-offapi', 'ac-api'),
    C('Serving', 'ts-sql', 'ac-jpa'), C('Serving', 'ts-s3', 'ac-s3'), C('Serving', 'ts-llm', 'ac-ia'),
    C('Realization', 'ss-h2', 'ts-sql'), C('Realization', 'ss-rustfs', 'ts-s3'),
    C('Realization', 'ss-ollama', 'ts-llm'),
    C('Association', 'ar-off', 'ss-h2'), C('Assignment', 'ss-ollama', 'ar-gemma'),
])

# 3 · Pipeline IA
view('3 · Pipeline IA : analyse et « ce n’est pas ça »', [
    N('do-photo', X[1], 40), N('do-food', X[3], 40), N('do-analysis', X[4], 40),
    N('ev-photo', X[0], 200), N('ap-store', X[1], 200), N('ap-calc', X[4], 200),
    N('ac-ia', 615, 160, 590, 370, kids=[
        N('ap-vision', X[2], 200), N('ap-ground', X[3], 200),
        N('ap-interpret', X[2], 420), N('ap-revision', X[3], 420)]),
    N('ev-corr', X[1], 420), N('ap-guard', X[4], 420),
    N('do-session', X[3], 600),
], [
    C('Triggering', 'ev-photo', 'ap-store'), C('Triggering', 'ap-store', 'ap-vision'),
    C('Triggering', 'ap-vision', 'ap-ground'), C('Triggering', 'ap-ground', 'ap-calc'),
    C('Triggering', 'ev-corr', 'ap-interpret'), C('Triggering', 'ap-interpret', 'ap-revision'),
    C('Triggering', 'ap-revision', 'ap-guard'),
    C('Triggering', 'ap-guard', 'ap-ground', [(cx(4), 340), (cx(3), 340)]),
    C('Flow', 'ap-guard', 'ap-revision', [(cx(4), 395), (cx(3), 395)]),
    C('Access', 'ap-store', 'do-photo'), C('Access', 'ap-ground', 'do-food'),
    C('Access', 'ap-calc', 'do-analysis'), C('Access', 'ap-revision', 'do-session'),
])

# 4 · Données
view('4 · Données : un repas, plusieurs tentatives', [
    N('bo-repas', X[1], 40), N('bo-analyse', X[2], 40), N('bo-aliment', X[4], 40), N('bo-profil', X[5], 40),
    N('g-h2', 20, 160, 1800, 140, fill=(240, 240, 250), kids=[
        N('do-session', X[0], 200), N('do-meal', X[1], 200), N('do-analysis', X[2], 200),
        N('do-item', X[3], 200), N('do-food', X[4], 200), N('do-profile', X[5], 200)]),
    N('do-photo', X[1], 360), N('ar-off', 1110, 360), N('ar-generic', 1370, 360),
    N('ar-photos', X[1], 520),
], [
    C('Composition', 'bo-repas', 'bo-analyse'),
    C('Realization', 'do-meal', 'bo-repas'), C('Realization', 'do-analysis', 'bo-analyse'),
    C('Realization', 'do-food', 'bo-aliment'), C('Realization', 'do-profile', 'bo-profil'),
    C('Association', 'do-session', 'do-meal'), C('Composition', 'do-meal', 'do-analysis'),
    C('Composition', 'do-analysis', 'do-item'), C('Association', 'do-item', 'do-food'),
    C('Association', 'do-meal', 'do-photo'), C('Realization', 'ar-photos', 'do-photo'),
    C('Realization', 'ar-off', 'do-food'), C('Realization', 'ar-generic', 'do-food'),
])

# 5 · Déploiement
view('5 · Déploiement local', [
    N('nd-off', 570, 30, 220, 70),
    N('dv-poste', 20, 140, 1330, 700, kids=[
        N('ss-browser', 60, 210, 260, 70),
        N('ss-node', 40, 360, 300, 180, kids=[N('ar-frontend', 60, 415, 260, 70)]),
        N('ss-jvm', 400, 320, 560, 260, kids=[
            N('ar-backend', 420, 370, 250, 70), N('ss-h2', 690, 370, 250, 70),
            N('ar-off', 420, 480, 250, 70), N('ar-db', 690, 480, 250, 70)]),
        N('ss-ollama', 1020, 320, 300, 260, kids=[N('ar-gemma', 1045, 415, 250, 70)]),
        N('ss-docker', 400, 640, 560, 180, kids=[
            N('ss-rustfs', 420, 680, 520, 120, kids=[N('ar-photos', 440, 715, 240, 70)])])]),
], [
    C('Serving', 'ss-node', 'ss-browser'), C('Serving', 'ss-jvm', 'ss-node'),
    C('Serving', 'ss-ollama', 'ss-jvm'), C('Serving', 'ss-rustfs', 'ss-jvm'),
    C('Serving', 'nd-off', 'ss-jvm'), C('Assignment', 'ss-h2', 'ar-db'),
])

# ---------------------------------------------------------------- écriture
o = ['<?xml version="1.0" encoding="UTF-8"?>',
     '<model xmlns="http://www.opengroup.org/xsd/archimate/3.0/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" '
     'xsi:schemaLocation="http://www.opengroup.org/xsd/archimate/3.0/ http://www.opengroup.org/xsd/archimate/3.1/archimate3_Diagram.xsd" identifier="id-itadaki">',
     '  <name xml:lang="fr">Itadaki</name>',
     '  <documentation xml:lang="fr">POC EPITA (cours Spring AI), équipe gitpushforce : analyse nutritionnelle d’une photo de plat et corrections « ce n’est pas ça, c’est … ».</documentation>',
     '  <elements>']
for i, (t, n, d) in E.items():
    doc = f'<documentation xml:lang="fr">{e(d)}</documentation>' if d else ''
    o.append(f'    <element identifier="id-{i}" xsi:type="{t}"><name xml:lang="fr">{e(n)}</name>{doc}</element>')
o.append('  </elements>')
o.append('  <relationships>')
for rid, (t, s, d, n, acc) in R.items():
    a = f' accessType="{acc}"' if acc else ''
    nm = f'<name xml:lang="fr">{e(n)}</name>' if n else ''
    o.append(f'    <relationship identifier="id-{rid}" source="id-{s}" target="id-{d}" xsi:type="{t}"{a}>{nm}</relationship>')
o.append('  </relationships>')
o.append('  <views>\n    <diagrams>')
for vi, (name, nodes, conns) in enumerate(VIEWS):
    o.append(f'      <view identifier="id-view-{vi + 1}" xsi:type="Diagram">')
    o.append(f'        <name xml:lang="fr">{e(name)}</name>')
    def write(n, depth):
        i, x, y, w, h, kids, fill = n
        pad = '  ' * depth
        o.append(f'{pad}<node identifier="n{vi + 1}-{i}" elementRef="id-{i}" xsi:type="Element" x="{x}" y="{y}" w="{w}" h="{h}">')
        if fill:
            o.append(f'{pad}  <style><fillColor r="{fill[0]}" g="{fill[1]}" b="{fill[2]}"/><lineColor r="140" g="140" b="140"/></style>')
        for k in kids:
            write(k, depth + 1)
        o.append(f'{pad}</node>')
    for n in nodes:
        write(n, 4)
    for rid, bps in conns:
        t, s, d, *_ = R[rid]
        o.append(f'        <connection identifier="c{vi + 1}-{rid}" relationshipRef="id-{rid}" xsi:type="Relationship" source="n{vi + 1}-{s}" target="n{vi + 1}-{d}">')
        for x, y in bps:
            o.append(f'          <bendpoint x="{x}" y="{y}"/>')
        o.append('        </connection>')
    o.append('      </view>')
o.append('    </diagrams>\n  </views>\n</model>')
open(OUT, 'w').write('\n'.join(o) + '\n')
print(f'{len(E)} éléments, {len(R)} relations, {len(VIEWS)} vues')
