# /// script
# requires-python = ">=3.11"
# dependencies = ["duckdb>=1.1"]
# ///
"""
Extrait un sous-ensemble pertinent d'Open Food Facts pour Itadaki.

Source par défaut : dump CSV officiel (TSV gzippé, ~1,6 Go, ~4,8 M produits), lu en
streaming par DuckDB : seul le résultat est écrit sur le disque.
Alternative : --parquet (export Hugging Face, 7,8 Go). DuckDB n'y lit que les colonnes
utiles, mais Hugging Face limite les requêtes anonymes (HTTP 429) : il faut un HF_TOKEN
ou un fichier local (--source).

Filtre :
  - produits vendus en France, avec un nom ;
  - valeurs nutritionnelles pour 100 g complètes et plausibles :
    kcal, protéines, glucides, lipides ;
  - dédoublonnage nom + marque ;
  - les N plus scannés (popularité), ce qui donne les aliments courants.

Sortie : CSV gzippé (quelques Mo), embarqué dans le backend et importé dans H2
au premier démarrage.

Usage :
  uv run tools/off-import/extract_off.py                           # 50 000 produits
  uv run tools/off-import/extract_off.py --limit 100000
  uv run tools/off-import/extract_off.py --source ~/off.csv.gz     # dump déjà téléchargé
  uv run tools/off-import/extract_off.py --parquet --source ~/food.parquet
"""
import argparse
import pathlib
import time

import duckdb

CSV_SOURCE = "https://static.openfoodfacts.org/data/en.openfoodfacts.org.products.csv.gz"
PARQUET_SOURCE = "https://huggingface.co/datasets/openfoodfacts/product-database/resolve/main/food.parquet"
DEFAULT_OUT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/data/off/off_foods.csv.gz"


def csv_base(source: str) -> str:
    def d(col: str) -> str:
        return f'TRY_CAST("{col}" AS DOUBLE)'

    return f"""
        SELECT
            code,
            product_name                                                  AS name,
            brands,
            main_category,
            array_to_string(string_split(categories_tags, ',')[-3:], ',') AS categories,
            {d('energy-kcal_100g')} AS kcal_100g,
            {d('proteins_100g')} AS proteins_100g,
            {d('carbohydrates_100g')} AS carbs_100g,
            {d('fat_100g')} AS fat_100g,
            {d('saturated-fat_100g')} AS saturated_fat_100g,
            {d('sugars_100g')} AS sugars_100g,
            {d('fiber_100g')} AS fiber_100g,
            {d('salt_100g')} AS salt_100g,
            nutriscore_grade,
            TRY_CAST(nova_group AS INTEGER)                               AS nova_group,
            {d('serving_quantity')}                                       AS serving_g,
            coalesce(TRY_CAST(unique_scans_n AS INTEGER), 0)              AS scans,
            nullif(image_small_url, '')                                   AS image_url
        FROM read_csv('{source}', delim = '\t', quote = '', escape = '', header = true,
                      all_varchar = true, ignore_errors = true, strict_mode = false,
                      max_line_size = 10000000, compression = 'gzip')
        WHERE list_contains(string_split(countries_tags, ','), 'en:france')
    """


def parquet_base(source: str) -> str:
    def n(name: str) -> str:
        return f"list_filter(nutriments, lambda x: x.name = '{name}')[1].\"100g\""

    return f"""
        SELECT
            code,
            coalesce(
                list_filter(product_name, lambda x: x.lang = 'fr')[1].text,
                list_filter(product_name, lambda x: x.lang = 'main')[1].text,
                product_name[1].text)                                     AS name,
            brands,
            categories_tags[-1]                                           AS main_category,
            array_to_string(categories_tags[-3:], ',')                    AS categories,
            {n('energy-kcal')} AS kcal_100g,
            {n('proteins')} AS proteins_100g,
            {n('carbohydrates')} AS carbs_100g,
            {n('fat')} AS fat_100g,
            {n('saturated-fat')} AS saturated_fat_100g,
            {n('sugars')} AS sugars_100g,
            {n('fiber')} AS fiber_100g,
            {n('salt')} AS salt_100g,
            nutriscore_grade,
            nova_group,
            TRY_CAST(serving_quantity AS DOUBLE)                          AS serving_g,
            coalesce(unique_scans_n, 0)                                   AS scans,
            NULL::VARCHAR                                                 AS image_url
        FROM read_parquet('{source}')
        WHERE list_contains(countries_tags, 'en:france')
          AND coalesce(obsolete, false) = false
    """


# Certains noms OFF contiennent une apostrophe échappée (d\'avoine) : on la nettoie.
CLEAN_NAME = "replace(trim(name), chr(92) || chr(39), chr(39))"


def build_query(base: str, limit: int) -> str:
    return f"""
    WITH raw AS ({base}),
    cleaned AS (SELECT * REPLACE ({CLEAN_NAME} AS name) FROM raw)
    SELECT * FROM cleaned
    WHERE name IS NOT NULL AND length(name) > 1
      AND kcal_100g BETWEEN 0 AND 900
      AND proteins_100g BETWEEN 0 AND 100
      AND carbs_100g BETWEEN 0 AND 100
      AND fat_100g BETWEEN 0 AND 100
      AND proteins_100g + carbs_100g + fat_100g <= 105
    QUALIFY row_number() OVER (PARTITION BY lower(name), coalesce(brands, '') ORDER BY scans DESC) = 1
    ORDER BY scans DESC, code
    LIMIT {limit}
    """


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--limit", type=int, default=50_000, help="nombre max de produits (défaut 50 000)")
    parser.add_argument("--out", type=pathlib.Path, default=DEFAULT_OUT)
    parser.add_argument("--parquet", action="store_true",
                        help="lire l'export Parquet (Hugging Face ou fichier local) au lieu du CSV")
    parser.add_argument("--source", help="URL ou chemin local (défaut : dump officiel CSV ou Parquet)")
    args = parser.parse_args()

    con = duckdb.connect()
    con.execute("INSTALL httpfs; LOAD httpfs;")
    con.execute("SET enable_progress_bar = true;")

    source = args.source or (PARQUET_SOURCE if args.parquet else CSV_SOURCE)
    base = parquet_base(source) if args.parquet else csv_base(source)

    args.out.parent.mkdir(parents=True, exist_ok=True)
    start = time.time()
    con.execute(f"COPY ({build_query(base, args.limit)}) TO '{args.out}' (HEADER, DELIMITER ',', COMPRESSION gzip)")
    rows = con.execute(f"SELECT count(*) FROM read_csv('{args.out}')").fetchone()[0]
    size = args.out.stat().st_size / 1024 / 1024
    print(f"{rows} produits -> {args.out} ({size:.1f} Mo) en {time.time() - start:.0f}s")


if __name__ == "__main__":
    main()
