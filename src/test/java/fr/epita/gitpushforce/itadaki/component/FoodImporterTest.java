package fr.epita.gitpushforce.itadaki.component;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.GZIPOutputStream;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import fr.epita.gitpushforce.itadaki.config.ItadakiProperties;
import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.repository.FoodReferenceRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FoodImporterTest {

    private static final String OFF_HEADER = "code,name,brands,main_category,kcal_100g,proteins_100g,carbs_100g,fat_100g,"
            + "fiber_100g,nutriscore_grade,serving_g,image_url,scans";

    private final FoodReferenceRepository repository = mock(FoodReferenceRepository.class);
    private final EntityManager em = mock(EntityManager.class);
    private final TransactionTemplate tx = mock(TransactionTemplate.class);
    private final List<FoodReference> persisted = new ArrayList<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        doAnswer(inv -> {
            ((Consumer<TransactionStatus>) inv.getArgument(0)).accept(null);
            return null;
        }).when(tx).executeWithoutResult(any());
        doAnswer(inv -> persisted.add(inv.getArgument(0))).when(em).persist(any());
    }

    private static byte[] gzip(String csv) throws Exception {
        var out = new ByteArrayOutputStream();
        try (var gz = new GZIPOutputStream(out)) {
            gz.write(csv.getBytes(StandardCharsets.UTF_8));
        }
        return out.toByteArray();
    }

    private FoodImporter importer(boolean enabled, Resource dataset) {
        var props = new ItadakiProperties(
                new ItadakiProperties.Storage(URI.create("http://localhost:9100"), "us-east-1", "b", "k", "s"),
                new ItadakiProperties.OpenFoodFacts(enabled, dataset, URI.create("https://world.openfoodfacts.org"), "ua"));
        return new FoodImporter(repository, em, tx, props);
    }

    private void run(FoodImporter importer) throws Exception {
        importer.run(new DefaultApplicationArguments());
    }

    @Test
    void nothingHappensWhenTheImportIsDisabled() throws Exception {
        run(importer(false, null));
        verify(repository, never()).findCodesBySource(any());
        assertThat(persisted).isEmpty();
    }

    @Test
    void theBundledGenericFoodsAreImported() throws Exception {
        when(repository.findCodesBySource(FoodSource.GENERIC)).thenReturn(List.of());
        when(repository.countBySource(FoodSource.OFF_DUMP)).thenReturn(1L); // OFF déjà là

        run(importer(true, null));

        assertThat(persisted).hasSizeGreaterThan(100).allSatisfy(f -> {
            assertThat(f.getSource()).isEqualTo(FoodSource.GENERIC);
            assertThat(f.getCode()).startsWith("gen-");
            assertThat(f.getNormalizedName()).isNotBlank();
        });
        var rice = persisted.stream().filter(f -> f.getCode().equals("gen-riz-blanc-cuit")).findFirst().orElseThrow();
        assertThat(rice.getKcal100g()).isEqualTo(130);
        assertThat(rice.getCarbs100g()).isEqualTo(28.2);
        assertThat(rice.getScans()).isEqualTo(1_000_000);
    }

    @Test
    void genericFoodsAlreadyInTheDatabaseAreNotImportedTwice() throws Exception {
        when(repository.findCodesBySource(FoodSource.GENERIC)).thenReturn(List.of("gen-riz-blanc-cuit"));
        when(repository.countBySource(FoodSource.OFF_DUMP)).thenReturn(1L);

        run(importer(true, null));

        assertThat(persisted).noneMatch(f -> f.getCode().equals("gen-riz-blanc-cuit"));
        assertThat(persisted).hasSizeGreaterThan(100);
    }

    @Test
    void theOpenFoodFactsExtractIsImportedOnTheFirstStartOnly() throws Exception {
        when(repository.findCodesBySource(FoodSource.GENERIC)).thenReturn(List.of("x"));
        when(repository.countBySource(FoodSource.OFF_DUMP)).thenReturn(0L);
        String csv = OFF_HEADER + "\n"
                + "3033,Skyr nature,Danone,yaourts,57,10,4,0.2,0,a,150,https://img.example/skyr.jpg,1200\n";

        run(importer(true, new ByteArrayResource(gzip(csv))));

        var skyr = persisted.stream().filter(f -> f.getCode().equals("3033")).findFirst().orElseThrow();
        assertThat(skyr.getSource()).isEqualTo(FoodSource.OFF_DUMP);
        assertThat(skyr.getName()).isEqualTo("Skyr nature");
        assertThat(skyr.getBrands()).isEqualTo("Danone");
        assertThat(skyr.getNutriscoreGrade()).isEqualTo("a");
        assertThat(skyr.getServingGrams()).isEqualTo(150.0);
        assertThat(skyr.getImageUrl()).isEqualTo("https://img.example/skyr.jpg");
        assertThat(skyr.getScans()).isEqualTo(1200);
    }

    @Test
    void anAlreadyImportedExtractIsNotReadAgain() throws Exception {
        when(repository.findCodesBySource(FoodSource.GENERIC)).thenReturn(List.of("x"));
        when(repository.countBySource(FoodSource.OFF_DUMP)).thenReturn(50_000L);
        Resource neverRead = mock(Resource.class);

        run(importer(true, neverRead));

        verify(neverRead, never()).getInputStream();
    }

    @Test
    void aMissingExtractIsToleratedWithAWarning() throws Exception {
        when(repository.findCodesBySource(FoodSource.GENERIC)).thenReturn(List.of("x"));
        when(repository.countBySource(FoodSource.OFF_DUMP)).thenReturn(0L);
        Resource missing = mock(Resource.class);
        when(missing.exists()).thenReturn(false);

        run(importer(true, missing));

        assertThat(persisted).noneMatch(f -> f.getSource() == FoodSource.OFF_DUMP);
    }

    @Test
    void invalidDuplicatedOrOversizedRowsAreHandled() throws Exception {
        when(repository.findCodesBySource(FoodSource.GENERIC)).thenReturn(List.of("x"));
        when(repository.countBySource(FoodSource.OFF_DUMP)).thenReturn(0L);
        String csv = OFF_HEADER + "\n"
                + "1,Riz,,,130,2.7,28,0.3,,zz,,http://not-https.example/x.jpg,\n"   // grade invalide, image http, pas de scans
                + "1,Doublon du riz,,,130,2.7,28,0.3,,,,,\n"                        // code déjà vu
                + ",Sans code,,,1,1,1,1,,,,,\n"                                     // pas de code
                + "2,,,,1,1,1,1,,,,,\n"                                             // pas de nom
                + "3,Illisible,,,abc,1,1,1,,,,,\n"                                  // nombre illisible
                + "4," + "N".repeat(600) + ",,,10,1,1,1,,,,,\n"                     // nom tronqué à 500
                + "5,\"Pâtes, sauce \"\"maison\"\"\",,,150,5,30,2,,,,,\n";          // guillemets CSV

        run(importer(true, new ByteArrayResource(gzip(csv))));

        var off = persisted.stream().filter(f -> f.getSource() == FoodSource.OFF_DUMP).toList();
        assertThat(off).extracting(FoodReference::getCode).containsExactlyInAnyOrder("1", "4", "5");
        var rice = off.stream().filter(f -> f.getCode().equals("1")).findFirst().orElseThrow();
        assertThat(rice.getName()).isEqualTo("Riz");
        assertThat(rice.getNutriscoreGrade()).isNull();
        assertThat(rice.getImageUrl()).isNull();
        assertThat(rice.getScans()).isZero();
        assertThat(off.stream().filter(f -> f.getCode().equals("4")).findFirst().orElseThrow().getName()).hasSize(500);
        assertThat(off.stream().filter(f -> f.getCode().equals("5")).findFirst().orElseThrow().getName())
                .isEqualTo("Pâtes, sauce \"maison\"");
    }

    @Test
    void rowsAreFlushedInBatchesAndTheCacheIsCleared() throws Exception {
        when(repository.findCodesBySource(FoodSource.GENERIC)).thenReturn(List.of("x"));
        when(repository.countBySource(FoodSource.OFF_DUMP)).thenReturn(0L);
        var csv = new StringBuilder(OFF_HEADER).append('\n');
        for (int i = 0; i < 2500; i++) {
            csv.append("c").append(i).append(",Produit ").append(i).append(",,,100,1,1,1,,,,,\n");
        }

        run(importer(true, new ByteArrayResource(gzip(csv.toString()))));

        assertThat(persisted.stream().filter(f -> f.getSource() == FoodSource.OFF_DUMP)).hasSize(2500);
        verify(em, org.mockito.Mockito.atLeast(3)).clear(); // 1000 + 1000 + 500
    }

    @Test
    void csvLineParserHandlesQuotesAndEmptyFields() {
        assertThat(FoodImporter.parseCsvLine("a,b,,d")).containsExactly("a", "b", "", "d");
        assertThat(FoodImporter.parseCsvLine("\"x, y\",z")).containsExactly("x, y", "z");
        assertThat(FoodImporter.parseCsvLine("\"il dit \"\"oui\"\"\",1")).containsExactly("il dit \"oui\"", "1");
        assertThat(FoodImporter.parseCsvLine("")).containsExactly("");
    }
}
