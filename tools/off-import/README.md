# Import Open Food Facts → H2

## Le problème

| Source OFF | Taille | Produits |
|---|---|---|
| Dump CSV (`en.openfoodfacts.org.products.csv.gz`) | ~1,6 Go compressé, ~10 Go décompressé | ~4,8 M |
| Export Parquet (Hugging Face `openfoodfacts/product-database`) | 7,8 Go | ~4,8 M |
| API REST (`world.openfoodfacts.org`) | à la demande | rate-limit : ~10 recherches/min |

Une base H2 embarquée ne peut pas absorber 4,8 M de produits pour un POC (démarrage lent,
fichier de plusieurs Go). L'API seule ne suffit pas non plus : rate limit trop bas et pas de
réseau garanti le jour de la démo.

## La stratégie retenue : extrait filtré, embarqué

1. **Extraction hors ligne** (`extract_off.py`, DuckDB). Le script lit le dump CSV officiel
   (1,6 Go compressé) en streaming, ou un fichier déjà téléchargé (`--source`), ce qui prend
   environ 15 s en local. L'export Parquet de Hugging Face (`--parquet`) est aussi pris en charge,
   mais il est limité en requêtes anonymes (HTTP 429).
2. **Filtre** :
   - produits vendus en France, avec un nom ;
   - kcal, protéines, glucides et lipides pour 100 g présents et plausibles
     (macros ≤ 100 g, somme ≤ 105 g, kcal ≤ 900) ;
   - dédoublonnage nom + marque ;
   - les **50 000 produits les plus scannés**, c'est-à-dire les aliments réellement courants.
3. **Sortie** : `src/main/resources/data/off/off_foods.csv.gz` (50 000 produits, 3 Mo), versionné
   avec le backend. Le projet fonctionne donc sans réseau.
4. **Chargement dans H2** (`food/FoodImporter`) : au premier démarrage, si la table est vide, les
   125 aliments génériques (`data/generic_foods.csv`) puis l'extrait OFF sont lus en streaming
   (GZIP) et insérés par lots de 1 000. Durée : environ 1,5 s. La recherche (`FoodSearchService`)
   utilise un index sur le nom normalisé (sans accents, en minuscules), puis classe les résultats
   en Java : couverture des mots, priorité aux aliments génériques, popularité.
5. **Pas de recherche en ligne** : l'API de recherche OFF refuse souvent les requêtes sans compte.
   L'application n'appelle l'API que pour les vignettes des produits (API produit, lecture anonyme).

Colonnes extraites : `code, name, brands, main_category, categories, kcal_100g, proteins_100g,
carbs_100g, fat_100g, saturated_fat_100g, sugars_100g, fiber_100g, salt_100g,
nutriscore_grade, nova_group, serving_g, scans, image_url`.
L'application n'importe que celles qu'elle utilise (nom, marque, catégorie, kcal, macros, fibres,
Nutri-Score, portion, popularité, vignette).

Les vignettes des produits extraits avant l'ajout de `image_url` sont résolues à la demande
(`GET /api/foods/{code}/image`, API produit OFF, lecture anonyme) puis mises en cache dans H2.

> Limite connue : OFF recense surtout des **produits emballés**. Pour les plats maison (couscous,
> kebab…), l'IA décompose le plat en ingrédients (« semoule cuite », « poulet rôti »…), qui sont
> retrouvés en priorité dans la table des aliments génériques. La table **Ciqual** de l'ANSES
> (licence Etalab, environ 3 000 aliments) serait la suite logique, chargeable par le même
> mécanisme.

## Utilisation

```bash
# prérequis : uv (https://docs.astral.sh/uv/) ; DuckDB est installé automatiquement
uv run tools/off-import/extract_off.py                           # 50 000 produits (dump CSV en streaming)
uv run tools/off-import/extract_off.py --limit 100000            # plus large
uv run tools/off-import/extract_off.py --source ~/off.csv.gz     # dump déjà téléchargé (recommandé)
uv run tools/off-import/extract_off.py --parquet --source ~/food.parquet
```

Données © contributeurs Open Food Facts, sous licence
[ODbL](https://opendatacommons.org/licenses/odbl/1-0/).
