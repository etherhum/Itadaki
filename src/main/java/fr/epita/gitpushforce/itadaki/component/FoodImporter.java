package fr.epita.gitpushforce.itadaki.component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.zip.GZIPInputStream;

import jakarta.persistence.EntityManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import fr.epita.gitpushforce.itadaki.config.ItadakiProperties;
import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.repository.FoodReferenceRepository;

/**
 * Remplit le référentiel nutritionnel dans H2 au démarrage de l'application :
 * <ol>
 * <li>les aliments génériques cuisinés ({@code data/generic_foods.csv}, ~140 lignes), ajoutés s'ils manquent ;</li>
 * <li>l'extrait Open Food Facts ({@code data/off/off_foods.csv.gz}, 50 000 produits), au premier démarrage
 * seulement. Il a été produit à partir du dump complet par {@code tools/off-import/extract_off.py}.</li>
 * </ol>
 */
@Component
public class FoodImporter implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FoodImporter.class);
    private static final int BATCH = 1000;

    private final FoodReferenceRepository repository;
    private final EntityManager em;
    private final TransactionTemplate tx;
    private final ItadakiProperties.OpenFoodFacts props;

    FoodImporter(FoodReferenceRepository repository, EntityManager em, TransactionTemplate tx,
            ItadakiProperties properties) {
        this.repository = repository;
        this.em = em;
        this.tx = tx;
        this.props = properties.off();
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (!props.importEnabled()) {
            return;
        }
        Set<String> known = new HashSet<>(repository.findCodesBySource(FoodSource.GENERIC));
        int added = importCsv(new ClassPathResource("data/generic_foods.csv").getInputStream(),
                r -> known.contains(r.get("code")) ? null : fromGeneric(r));
        log.info("Référentiel : {} aliments génériques ajoutés", added);

        if (repository.countBySource(FoodSource.OFF_DUMP) == 0) {
            if (props.dataset() == null || !props.dataset().exists()) {
                log.warn("Extrait Open Food Facts absent : lancer tools/off-import/extract_off.py");
                return;
            }
            try (InputStream in = new GZIPInputStream(props.dataset().getInputStream())) {
                log.info("Référentiel : {} produits Open Food Facts importés", importCsv(in, FoodImporter::fromOff));
            }
        }
    }

    /** Lit un CSV avec en-tête, convertit chaque ligne et l'enregistre par lots de 1 000. */
    private int importCsv(InputStream in, Function<Map<String, String>, FoodReference> mapper) throws IOException {
        var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        List<String> header = parseCsvLine(reader.readLine());
        Set<String> seen = new HashSet<>();
        List<FoodReference> batch = new ArrayList<>();
        int total = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            List<String> values = parseCsvLine(line);
            Map<String, String> row = new HashMap<>();
            for (int i = 0; i < header.size() && i < values.size(); i++) {
                row.put(header.get(i), values.get(i));
            }
            FoodReference food;
            try {
                food = mapper.apply(row);
            } catch (RuntimeException e) {
                continue; // ligne mal formée (nombre illisible...) : ignorée
            }
            if (food != null && seen.add(food.getCode())) {
                batch.add(food);
            }
            if (batch.size() == BATCH) {
                total += persist(batch);
            }
        }
        return total + persist(batch);
    }

    /** Une transaction par lot ; clear() vide le cache de Hibernate pour garder une mémoire constante. */
    private int persist(List<FoodReference> batch) {
        int size = batch.size();
        tx.executeWithoutResult(s -> {
            batch.forEach(em::persist);
            em.flush();
            em.clear();
        });
        batch.clear();
        return size;
    }

    private static FoodReference fromGeneric(Map<String, String> r) {
        var f = new FoodReference();
        f.setCode(r.get("code"));
        f.setName(r.get("name"));
        f.setCategory(r.get("category"));
        f.setKcal100g(Double.parseDouble(r.get("kcal")));
        f.setProteins100g(Double.parseDouble(r.get("proteins")));
        f.setCarbs100g(Double.parseDouble(r.get("carbs")));
        f.setFat100g(Double.parseDouble(r.get("fat")));
        f.setFiber100g(optional(r.get("fiber")));
        f.setScans(1_000_000); // passe devant les produits OFF à pertinence égale
        f.setSource(FoodSource.GENERIC);
        return f;
    }

    private static FoodReference fromOff(Map<String, String> r) {
        String code = r.get("code");
        String name = r.get("name");
        if (code == null || code.isBlank() || code.length() > 64 || name == null || name.isBlank()) {
            return null;
        }
        var f = new FoodReference();
        f.setCode(code);
        f.setName(truncate(name, 500));
        f.setBrands(truncate(r.get("brands"), 500));
        f.setCategory(truncate(r.get("main_category"), 255));
        f.setKcal100g(Double.parseDouble(r.get("kcal_100g")));
        f.setProteins100g(Double.parseDouble(r.get("proteins_100g")));
        f.setCarbs100g(Double.parseDouble(r.get("carbs_100g")));
        f.setFat100g(Double.parseDouble(r.get("fat_100g")));
        f.setFiber100g(optional(r.get("fiber_100g")));
        String grade = r.get("nutriscore_grade");
        f.setNutriscoreGrade(grade != null && grade.length() == 1 ? grade : null);
        f.setServingGrams(optional(r.get("serving_g")));
        String image = r.get("image_url"); // colonne présente dans les extraits récents seulement
        if (image != null && image.startsWith("https://")) {
            f.setImageUrl(truncate(image, 512));
        }
        Double scans = optional(r.get("scans"));
        f.setScans(scans == null ? 0 : scans.intValue());
        f.setSource(FoodSource.OFF_DUMP);
        return f;
    }

    /** Découpe une ligne CSV : virgules séparatrices, sauf entre guillemets ("" = guillemet littéral). */
    static List<String> parseCsvLine(String line) {
        var fields = new ArrayList<String>();
        var current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"' && quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                current.append('"');
                i++;
            } else if (c == '"') {
                quoted = !quoted;
            } else if (c == ',' && !quoted) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    private static Double optional(String s) {
        try {
            return s == null || s.isBlank() ? null : Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
